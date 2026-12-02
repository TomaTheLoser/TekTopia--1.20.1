package net.tangotek.tektopia.entities.ai;

import java.util.EnumSet;
import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.entities.EntityGuard;

/** Salutes a player (or the captain) standing nearby, at most once per 2 minutes (port of EntityAISalute). */
public class GuardSaluteGoal extends Goal {
    private static final String ANIM = "villager_salute";
    private final EntityGuard guard;
    private LivingEntity target;
    private long lastSalute = 0L;
    private int saluteTime = 0;

    public GuardSaluteGoal(EntityGuard guard) {
        this.guard = guard;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        if (!this.guard.isAITick("salute") || this.guard.level().getGameTime() - this.lastSalute <= 2400L || this.guard.isSleeping()
                || this.guard.getTarget() != null || !this.guard.hasVillage() || this.guard.getVillage().enemySeenRecently()) {
            return false;
        }
        this.target = this.guard.level().getNearestPlayer(this.guard, 12.0);
        if (this.target != null) {
            return true;
        }
        if (!this.guard.isCaptain()) {
            List<EntityGuard> captains = this.guard.level().getEntitiesOfClass(EntityGuard.class, this.guard.getBoundingBox().inflate(12.0),
                    EntityGuard::isCaptain);
            if (!captains.isEmpty()) {
                this.target = captains.get(0);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.lastSalute = this.guard.level().getGameTime();
        this.saluteTime = 50;
        this.guard.getNavigation().stop();
        this.guard.equipActionItem(ItemStack.EMPTY);
        this.guard.playServerAnimation(ANIM);
        this.guard.faceLocation(this.target.getX(), this.target.getZ());
    }

    @Override
    public boolean canContinueToUse() {
        return this.saluteTime > 0;
    }

    @Override
    public void tick() {
        if (this.saluteTime == 10) {
            this.guard.stopServerAnimation(ANIM);
            if (this.guard.getRandom().nextInt(3) == 0) {
                this.guard.modifyHappy(2);
            }
        }
        this.guard.getLookControl().setLookAt(this.target, 30.0F, 30.0F);
        this.saluteTime--;
    }

    @Override
    public void stop() {
        this.guard.unequipActionItem();
        this.guard.stopServerAnimation(ANIM);
        this.saluteTime = 0;
        this.target = null;
    }
}
