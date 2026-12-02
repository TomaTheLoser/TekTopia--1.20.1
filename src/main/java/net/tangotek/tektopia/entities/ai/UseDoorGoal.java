package net.tangotek.tektopia.entities.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Opens the closed wooden door ahead on the path, closes it after passing (port of EntityAIUseDoor). */
public class UseDoorGoal extends Goal {
    private final EntityVillagerTek villager;
    private final boolean closeDoor;
    private int closeDoorTimer;
    private BlockPos doorPos = BlockPos.ZERO;

    public UseDoorGoal(EntityVillagerTek villager, boolean shouldClose) {
        this.villager = villager;
        this.closeDoor = shouldClose;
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
            if (this.tryDoor(node.x, node.y, node.z)) {
                return true;
            }
        }
        if (this.villager.horizontalCollision) {
            BlockPos here = this.villager.blockPosition();
            return this.tryDoor(here.getX(), here.getY(), here.getZ());
        }
        return false;
    }

    /** Checks the feet and head block at x,y,z for a closed wooden door close to the villager. */
    private boolean tryDoor(int x, int y, int z) {
        double dx = this.villager.getX() - (x + 0.5);
        double dz = this.villager.getZ() - (z + 0.5);
        if (dx * dx + dz * dz > 2.25 || Math.abs(this.villager.getY() - y) > 2.0) {
            return false;
        }
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos p = new BlockPos(x, y + dy, z);
            BlockState state = this.villager.level().getBlockState(p);
            if (state.getBlock() instanceof DoorBlock && state.is(BlockTags.WOODEN_DOORS) && !state.getValue(DoorBlock.OPEN)) {
                this.doorPos = state.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? p.below() : p;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.closeDoor && this.closeDoorTimer >= 0;
    }

    private boolean isDoorClear() {
        AABB box = new AABB(this.doorPos).expandTowards(0.0, 1.0, 0.0);
        return this.villager.level().getEntitiesOfClass(EntityVillagerTek.class, box).isEmpty();
    }

    @Override
    public void start() {
        this.closeDoorTimer = 25;
        this.setOpen(true);
    }

    private void setOpen(boolean open) {
        Level level = this.villager.level();
        BlockState state = level.getBlockState(this.doorPos);
        if (state.getBlock() instanceof DoorBlock door) {
            door.setOpen(this.villager, level, state, this.doorPos, open);
        }
    }

    @Override
    public void stop() {
        if (this.closeDoor) {
            this.setOpen(false);
        }
    }

    @Override
    public void tick() {
        this.closeDoorTimer--;
        if (this.closeDoorTimer == 0 && !this.isDoorClear()) {
            this.setOpen(true);
            this.closeDoorTimer = 25;
        }
    }
}
