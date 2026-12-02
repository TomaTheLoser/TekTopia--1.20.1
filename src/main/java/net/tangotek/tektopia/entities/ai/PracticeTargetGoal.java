package net.tangotek.tektopia.entities.ai;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.tangotek.tektopia.entities.EntityGuard;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Targets a free armor stand inside a barracks to practice on (port of EntityAITrainingTarget). */
public class PracticeTargetGoal extends TargetGoal {
    private final EntityGuard guard;
    private final Predicate<EntityGuard> shouldPred;
    private LivingEntity dummy;
    private VillageStructure structure;

    public PracticeTargetGoal(EntityGuard guard, Predicate<EntityGuard> shouldPred) {
        super(guard, false, false);
        this.guard = guard;
        this.shouldPred = shouldPred;
        this.setFlags(EnumSet.of(Goal.Flag.TARGET));
    }

    @Override
    public boolean canUse() {
        if (!this.guard.isAIFilterEnabled("practice_melee") || !this.guard.hasVillage() || !this.shouldPred.test(this.guard)) {
            return false;
        }
        List<VillageStructure> barracks = this.guard.getVillage().getStructures(VillageStructureType.BARRACKS);
        Collections.shuffle(barracks);
        for (VillageStructure str : barracks) {
            this.dummy = str.getEntitiesInside(ArmorStand.class).stream()
                    .filter(a -> !str.isSpecialBlockOccupied(a.blockPosition())).findAny().orElse(null);
            if (this.dummy != null) {
                this.structure = str;
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.guard.wantsPractice() > 0 && super.canContinueToUse();
    }

    @Override
    protected double getFollowDistance() {
        return 240.0;
    }

    @Override
    public void start() {
        this.guard.setTarget(this.dummy);
        this.structure.occupySpecialBlock(this.dummy.blockPosition());
        super.start();
    }

    @Override
    public void stop() {
        super.stop();
        if (this.structure != null && this.dummy != null) {
            this.structure.vacateSpecialBlock(this.dummy.blockPosition());
        }
        this.dummy = null;
        this.structure = null;
    }
}
