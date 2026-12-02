package net.tangotek.tektopia.entities;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.AABB;
import net.tangotek.tektopia.tickjob.TickJob;

/**
 * Captain's courage aura (port of EntityCaptainAura): for 2 seconds every villager standing in a 3 block box
 * around the spot gets Resistance, while a firework ring grows outward. Driven by the guard's own tick jobs.
 */
public class CaptainAura implements Runnable {
    private static final int DURATION = 40;
    private static final float START_RADIUS = 3.0F;
    private static final float RADIUS_PER_TICK = 0.5F;

    private final EntityGuard guard;
    private final ServerLevel level;
    private final double x;
    private final double y;
    private final double z;
    private float radius = START_RADIUS;
    private int age = 0;

    private CaptainAura(EntityGuard guard, ServerLevel level) {
        this.guard = guard;
        this.level = level;
        this.x = guard.getX();
        this.y = guard.getY();
        this.z = guard.getZ();
    }

    public static void start(EntityGuard guard) {
        if (guard.level() instanceof ServerLevel sl) {
            new CaptainAura(guard, sl).schedule();
        }
    }

    private void schedule() {
        this.guard.addJob(new TickJob(1, 0, false, this));
    }

    @Override
    public void run() {
        this.radius += RADIUS_PER_TICK;
        if (++this.age >= DURATION) {
            return;
        }
        double radiusSq = this.radius * this.radius;
        AABB box = new AABB(this.x - START_RADIUS, this.y, this.z - START_RADIUS, this.x + START_RADIUS, this.y + 0.5, this.z + START_RADIUS);
        for (EntityVillagerTek v : this.level.getEntitiesOfClass(EntityVillagerTek.class, box)) {
            if (v.distanceToSqr(this.x, this.y, this.z) < radiusSq) {
                v.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 100));
            }
        }
        for (int i = 0; i < 10; i++) {
            float angle = this.level.random.nextFloat() * ((float) Math.PI * 2);
            // Count 0 makes the "velocity" the particle motion.
            this.level.sendParticles(ParticleTypes.FIREWORK, this.x + Mth.cos(angle) * this.radius, this.y, this.z + Mth.sin(angle) * this.radius,
                    0, 0.0, Math.random() * 0.01 + 0.01, 0.0, 1.0);
        }
        this.schedule();
    }
}
