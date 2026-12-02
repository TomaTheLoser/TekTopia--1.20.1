package net.tangotek.tektopia.entities.ai;

import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.structures.VillageStructure;

/** Walks to a random floor tile or chair of a structure; sits on chairs (port of EntityAIWanderStructure). */
public class WanderStructureGoal extends VillagerMoveToGoal {
    private final int happyChance;
    private final Function<EntityVillagerTek, VillageStructure> wanderFunc;
    private final Predicate<EntityVillagerTek> shouldPred;
    private BlockPos chairPos;
    private VillageStructure structure;
    private int sitTime = 0;

    public WanderStructureGoal(EntityVillagerTek villager, Function<EntityVillagerTek, VillageStructure> whereFunc,
                               Predicate<EntityVillagerTek> shouldPred, int happyChance) {
        super(villager);
        this.wanderFunc = whereFunc;
        this.shouldPred = shouldPred;
        this.happyChance = happyChance;
    }

    @Override
    public boolean canUse() {
        if (this.villager.isAITick() && this.villager.hasVillage() && this.shouldPred.test(this.villager)
                && this.villager.getRandom().nextInt(2) == 0) {
            if (super.canUse()) {
                return true;
            }
            this.releaseChair();
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.sitTime > 0 || super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    protected BlockPos findWalkPos() {
        return this.destinationPos;
    }

    @Override
    protected boolean isNearWalkPos() {
        return this.chairPos == null ? super.isNearWalkPos() : this.chairPos.distSqr(this.villager.blockPosition()) <= 1.0;
    }

    @Override
    protected BlockPos getDestinationBlock() {
        this.chairPos = null;
        this.structure = this.wanderFunc.apply(this.villager);
        if (this.structure != null) {
            this.chairPos = this.structure.tryVillagerSit(this.villager);
            if (this.chairPos != null) {
                return this.chairPos;
            }
            return this.structure.getRandomFloorTile();
        }
        return null;
    }

    @Override
    public void tick() {
        if (this.sitTime > 0) {
            this.sitTime--;
            if (this.sitTime % 10 == 0) {
                this.moveToSitPos();
                if (this.villager.getRandom().nextInt(120) == 0) {
                    this.villager.modifyHappy(1);
                }
            }
        }
        super.tick();
    }

    @Override
    protected void onArrival() {
        if (this.chairPos != null) {
            this.sitTime = this.structure.getSitTime(this.villager);
            this.startSit();
            this.testHappy(3);
        } else {
            this.testHappy(2);
        }
        super.onArrival();
    }

    private void testHappy(int happyVal) {
        if (this.happyChance > 0 && this.villager.getRandom().nextInt(this.happyChance) == 0) {
            this.villager.modifyHappy(happyVal);
        }
    }

    /**
     * Direction the villager looks while sitting. The chair's FACING points at the open side (toward the player who
     * placed it), so that is where the sitter looks. The 1.12 original stored the opposite value but rendered it with an
     * extra 180 degree flip (RenderVillager), which ends up facing the same way.
     */
    private Direction getChairFacing() {
        if (this.chairPos != null && this.villager.level().hasChunkAt(this.chairPos)) {
            BlockState state = this.villager.level().getBlockState(this.chairPos);
            if (state.getBlock() instanceof HorizontalDirectionalBlock) {
                return state.getValue(HorizontalDirectionalBlock.FACING);
            }
        }
        return null;
    }

    private void startSit() {
        Direction dir = this.getChairFacing();
        if (dir != null) {
            this.villager.onStartSit(this.chairPos, dir);
            this.moveToSitPos();
        } else {
            this.sitTime = 0;
        }
    }

    private void moveToSitPos() {
        Vec3 sit = new Vec3(this.destinationPos.getX() + 0.5, this.destinationPos.getY() + this.villager.getSitOffset(),
                this.destinationPos.getZ() + 0.5);
        if (this.villager.position().distanceToSqr(sit) > 0.05) {
            this.villager.setPos(sit);
            this.villager.setDeltaMovement(Vec3.ZERO);
        }
    }

    private void releaseChair() {
        if (this.chairPos != null && this.structure != null) {
            this.structure.vacateSpecialBlock(this.chairPos);
        }
        this.chairPos = null;
    }

    @Override
    public void stop() {
        this.releaseChair();
        this.villager.onStopSit();
        this.sitTime = 0;
        super.stop();
    }
}
