package net.tangotek.tektopia.entities.ai;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.entities.EntityCleric;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Cleric walks to a wounded villager (itself first) and heals it (port of EntityAIHeal). */
public class HealGoal extends FollowGoal {
    private static final int CAST_TIME = 80;
    /** castTime value at which the heal lands (44 ticks into the animation). */
    private static final int HEAL_AT = 36;
    private static final int HUNGER_COST = 8;
    private static final String ANIM = "villager_summon";

    private final EntityCleric cleric;
    private final double healRange;
    private int castTime = 0;
    private boolean casting = false;
    private EntityVillagerTek healVillager;

    public HealGoal(EntityCleric cleric, double range) {
        super(cleric);
        this.cleric = cleric;
        this.healRange = range;
    }

    @Override
    public boolean canUse() {
        this.healVillager = null;
        if (!this.cleric.isAIFilterEnabled("cast_heal") || !this.cleric.hasVillage() || this.cleric.isSleeping()
                || this.cleric.getHunger() <= 16) {
            return false;
        }
        if (this.cleric.getHealth() < this.cleric.getMaxHealth()) {
            this.healVillager = this.cleric;
        }
        if (this.healVillager == null) {
            EntityVillagerTek defender = this.cleric.getVillage().getActiveDefender();
            if (defender != null && !(defender.getHealth() >= defender.getMaxHealth()
                    && defender.distanceToSqr(this.cleric) < this.healRange * this.healRange)) {
                this.healVillager = defender;
            }
        }
        if (this.healVillager == null && this.cleric.isAITick()) {
            List<EntityVillagerTek> candidates = this.cleric.level().getEntitiesOfClass(EntityVillagerTek.class,
                    this.cleric.getBoundingBox().inflate(30.0, 8.0, 30.0), v -> v.isAlive() && v.getHealth() < v.getMaxHealth());
            if (!candidates.isEmpty()) {
                this.healVillager = candidates.get(0);
            }
        }
        return this.healVillager != null && super.canUse();
    }

    @Override
    protected LivingEntity getFollowTarget() {
        return this.healVillager;
    }

    protected boolean inRange() {
        return this.followTarget != null && this.followTarget.distanceToSqr(this.cleric) < this.healRange * this.healRange;
    }

    /** Already close enough to cast: stand still instead of requiring a walkable node next to the target. */
    @Override
    protected BlockPos findWalkPos() {
        return this.inRange() ? this.cleric.blockPosition() : super.findWalkPos();
    }

    @Override
    protected boolean isNearWalkPos() {
        return this.inRange();
    }

    @Override
    protected void onArrival() {
        if (!this.casting) {
            this.tryHeal();
        }
        super.onArrival();
    }

    private void tryHeal() {
        if (this.cleric.isAlive() && this.followTarget != null && this.followTarget.isAlive() && this.inRange()
                && this.followTarget.getHealth() < this.followTarget.getMaxHealth()) {
            this.castTime = CAST_TIME;
            this.casting = true;
            this.cleric.playServerAnimation(ANIM);
            this.cleric.modifyHunger(-HUNGER_COST);
            this.cleric.getNavigation().stop();
            this.setArrived();
            this.cleric.playCastSound(ModSoundEvents.healingSource.get());
        }
    }

    @Override
    public void tick() {
        if (this.castTime > 0) {
            this.castTime--;
            int elapsed = CAST_TIME - this.castTime;
            if (elapsed == 12 || elapsed == 32) {
                this.cleric.playCastSound(ModSoundEvents.villagerEnchant.get());
            }
            if (elapsed >= 20 && elapsed <= 44) {
                this.cleric.spawnHandParticles();
            }
            if (elapsed >= 41 && elapsed <= 44 && this.healVillager != null) {
                this.cleric.spawnTargetParticles(this.healVillager, 20);
            }
            if (this.castTime == HEAL_AT && this.healVillager != null && this.healVillager.isAlive()
                    && this.healVillager.getHealth() < this.healVillager.getMaxHealth()) {
                this.healVillager.heal((float) this.cleric.getSkillLerp(ProfessionType.CLERIC, 3, 6));
                this.cleric.playCastSound(this.healVillager, ModSoundEvents.healingTarget.get());
                this.healVillager.modifyHappy(10);
                this.cleric.modifyHappy(2);
                this.cleric.tryAddSkill(ProfessionType.CLERIC, 3);
            }
        }
        super.tick();
    }

    @Override
    protected boolean shouldFollow() {
        return this.castTime <= 0 && super.shouldFollow();
    }

    @Override
    public boolean isInterruptable() {
        return this.castTime <= 0;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.castTime > 0) {
            return true;
        }
        if (this.healVillager == null || !this.healVillager.isAlive()) {
            return false;
        }
        if (this.inRange() && this.healVillager.getHealth() >= this.healVillager.getMaxHealth()) {
            return false;
        }
        return super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        this.cleric.setMovementMode(EntityVillagerTek.MovementMode.RUN);
    }

    @Override
    public void stop() {
        this.cleric.setMovementMode(this.cleric.getDefaultMovement());
        this.cleric.stopServerAnimation(ANIM);
        this.casting = false;
        this.castTime = 0;
        super.stop();
    }
}
