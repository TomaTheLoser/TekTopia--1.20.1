package net.tangotek.tektopia.storage;

import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/**
 * What a villager wants to carry: below `required` it fetches from storage, up to `ideal`;
 * anything above `limit` is delivered back. Port of the original ItemDesire.
 */
public class ItemDesire {
    protected boolean selfDirty = true;
    protected boolean storageDirty = true;
    protected final int idealCount;
    protected final int requiredCount;
    protected final int limitCount;
    protected int currentlyHave;
    protected Function<ItemStack, Integer> neededItemFunction;
    protected final Predicate<EntityVillagerTek> shouldNeed;
    private final String debugName;
    protected ChestBlockEntity pickUpChest;

    public ItemDesire(Item item, int required, int ideal, int limit, Predicate<EntityVillagerTek> shouldNeed) {
        this(item.getDescriptionId(), (Function<ItemStack, Integer>) (p -> p.getItem() == item ? 1 : -1), required, ideal, limit, shouldNeed);
    }

    public ItemDesire(String name, Predicate<ItemStack> pred, int required, int ideal, int limit, Predicate<EntityVillagerTek> shouldNeed) {
        this(name, (Function<ItemStack, Integer>) (p -> pred.test(p) ? 1 : -1), required, ideal, limit, shouldNeed);
    }

    public ItemDesire(String name, Function<ItemStack, Integer> itemFunction, int required, int ideal, int limit, Predicate<EntityVillagerTek> should) {
        this.neededItemFunction = itemFunction;
        this.idealCount = Math.max(ideal, required);
        this.limitCount = Math.max(this.idealCount, limit);
        this.requiredCount = required;
        this.shouldNeed = should;
        this.currentlyHave = 0;
        this.debugName = name;
    }

    public String name() {
        return this.debugName;
    }

    public void forceUpdate() {
        this.storageDirty = true;
        this.selfDirty = true;
    }

    public void onInventoryUpdated(EntityVillagerTek villager, ItemStack updatedItem) {
        if (this.neededItemFunction.apply(updatedItem) > 0) {
            this.selfDirty = true;
        }
    }

    public void onStorageUpdated(EntityVillagerTek villager, ItemStack updatedItem) {
        if (this.neededItemFunction.apply(updatedItem) > 0) {
            this.storageDirty = true;
        }
    }

    protected int getItemsHave(EntityVillagerTek villager) {
        return villager.getInventory().getItemCount(this.neededItemFunction);
    }

    protected void updateStorage(EntityVillagerTek villager) {
        if (this.storageDirty && villager.hasVillage()) {
            if (this.currentlyHave < this.idealCount) {
                this.pickUpChest = villager.getVillage().getStorageChestWithItem(this.neededItemFunction);
            } else {
                this.pickUpChest = null;
            }
            this.storageDirty = false;
        }
    }

    protected void updateSelf(EntityVillagerTek villager) {
        if (this.selfDirty) {
            int oldHave = this.currentlyHave;
            this.currentlyHave = this.getItemsHave(villager);
            if (this.currentlyHave < oldHave) {
                this.storageDirty = true;
            }
            this.selfDirty = false;
        }
    }

    protected void update(EntityVillagerTek villager) {
        this.updateSelf(villager);
        this.updateStorage(villager);
    }

    public ChestBlockEntity getPickUpChest(EntityVillagerTek villager) {
        this.update(villager);
        if (this.pickUpChest != null && this.pickUpChest.isRemoved()) {
            this.pickUpChest = null;
        }
        return this.pickUpChest;
    }

    public boolean shouldPickUp(EntityVillagerTek villager) {
        if ((this.shouldNeed == null || this.shouldNeed.test(villager)) && villager.hasVillage() && villager.isWorkTime()) {
            this.update(villager);
            if (this.currentlyHave < this.idealCount && this.pickUpChest != null) {
                if (villager.isStoragePriority()) {
                    return true;
                }
                return this.currentlyHave < this.requiredCount;
            }
        }
        return false;
    }

    protected Function<ItemStack, Integer> getStoragePickUpFunction() {
        return this.neededItemFunction;
    }

    protected int getQuantityToTake(EntityVillagerTek villager, ItemStack item) {
        return Math.min(this.idealCount - this.currentlyHave, item.getCount());
    }

    public ItemStack pickUpItems(EntityVillagerTek villager) {
        if (this.shouldPickUp(villager)) {
            ChestBlockEntity chest = this.getPickUpChest(villager);
            if (chest == null) {
                return ItemStack.EMPTY;
            }
            ItemStack bestItem = null;
            int bestSlot = 0;
            int bestScore = 0;
            for (int d = 0; d < chest.getContainerSize(); d++) {
                ItemStack chestStack = chest.getItem(d);
                if (!chestStack.isEmpty()) {
                    int thisScore = this.getStoragePickUpFunction().apply(chestStack);
                    if (thisScore > bestScore) {
                        bestItem = chestStack;
                        bestScore = thisScore;
                        bestSlot = d;
                    }
                }
            }
            if (bestItem != null) {
                villager.throttledSadness(-2);
                int quantityToTake = this.getQuantityToTake(villager, bestItem);
                villager.equipActionItem(bestItem);
                ItemStack newStack = bestItem.split(quantityToTake);
                chest.setChanged();
                if (newStack.isEmpty()) {
                    villager.getDesireSet().forceUpdate();
                } else {
                    villager.getVillage().onStorageChange(chest, bestSlot, newStack);
                }
                return newStack;
            }
        }
        return ItemStack.EMPTY;
    }

    /** How many of this stack the villager should hand in because of this desire (0 = keep). */
    public int getDeliverToStorage(EntityVillagerTek villager, ItemStack itemStack) {
        this.update(villager);
        if (this.neededItemFunction.apply(itemStack) < 0) {
            return itemStack.getCount();
        }
        int thisLimit = villager.isStoragePriority() ? this.idealCount : this.limitCount;
        return this.currentlyHave - thisLimit > 0 ? Math.min(this.currentlyHave - this.idealCount, itemStack.getCount()) : 0;
    }
}
