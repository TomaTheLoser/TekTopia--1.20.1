package net.tangotek.tektopia.entities.ai;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.pathing.BasePathingNode;

/** Walks near a point, then stands there for a while (port of EntityAIPatrolPoint). */
public abstract class PatrolPointGoal extends VillagerMoveToGoal {
    private static final int WAIT_TIME = 200;
    private final Predicate<EntityVillagerTek> shouldPred;
    private final int distanceFromPoint;
    private int waitRemaining = 0;

    protected PatrolPointGoal(EntityVillagerTek v, Predicate<EntityVillagerTek> shouldPred, int distanceFromPoint) {
        super(v);
        this.shouldPred = shouldPred;
        this.distanceFromPoint = distanceFromPoint;
    }

    protected abstract BlockPos getPatrolPoint();

    @Override
    public boolean canUse() {
        return this.villager.isAITick() && this.villager.hasVillage() && this.shouldPred.test(this.villager) && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        return this.waitRemaining > 0 || super.canContinueToUse();
    }

    @Override
    protected BlockPos getDestinationBlock() {
        BlockPos point = this.getPatrolPoint();
        if (point != null && this.villager.getRandom().nextInt(4) > 0) {
            int range = this.distanceFromPoint * 2;
            for (int i = 0; i < 20; i++) {
                BlockPos test = point.offset(this.villager.getRandom().nextInt(range) - this.distanceFromPoint, 0,
                        this.villager.getRandom().nextInt(range) - this.distanceFromPoint);
                BasePathingNode node = this.villager.getVillage().getPathingGraph()
                        .getNodeYRange(test.getX(), test.getY() - 5, test.getY() + 5, test.getZ());
                if (node != null) {
                    return node.getBlockPos();
                }
            }
        }
        return point;
    }

    @Override
    protected void onArrival() {
        this.waitRemaining = this.villager.getRandom().nextInt(WAIT_TIME) + WAIT_TIME;
        super.onArrival();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.hasArrived()) {
            this.waitRemaining--;
        }
    }

    @Override
    public void start() {
        this.waitRemaining = 0;
        super.start();
    }

    @Override
    public void stop() {
        this.waitRemaining = 0;
        super.stop();
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    protected boolean isNearWalkPos() {
        return this.destinationPos != null && this.villager.blockPosition().distSqr(this.destinationPos) < 4.0;
    }
}
