package net.tangotek.tektopia.entities.ai;

import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Walks to a position chosen by a function when a predicate holds (port of EntityAIGenericMove). */
public class GenericMoveGoal extends VillagerMoveToGoal {
    private final Predicate<EntityVillagerTek> shouldPred;
    private final Function<EntityVillagerTek, BlockPos> whereFunc;

    public GenericMoveGoal(EntityVillagerTek villager, Predicate<EntityVillagerTek> shouldPred,
                           Function<EntityVillagerTek, BlockPos> whereFunc) {
        super(villager);
        this.shouldPred = shouldPred;
        this.whereFunc = whereFunc;
    }

    @Override
    public boolean canUse() {
        return this.villager.isAITick() && this.villager.hasVillage() && this.shouldPred.test(this.villager) && super.canUse();
    }

    @Override
    protected BlockPos getDestinationBlock() {
        return this.whereFunc.apply(this.villager);
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(EntityVillagerTek.MovementMode.WALK);
    }

    @Override
    protected boolean isNearWalkPos() {
        return this.destinationPos != null && this.villager.blockPosition().distSqr(this.destinationPos) < 4.0;
    }
}
