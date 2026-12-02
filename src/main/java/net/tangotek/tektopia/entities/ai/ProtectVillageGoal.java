package net.tangotek.tektopia.entities.ai;

import java.util.EnumSet;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Targets the village's closest known enemy (port of EntityAIProtectVillage). */
public class ProtectVillageGoal extends TargetGoal {
    private final EntityVillagerTek villager;
    private final Predicate<EntityVillagerTek> shouldPred;
    private LivingEntity enemy;

    public ProtectVillageGoal(EntityVillagerTek villager, Predicate<EntityVillagerTek> shouldPred) {
        super(villager, false, false);
        this.villager = villager;
        this.shouldPred = shouldPred;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!this.villager.hasVillage() || !this.shouldPred.test(this.villager)) {
            return false;
        }
        LivingEntity e = this.villager.getVillage().getEnemyTarget(this.villager);
        if (e == null || !e.isAlive() || !this.villager.getVillage().isInVillage(e.blockPosition())) {
            return false;
        }
        this.enemy = e;
        return true;
    }

    @Override
    protected double getFollowDistance() {
        return 240.0;
    }

    @Override
    public void start() {
        this.villager.setTarget(this.enemy);
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        if (this.villager.isAITick() && this.villager.hasVillage() && this.enemy != this.villager.getVillage().getEnemyTarget(this.villager)) {
            return false;
        }
        return super.canContinueToUse();
    }
}
