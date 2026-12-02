package net.tangotek.tektopia.entities;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.entities.ai.PerformTavernGoal;
import net.tangotek.tektopia.entities.ai.PerformWanderGoal;

/** Bard: plays the flute in the tavern (off hours) or for unhappy villagers (work hours). Port of EntityBard. */
public class EntityBard extends EntityProfession {
    private ModSoundEvents.Performance performance = null;
    private int lastPerformanceTick = 0;

    public EntityBard(EntityType<? extends EntityProfession> type, Level level) {
        super(type, level, ProfessionType.BARD);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        // Below 50 so they win over the generic wander goals.
        this.goalSelector.addGoal(48, new PerformTavernGoal(this));
        this.goalSelector.addGoal(49, new PerformWanderGoal(this));
    }

    public boolean isPerforming() {
        return this.performance != null;
    }

    public ModSoundEvents.Performance getPerformance() {
        return this.performance;
    }

    public void setPerformance(ModSoundEvents.Performance perf) {
        this.performance = perf;
        if (perf == null) {
            this.lastPerformanceTick = this.tickCount;
        }
    }

    public int timeSincePerformance() {
        return this.tickCount - this.lastPerformanceTick;
    }
}
