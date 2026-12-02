package net.tangotek.tektopia.entities.ai;

import java.util.EnumSet;
import net.minecraft.world.entity.ai.goal.Goal;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Lowest priority goal: counts how long the villager has had nothing to do (port of EntityAIIdleCheck). */
public class IdleCheckGoal extends Goal {
    private final EntityVillagerTek villager;
    private int idleTicks = 0;

    public IdleCheckGoal(EntityVillagerTek villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK, Goal.Flag.JUMP));
    }

    @Override
    public boolean canUse() {
        return this.villager.isAITick() && this.villager.hasVillage();
    }

    @Override
    public boolean canContinueToUse() {
        return true;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.idleTicks = 0;
    }

    @Override
    public void tick() {
        this.idleTicks++;
        if (this.idleTicks % 80 == 0) {
            this.villager.setStoragePriority();
        }
        this.villager.setIdle(this.idleTicks);
    }

    @Override
    public void stop() {
        this.villager.setIdle(0);
    }
}
