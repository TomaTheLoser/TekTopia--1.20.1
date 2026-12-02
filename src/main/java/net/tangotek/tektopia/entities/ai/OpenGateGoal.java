package net.tangotek.tektopia.entities.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Opens a closed fence gate ahead on the path, closes it after passing (port of EntityAIOpenGate). */
public class OpenGateGoal extends Goal {
    private final EntityVillagerTek villager;
    private BlockPos gatePos = BlockPos.ZERO;
    private boolean stoppedInteraction;
    private float entityDx;
    private float entityDz;
    private int closeTimer;

    public OpenGateGoal(EntityVillagerTek villager) {
        this.villager = villager;
    }

    /** Original ran updateTask every tick; keep that timing. */
    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public boolean canUse() {
        Path path = this.villager.getNavigation().getPath();
        if (path == null || path.isDone()) {
            return false;
        }
        int next = path.getNextNodeIndex();
        int end = Math.min(next + 2, path.getNodeCount());
        for (int i = Math.max(0, next - 1); i < end; i++) {
            Node node = path.getNode(i);
            if (this.tryGate(node.x, node.y, node.z)) {
                return true;
            }
        }
        if (this.villager.horizontalCollision) {
            BlockPos here = this.villager.blockPosition();
            return this.tryGate(here.getX(), here.getY(), here.getZ());
        }
        return false;
    }

    /** Checks the feet and head block at x,y,z for a closed gate close to the villager. */
    private boolean tryGate(int x, int y, int z) {
        double dx = this.villager.getX() - (x + 0.5);
        double dz = this.villager.getZ() - (z + 0.5);
        if (dx * dx + dz * dz > 2.25 || Math.abs(this.villager.getY() - y) > 2.0) {
            return false;
        }
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos p = new BlockPos(x, y + dy, z);
            BlockState state = this.villager.level().getBlockState(p);
            if (state.getBlock() instanceof FenceGateBlock && !state.getValue(FenceGateBlock.OPEN)) {
                this.gatePos = p;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.closeTimer > 0 && !this.stoppedInteraction;
    }

    @Override
    public void start() {
        this.closeTimer = 20;
        this.toggleGate(true);
        this.stoppedInteraction = false;
        this.entityDx = (float) ((double) ((float) this.gatePos.getX() + 0.5F) - this.villager.getX());
        this.entityDz = (float) ((double) ((float) this.gatePos.getZ() + 0.5F) - this.villager.getZ());
    }

    @Override
    public void tick() {
        float dx = (float) ((double) ((float) this.gatePos.getX() + 0.5F) - this.villager.getX());
        float dz = (float) ((double) ((float) this.gatePos.getZ() + 0.5F) - this.villager.getZ());
        if (this.entityDx * dx + this.entityDz * dz < 0.0F) {
            this.stoppedInteraction = true;
        }
        this.closeTimer--;
    }

    @Override
    public void stop() {
        this.toggleGate(false);
    }

    private void toggleGate(boolean open) {
        var level = this.villager.level();
        BlockState state = level.getBlockState(this.gatePos);
        if (state.getBlock() instanceof FenceGateBlock && state.getValue(FenceGateBlock.OPEN) != open) {
            state = state.setValue(FenceGateBlock.OPEN, open);
            level.setBlock(this.gatePos, state, 10);
            level.levelEvent(null, open ? 1008 : 1014, this.gatePos, 0);
        }
    }
}
