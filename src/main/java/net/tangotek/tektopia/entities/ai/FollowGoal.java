package net.tangotek.tektopia.entities.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Walks after a living target along the village graph (port of EntityAIFollow). */
public abstract class FollowGoal extends VillagerMoveToGoal {
    protected LivingEntity followTarget;
    protected BlockPos lastTargetPos = BlockPos.ZERO;
    protected int followUpdateTick = 40;

    protected FollowGoal(EntityVillagerTek villager) {
        super(villager);
    }

    protected abstract LivingEntity getFollowTarget();

    protected boolean shouldFollow() {
        return this.followTarget != null && this.followTarget.isAlive();
    }

    @Override
    protected BlockPos getDestinationBlock() {
        BlockPos pos = this.followTarget.blockPosition();
        if (this.isWalkable(pos)) {
            return pos;
        }
        Vec3 diff = this.followTarget.position().subtract(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        int sx = (int) Math.signum(diff.x);
        int sz = (int) Math.signum(diff.z);
        BlockPos xOffset = pos.offset(sx, 0, 0);
        if (this.isWalkable(xOffset)) {
            return xOffset;
        }
        BlockPos zOffset = pos.offset(0, 0, sz);
        if (this.isWalkable(zOffset)) {
            return zOffset;
        }
        BlockPos both = pos.offset(sx, 0, sz);
        return this.isWalkable(both) ? both : pos;
    }

    @Override
    public boolean canUse() {
        if (!this.villager.hasVillage()) {
            return false;
        }
        this.followTarget = this.getFollowTarget();
        if (this.followTarget == null || !this.shouldFollow()) {
            return false;
        }
        return super.canUse();
    }

    @Override
    public void start() {
        this.updateFollowTick();
        super.start();
    }

    @Override
    protected boolean isNearWalkPos() {
        return this.getWalkPos() != null && this.getWalkPos().distSqr(this.villager.blockPosition()) < 2.5;
    }

    @Override
    public boolean canContinueToUse() {
        return this.shouldFollow() && super.canContinueToUse();
    }

    @Override
    public void tick() {
        this.followUpdateTick--;
        if (this.shouldFollow()) {
            if (this.followUpdateTick <= 0) {
                this.updateFollowTick();
                this.doMove();
            } else if (this.followTarget.blockPosition().distSqr(this.lastTargetPos) > 25.0) {
                this.doMove();
            }
        }
        if (this.followTarget != null && this.followTarget != this.villager && this.followTarget.isAlive()) {
            this.villager.getLookControl().setLookAt(this.followTarget, 60.0F, 40.0F);
        }
        super.tick();
    }

    @Override
    protected void doMove() {
        this.destinationPos = this.getDestinationBlock();
        super.doMove();
        this.lastTargetPos = this.followTarget.blockPosition();
    }

    @Override
    public void stop() {
        this.followTarget = null;
        super.stop();
    }

    private void updateFollowTick() {
        double distSq = this.followTarget.distanceToSqr(this.villager);
        if (distSq < 100.0) {
            this.followUpdateTick = 10;
        } else if (distSq < 400.0) {
            this.followUpdateTick = 40;
        } else {
            this.followUpdateTick = 60;
        }
    }
}
