package net.tangotek.tektopia.entities.ai;

import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Walks to wanted dropped items (saplings, apples) until the villager holds enough (port of EntityAIPickUpItem). */
public class PickUpItemGoal extends VillagerMoveToGoal {
    public record PickUpData(Predicate<ItemStack> match, int quantity, String aiFilter) {
    }

    private final List<PickUpData> pickUps;
    private final int chance;
    private ItemEntity target;

    public PickUpItemGoal(EntityVillagerTek v, List<PickUpData> pickUps, int chance) {
        super(v);
        this.pickUps = pickUps;
        this.chance = chance;
    }

    @Override
    public boolean canUse() {
        return this.villager.isAITick() && this.villager.hasVillage() && this.villager.isWorkTime()
                && this.villager.getRandom().nextInt(this.chance) == 0 && super.canUse();
    }

    @Override
    protected BlockPos getDestinationBlock() {
        this.target = this.villager.level().getEntitiesOfClass(ItemEntity.class, this.villager.getBoundingBox().inflate(20.0, 10.0, 20.0), this::wanted)
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(this.villager))).orElse(null);
        return this.target != null ? this.target.blockPosition() : null;
    }

    private boolean wanted(ItemEntity e) {
        if (e.isRemoved() || !this.villager.getVillage().getPathingGraph().isInGraph(e.blockPosition())) {
            return false;
        }
        ItemStack stack = e.getItem();
        for (PickUpData d : this.pickUps) {
            if (this.villager.isAIFilterEnabled(d.aiFilter()) && d.match().test(stack)
                    && this.villager.getInventory().getItemCount((Predicate<ItemStack>) i -> ItemStack.isSameItemSameTags(i, stack)) < d.quantity()) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected BlockPos findWalkPos() {
        return this.destinationPos;
    }

    @Override
    public boolean canContinueToUse() {
        return this.target != null && this.target.isAlive() && super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    protected void onArrival() {
        this.villager.pickupItems(4);
        super.onArrival();
    }

    @Override
    public void stop() {
        this.target = null;
        super.stop();
    }
}
