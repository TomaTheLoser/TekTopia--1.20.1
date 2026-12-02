package net.tangotek.tektopia.entities.ai;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.Goal;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Walks to the villager's bed at night and sleeps (port of EntityAISleep). */
public class SleepGoal extends VillagerMoveToGoal {
    private boolean hasSleptToday = false;

    public SleepGoal(EntityVillagerTek villager) {
        super(villager);
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
    }

    @Override
    protected BlockPos getDestinationBlock() {
        BlockPos bed = this.villager.getBedPos();
        if (bed == null) {
            return null;
        }
        return this.isWalkable(bed.above()) ? bed.above() : bed;
    }

    @Override
    public boolean canUse() {
        if (!this.villager.isAITick()) {
            return false;
        }
        if (!this.villager.isSleepingTime()) {
            this.hasSleptToday = false;
        }
        if (this.villager.hasVillage() && this.villager.getVillage().enemySeenRecently()) {
            return false;
        }
        // TODO: INSOMNIA / BED thought bubbles
        return this.villager.shouldSleep() && this.villager.isBedValid() && !this.hasSleptToday && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (!this.villager.shouldSleep()) {
            return false;
        }
        if (this.villager.isSleeping() && !this.villager.isBedValid()) {
            return false;
        }
        return this.hasArrived() ? this.villager.isSleeping() : super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    public void tick() {
        if (this.villager.isSleeping()) {
            this.hasSleptToday = true;
            if (this.villager.getRandom().nextInt(1200) == 0) {
                this.villager.heal(1.0F);
            }
            if (this.villager.getRandom().nextInt(30) == 0) {
                this.startSleep();
            }
        }
        super.tick();
    }

    @Override
    protected BlockPos findWalkPos() {
        return this.destinationPos;
    }

    @Override
    protected void onArrival() {
        this.startSleep();
        super.onArrival();
    }

    private void startSleep() {
        if (this.villager.isBedValid()) {
            this.villager.onStartSleep();
        }
    }

    @Override
    public void stop() {
        this.villager.onStopSleep();
        super.stop();
    }
}
