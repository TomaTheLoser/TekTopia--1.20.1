package net.tangotek.tektopia.entities.ai;

import java.util.function.Predicate;
import net.minecraft.world.phys.AABB;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Villager walks to the nearest tavern, sits and socializes to regain happiness (port of EntityAITavernVisit). */
public class TavernVisitGoal extends WanderStructureGoal {
    private static final int WORK_TIME_LEAVE_HAPPY = 50;

    public TavernVisitGoal(EntityVillagerTek villager, Predicate<EntityVillagerTek> shouldPred) {
        super(villager, EntityVillagerTek.findLocalTavern(), shouldPred, 0);
    }

    @Override
    public boolean canUse() {
        return this.villager.isAIFilterEnabled("visit_tavern") && super.canUse();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.villager.shouldSleep() || this.villager.getTarget() != null) {
            return false;
        }
        int happy = this.villager.getHappy();
        // During work hours they only stay until they have recovered a bit; off hours they stay until fully happy.
        int stopAt = this.villager.isWorkTime() ? WORK_TIME_LEAVE_HAPPY : this.villager.getMaxHappy();
        if (happy >= Math.min(stopAt, this.villager.getMaxHappy())) {
            return false;
        }
        return super.canContinueToUse();
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.hasArrived()) {
            return;
        }
        if (this.villager.isSitting()) {
            if (this.villager.getRandom().nextInt(300) == 0) {
                this.villager.modifyHappy(1);
                AABB box = this.villager.getBoundingBox().inflate(8.0);
                if (this.villager.level().getEntitiesOfClass(EntityVillagerTek.class, box).size() > 1) {
                    this.villager.playSound(ModSoundEvents.villagerSocialize.get(),
                            0.4F + this.villager.getRandom().nextFloat() * 0.7F,
                            this.villager.getRandom().nextFloat() * 0.4F + 0.8F);
                }
                if (this.villager.getRandom().nextInt(5) == 0) {
                    this.villager.cheerBeer(2);
                }
            }
        } else if (this.villager.getRandom().nextInt(400) == 0) {
            this.villager.modifyHappy(1);
        }
    }
}
