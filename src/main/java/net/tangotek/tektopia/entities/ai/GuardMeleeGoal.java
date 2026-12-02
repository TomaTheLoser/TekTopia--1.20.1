package net.tangotek.tektopia.entities.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.entities.EntityGuard;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.tickjob.TickJob;

/** Walks to the guard's attack target and swings its weapon (port of EntityAIMeleeTarget). */
public class GuardMeleeGoal extends FollowGoal {
    private static final String ANIM = "villager_chop";
    private static final double ATTACK_RANGE = 3.5;
    private static final double PRACTICE_RANGE = 1.6;
    private static final int HIT_DELAY = 16;
    private final EntityGuard guard;
    private int attackTick = 0;
    private int attackTime = 24;
    private boolean arrived = false;

    public GuardMeleeGoal(EntityGuard guard) {
        super(guard);
        this.guard = guard;
    }

    @Override
    protected LivingEntity getFollowTarget() {
        return this.guard.getTarget();
    }

    @Override
    public boolean canUse() {
        LivingEntity t = this.guard.getTarget();
        if (t == null || !t.isAlive() || this.guard.getHunger() < 10 || !this.guard.hasWeapon()) {
            return false;
        }
        return super.canUse();
    }

    /** Fights from a chair or a bed too, at any hour. */
    @Override
    protected boolean canNavigate() {
        return this.guard.onGround() || this.guard.isSitting() || this.guard.isSleeping();
    }

    protected boolean inRange() {
        LivingEntity t = this.getFollowTarget();
        if (t == null) {
            return false;
        }
        double range = t instanceof ArmorStand ? PRACTICE_RANGE : ATTACK_RANGE * this.guard.getSkillLerp(ProfessionType.GUARD, 100, 125) / 100.0;
        return t.distanceToSqr(this.guard) < range * range;
    }

    /** Already close enough to swing: stand still instead of needing a walkable node next to the target. */
    @Override
    protected BlockPos findWalkPos() {
        return this.inRange() ? this.guard.blockPosition() : super.findWalkPos();
    }

    @Override
    protected boolean isNearWalkPos() {
        return this.inRange();
    }

    @Override
    protected void onArrival() {
        if (!this.arrived) {
            this.tryAttack();
        }
        this.arrived = true;
        super.onArrival();
    }

    @Override
    public void start() {
        this.guard.unequipActionItem();
        super.start();
    }

    private void tryAttack() {
        LivingEntity target = this.followTarget;
        if (this.attackTick > 0 || target == null || !this.guard.isAlive() || !target.isAlive() || !this.inRange()) {
            return;
        }
        this.attackTick = this.guard.getSkillLerp(ProfessionType.GUARD, 28, 24);
        this.attackTime = this.attackTick;
        this.guard.getLookControl().setLookAt(target, 60.0F, 40.0F);
        this.guard.playServerAnimation(ANIM);
        if (this.guard.getHunger() > 2 && this.guard.getRandom().nextBoolean()) {
            this.guard.modifyHunger(-1);
        }
        this.guard.getNavigation().stop();
        this.setArrived();
        this.guard.addJob(new TickJob(HIT_DELAY, 0, false, () -> {
            if (this.guard.isAlive() && target.isAlive() && this.guard.hasWeapon() && this.guard.distanceToSqr(target) < 36.0) {
                this.guard.level().playSound(null, this.guard.getX(), this.guard.getY(), this.guard.getZ(), SoundEvents.METAL_HIT,
                        SoundSource.NEUTRAL, 2.0F, this.guard.getRandom().nextFloat() * 0.2F + 0.9F);
                this.guard.doHurtTarget(target);
                if (!(target instanceof ArmorStand)) {
                    this.guard.damageItem(this.guard.getWeapon(), 3);
                    this.guard.onWeaponUsed();
                }
                this.guard.onMeleeHit(target);
                this.guard.playSound(ModSoundEvents.villagerGrunt.get(), 1.0F, 1.0F);
                this.guard.throttledSadness(-1);
            }
        }));
    }

    @Override
    public void tick() {
        if (this.attackTick > 0) {
            this.attackTick--;
            if (this.attackTime - this.attackTick == 20) {
                this.guard.stopServerAnimation(ANIM);
            }
        } else {
            LivingEntity t = this.guard.getTarget();
            if (t != null && t != this.followTarget && t.isAlive()) {
                this.followTarget = t;
            }
            if (this.inRange()) {
                this.tryAttack();
            }
        }
        super.tick();
    }

    @Override
    protected boolean shouldFollow() {
        return this.attackTick <= 0 && super.shouldFollow();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.attackTick > 0) {
            return true;
        }
        return this.guard.getTarget() != null && this.guard.hasWeapon() && super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        LivingEntity t = this.guard.getTarget();
        this.guard.setMovementMode(t != null && this.guard.isHostile().test(t)
                ? EntityVillagerTek.MovementMode.RUN : EntityVillagerTek.MovementMode.WALK);
    }

    @Override
    public void stop() {
        this.guard.stopServerAnimation(ANIM);
        this.attackTick = 0;
        this.arrived = false;
        this.guard.pickupItems(5);
        this.guard.setMovementMode(this.guard.getDefaultMovement());
        super.stop();
    }
}
