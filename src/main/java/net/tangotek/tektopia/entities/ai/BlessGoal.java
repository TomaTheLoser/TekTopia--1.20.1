package net.tangotek.tektopia.entities.ai;

import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.VillagerRole;
import net.tangotek.tektopia.entities.EntityCleric;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Cleric blesses an unhappy villager: a skill and speed boost for five minutes (port of EntityAIBless). */
public class BlessGoal extends FollowGoal {
    private static final int CAST_TIME = 42;
    private static final int COOLDOWN = 1200;
    private static final int BLESS_DURATION = 6000;
    private static final String ANIM = "villager_cast_bless";

    private final EntityCleric cleric;
    private final double range;
    private int castTime = 0;
    private boolean casting = false;
    private int cooldownTick = 0;
    private EntityVillagerTek target;

    public BlessGoal(EntityCleric cleric, double range) {
        super(cleric);
        this.cleric = cleric;
        this.range = range;
    }

    private Predicate<EntityVillagerTek> isBlessable() {
        return v -> v.isAlive() && v.getHappy() < v.getMaxHappy() && v != this.cleric && v.getBlessed() <= 0
                && v.isRole(VillagerRole.VILLAGER) && !v.isSleeping();
    }

    private boolean isCooldownReady() {
        return this.cleric.tickCount - this.cooldownTick > COOLDOWN;
    }

    @Override
    public boolean canUse() {
        if (!this.isCooldownReady() || !this.cleric.isAITick("cast_bless") || !this.cleric.hasVillage() || this.cleric.shouldSleep()) {
            return false;
        }
        List<EntityVillagerTek> candidates = this.cleric.level().getEntitiesOfClass(EntityVillagerTek.class,
                this.cleric.getBoundingBox().inflate(25.0, 8.0, 25.0), this.isBlessable());
        if (candidates.isEmpty()) {
            return false;
        }
        this.target = candidates.get(0);
        if (this.target == this.cleric && candidates.size() > 1) {
            this.target = candidates.get(1);
        }
        return super.canUse();
    }

    @Override
    protected LivingEntity getFollowTarget() {
        return this.target;
    }

    protected boolean inRange() {
        return this.followTarget != null && this.followTarget.distanceToSqr(this.cleric) < this.range * this.range;
    }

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
            this.tryCast();
        }
        super.onArrival();
    }

    private void tryCast() {
        if (this.cleric.isAlive() && this.followTarget != null && this.followTarget.isAlive() && this.inRange()) {
            this.castTime = CAST_TIME;
            this.casting = true;
            this.cleric.playServerAnimation(ANIM);
            this.cleric.modifyHunger(-3);
            this.cleric.getNavigation().stop();
            this.setArrived();
            this.cleric.playCastSound(ModSoundEvents.healingSource.get());
        }
    }

    @Override
    public void tick() {
        if (this.castTime > 0) {
            this.castTime--;
            if (this.castTime == 0 && this.target != null) {
                this.cleric.playCastSound(ModSoundEvents.villagerEnchant.get());
                if (this.target.isAlive()) {
                    this.target.bless(this.cleric.getBaseSkill(ProfessionType.CLERIC), BLESS_DURATION);
                    this.cleric.playCastSound(this.target, ModSoundEvents.healingTarget.get());
                    this.cleric.spawnTargetParticles(this.target, 12);
                    this.cleric.tryAddSkill(ProfessionType.CLERIC, 4);
                    this.cooldownTick = this.cleric.tickCount;
                }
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
        return this.castTime > 0 || super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        this.cleric.setMovementMode(this.cleric.getDefaultMovement());
    }

    @Override
    public void stop() {
        this.cleric.stopServerAnimation(ANIM);
        this.casting = false;
        this.castTime = 0;
        super.stop();
    }
}
