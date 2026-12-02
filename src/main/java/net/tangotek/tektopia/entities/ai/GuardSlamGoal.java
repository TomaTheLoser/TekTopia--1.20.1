package net.tangotek.tektopia.entities.ai;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.entities.EntityGuard;
import net.tangotek.tektopia.tickjob.TickJob;

/** Ground slam on two or more nearby targets (port of EntityAIThorSlam). */
public class GuardSlamGoal extends Goal {
    private static final String ANIM = "villager_thor_jump";
    private static final int ATTACK_TICKS = 80;
    private static final int HIT_DELAY = 40;
    private static final BlockState[] DUST = {
            Blocks.DIRT.defaultBlockState(), Blocks.DIRT.defaultBlockState(),
            Blocks.STONE.defaultBlockState(), Blocks.COBBLESTONE.defaultBlockState()};

    private final EntityGuard guard;
    private final double range;
    private int attackTick = 0;
    private long nextAttack = 0L;

    public GuardSlamGoal(EntityGuard guard, double range) {
        this.guard = guard;
        this.range = range;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (this.guard.getTarget() == null || !this.guard.isAIFilterEnabled("guard_super_attack") || this.guard.isStarving()
                || this.guard.level().getGameTime() < this.nextAttack) {
            return false;
        }
        return this.getTargets().size() >= 2 && this.guard.getRandom().nextInt(2) == 0 && this.guard.hasWeapon();
    }

    private List<LivingEntity> getTargets() {
        return this.guard.level().getEntitiesOfClass(LivingEntity.class, this.guard.getBoundingBox().inflate(this.range),
                this.guard.isSuitableTarget());
    }

    @Override
    public boolean isInterruptable() {
        return this.attackTick <= 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.attackTick = ATTACK_TICKS;
        this.nextAttack = this.guard.level().getGameTime() + this.guard.getSkillLerp(ProfessionType.GUARD, 200, 100);
        LivingEntity target = this.guard.getTarget();
        if (target != null) {
            this.guard.getLookControl().setLookAt(target, 60.0F, 40.0F);
        }
        this.guard.unequipActionItem();
        this.guard.playServerAnimation(ANIM);
        if (this.guard.getHunger() > 2) {
            this.guard.modifyHunger(-1);
        }
        this.guard.playSound(ModSoundEvents.bigAttack.get(), 1.0F, 1.0F);
        this.guard.getNavigation().stop();
        this.guard.addJob(new TickJob(HIT_DELAY, 0, false, this::slam));
    }

    private void slam() {
        if (!this.guard.isAlive() || !this.guard.hasWeapon()) {
            return;
        }
        double knockbackMod = this.guard.getSkillLerp(ProfessionType.GUARD, 200, 400) / 100.0;
        this.getTargets().forEach(e -> this.guard.doHurtTarget(e, knockbackMod));
        this.guard.damageItem(this.guard.getWeapon(), 1);
        this.guard.onWeaponUsed();
        this.guard.tryAddSkill(ProfessionType.GUARD, 1);
        this.guard.playSound(ModSoundEvents.slamGround.get(), 1.0F, 1.0F);
        if (this.guard.level() instanceof ServerLevel sl) {
            RandomSource rnd = this.guard.getRandom();
            for (int i = 0; i < 50; i++) {
                // Count 0 makes the "velocity" the particle motion.
                sl.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, DUST[rnd.nextInt(DUST.length)]),
                        this.guard.getX() + rnd.nextGaussian(), this.guard.getY() + rnd.nextFloat() * 0.5, this.guard.getZ() + rnd.nextGaussian(),
                        0, Mth.nextDouble(rnd, -0.2, 0.2), rnd.nextDouble(), Mth.nextDouble(rnd, -0.2, 0.2), 1.0);
            }
        }
    }

    @Override
    public void tick() {
        this.attackTick--;
    }

    @Override
    public boolean canContinueToUse() {
        return this.attackTick > 0;
    }

    @Override
    public void stop() {
        this.guard.stopServerAnimation(ANIM);
        this.attackTick = 0;
        this.guard.pickupItems(5);
        this.guard.unequipActionItem();
    }
}
