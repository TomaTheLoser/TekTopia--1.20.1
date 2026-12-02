package net.tangotek.tektopia.entities.ai;

import java.util.Comparator;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.entities.EntityBard;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** During work hours the bard walks to the unhappiest villager and plays for them (port of EntityAIPerformWander). */
public class PerformWanderGoal extends FollowGoal {
    private final EntityBard bard;
    private EntityVillagerTek target;
    private boolean performing = false;
    private int castTime = 0;
    private int happyGiven = 0;

    public PerformWanderGoal(EntityBard bard) {
        super(bard);
        this.bard = bard;
    }

    private boolean isSad(EntityVillagerTek v) {
        return v != this.bard && v.isAlive() && v.getHappy() < v.getMaxHappy() && v.hasVillage()
                && v.getVillage() == this.bard.getVillage();
    }

    @Override
    public boolean canUse() {
        if (this.bard.isAITick("perform_wander") && this.bard.hasVillage() && this.bard.isWorkTime()
                && this.bard.getRandom().nextInt(8) == 0) {
            List<EntityVillagerTek> list = this.bard.level().getEntitiesOfClass(EntityVillagerTek.class,
                    this.bard.getBoundingBox().inflate(30.0, 8.0, 30.0), this::isSad);
            this.target = list.stream().min(Comparator.comparingInt(EntityVillagerTek::getHappy)).orElse(null);
            if (this.target != null) {
                return super.canUse();
            }
        }
        return false;
    }

    @Override
    protected LivingEntity getFollowTarget() {
        return this.target;
    }

    protected boolean inRange() {
        return this.followTarget != null && this.followTarget.distanceToSqr(this.bard) < 36.0;
    }

    @Override
    protected boolean isNearWalkPos() {
        return this.inRange();
    }

    @Override
    public void start() {
        this.bard.setPerformance(ModSoundEvents.Performance.getRandom(false, this.bard.getRandom()));
        super.start();
    }

    @Override
    protected void onArrival() {
        if (!this.performing && this.bard.isAlive() && this.followTarget != null && this.followTarget.isAlive()
                && this.inRange() && this.bard.getPerformance() != null) {
            ModSoundEvents.Performance p = this.bard.getPerformance();
            this.performing = true;
            this.castTime = p.duration;
            this.bard.getNavigation().stop();
            this.bard.playServerAnimation(p.anim);
            this.bard.playSound(p.sound.get(), 2.0F, 1.0F);
            this.bard.modifyHunger(-6);
            this.setArrived();
        }
        super.onArrival();
    }

    public boolean isInterruptable() {
        return !this.performing;
    }

    @Override
    public void tick() {
        if (this.performing) {
            this.castTime--;
            if (this.castTime > 0 && this.bard.getRandom().nextInt(40) == 0) {
                this.distributeHappy(8, 1, 1);
                this.bard.tryAddSkill(ProfessionType.BARD, 30);
            }
            if (this.castTime == 0) {
                this.distributeHappy(2, 2, 3);
                this.bard.modifyHappy(this.happyGiven > 3 ? this.happyGiven : -2);
            }
        }
        super.tick();
    }

    private void distributeHappy(int chance, int min, int max) {
        for (EntityVillagerTek v : this.bard.level().getEntitiesOfClass(EntityVillagerTek.class,
                this.bard.getBoundingBox().inflate(16.0, 8.0, 16.0), this::isSad)) {
            if (this.bard.getRandom().nextInt(chance) == 0) {
                v.modifyHappy(this.bard.getSkillLerp(ProfessionType.BARD, min, max));
                this.happyGiven++;
            }
        }
    }

    @Override
    protected boolean shouldFollow() {
        return !this.performing && super.shouldFollow();
    }

    @Override
    public boolean canContinueToUse() {
        return this.performing ? this.castTime > 0 : super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        this.bard.setMovementMode(this.bard.getDefaultMovement());
    }

    @Override
    public void stop() {
        if (this.bard.getPerformance() != null) {
            this.bard.stopServerAnimation(this.bard.getPerformance().anim);
        }
        this.bard.setPerformance(null);
        this.performing = false;
        this.castTime = 0;
        this.happyGiven = 0;
        this.target = null;
        super.stop();
    }
}
