package net.tangotek.tektopia.entities;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.ai.BlessGoal;
import net.tangotek.tektopia.entities.ai.HealGoal;

/** Cleric: heals wounded villagers and blesses unhappy ones. Sleeps at a staggered hour so one is usually awake. */
public class EntityCleric extends EntityProfession {
    public EntityCleric(EntityType<? extends EntityProfession> type, Level level) {
        super(type, level, ProfessionType.CLERIC);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(49, new HealGoal(this, 16.0));
        this.goalSelector.addGoal(50, new BlessGoal(this, 12.0));
    }

    @Override
    public void attachToVillage(Village v) {
        super.attachToVillage(v);
        this.sleepOffset = v.getNextClericSleepOffset();
    }

    /** Clerics stand their ground. */
    @Override
    public boolean isFleeFrom(Entity e) {
        return false;
    }

    @Override
    public MovementMode getDefaultMovement() {
        return this.hasVillage() && this.village.enemySeenRecently() ? MovementMode.RUN : super.getDefaultMovement();
    }

    // ---- Spell effects (server-driven, so no client animation triggers are needed) ----

    public void playCastSound(SoundEvent sound) {
        this.playCastSound(this, sound);
    }

    public void playCastSound(Entity at, SoundEvent sound) {
        this.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.NEUTRAL, 1.0F,
                this.getRandom().nextFloat() * 0.2F + 0.9F);
    }

    /** Cyan swirls at both hands. */
    public void spawnHandParticles() {
        if (this.level() instanceof ServerLevel sl) {
            float f = this.yBodyRot * ((float) Math.PI / 180F) + Mth.cos(this.tickCount * 0.6662F) * 0.25F;
            double dx = Mth.cos(f) * 0.6;
            double dz = Mth.sin(f) * 0.6;
            // Count 0 makes the "velocity" the particle colour (r, g, b).
            sl.sendParticles(ParticleTypes.ENTITY_EFFECT, this.getX() + dx, this.getY() + 2.0, this.getZ() + dz, 0, 0.0, 1.0, 1.0, 1.0);
            sl.sendParticles(ParticleTypes.ENTITY_EFFECT, this.getX() - dx, this.getY() + 2.0, this.getZ() - dz, 0, 0.0, 1.0, 1.0, 1.0);
        }
    }

    public void spawnTargetParticles(Entity target, int count) {
        if (this.level() instanceof ServerLevel sl) {
            for (int i = 0; i < count; i++) {
                sl.sendParticles(ParticleTypes.HAPPY_VILLAGER,
                        target.getX() + this.getRandom().nextGaussian() * 0.5,
                        target.getY() + this.getRandom().nextDouble() * 2.0,
                        target.getZ() + this.getRandom().nextGaussian() * 0.5, 0, 0.0, 0.8, 0.0, 1.0);
            }
        }
    }
}
