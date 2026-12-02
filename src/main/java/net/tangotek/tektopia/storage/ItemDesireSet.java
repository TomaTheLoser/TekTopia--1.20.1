package net.tangotek.tektopia.storage;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.entities.crafting.Recipe;

/** A villager's list of desires plus the "what should I hand in to storage" logic. */
public class ItemDesireSet {
    protected List<ItemDesire> itemDesires = new ArrayList<>();
    protected boolean deliveryDirty = true;
    protected int deliveryId = 0;
    protected int deliverySlot = -1;
    protected int deliveryCount = 0;
    protected int totalDeliverySize = 0;

    public void clear() {
        this.itemDesires.clear();
    }

    public void addItemDesire(ItemDesire desire) {
        this.itemDesires.add(desire);
    }

    /** The villager fetches each ingredient of the recipe from storage while it should craft it. */
    public void addRecipeDesire(Recipe r) {
        for (Recipe.Need need : r.getNeeds()) {
            java.util.function.Predicate<EntityVillagerTek> shouldNeed = p -> p.isAIFilterEnabled(r.getAiFilter());
            if (r.shouldCraft != null) {
                shouldNeed = shouldNeed.and(r.shouldCraft);
            }
            this.addItemDesire(new ItemDesire(need.name(), need.match(), need.count(),
                    need.count() * r.idealCount, need.count() * r.limitCount, shouldNeed));
        }
    }

    public void forceUpdate() {
        this.itemDesires.forEach(ItemDesire::forceUpdate);
        this.deliveryDirty = true;
    }

    public void onStorageUpdated(EntityVillagerTek villager, ItemStack storageItem) {
        this.itemDesires.forEach(d -> d.onStorageUpdated(villager, storageItem));
    }

    public void onInventoryUpdated(EntityVillagerTek villager, ItemStack updatedItem) {
        this.itemDesires.forEach(d -> d.onInventoryUpdated(villager, updatedItem));
        this.deliveryDirty = true;
    }

    public ItemDesire getNeededDesire(EntityVillagerTek villager) {
        for (ItemDesire d : this.itemDesires) {
            if (d.shouldPickUp(villager)) {
                return d;
            }
        }
        return null;
    }

    private void updateDeliveryList(EntityVillagerTek villager) {
        if (this.deliveryDirty && villager.hasVillage()) {
            this.deliverySlot = -1;
            this.deliveryCount = 0;
            this.totalDeliverySize = 0;
            int bestValue = 0;
            for (int i = villager.getInventory().getContainerSize() - 1; i >= 0; i--) {
                ItemStack itemStack = villager.getInventory().getItem(i);
                if (itemStack.isEmpty()) {
                    continue;
                }
                int minDeliver = Integer.MAX_VALUE;
                for (ItemDesire desire : this.itemDesires) {
                    int toDeliver = desire.getDeliverToStorage(villager, itemStack);
                    if (toDeliver <= 0) {
                        minDeliver = Integer.MAX_VALUE;
                        break;
                    }
                    if (toDeliver < minDeliver) {
                        minDeliver = toDeliver;
                    }
                }
                // No desire at all covers this item: it is surplus, hand in the whole stack.
                if (this.itemDesires.isEmpty()) {
                    minDeliver = itemStack.getCount();
                }
                if (minDeliver < Integer.MAX_VALUE) {
                    int value = minDeliver; // the original item value is 1 for every item
                    if (value > bestValue) {
                        bestValue = value;
                        this.deliveryCount = minDeliver;
                        this.deliverySlot = i;
                    }
                    this.totalDeliverySize += value;
                }
            }
            this.deliveryDirty = false;
            this.deliveryId++;
        }
    }

    public int getDeliveryId(EntityVillagerTek villager, int requiredDeliverSize) {
        this.updateDeliveryList(villager);
        return this.totalDeliverySize >= requiredDeliverSize ? this.deliveryId : 0;
    }

    public boolean isDeliveryMatch(int id) {
        return this.deliveryId == id;
    }

    public ItemStack getDeliveryItemCopy(EntityVillagerTek villager) {
        this.updateDeliveryList(villager);
        if (this.deliverySlot >= 0) {
            ItemStack deliverItem = villager.getInventory().getItem(this.deliverySlot).copy();
            deliverItem.setCount(this.deliveryCount);
            return deliverItem;
        }
        return ItemStack.EMPTY;
    }

    public boolean deliverItems(EntityVillagerTek villager, ChestBlockEntity destInv, int deliveryCheckId) {
        if (this.deliveryId != deliveryCheckId || this.deliverySlot < 0) {
            this.deliveryDirty = true;
            return false;
        }
        ItemStack removedStack = villager.getInventory().removeItem(this.deliverySlot, this.deliveryCount);
        if (removedStack.isEmpty()) {
            this.deliveryDirty = true;
            return false;
        }
        villager.onInventoryUpdated(removedStack);
        if (!this.deliverOneItem(removedStack, destInv, villager)) {
            villager.getInventory().addItem(removedStack);
            this.deliveryDirty = true;
            return false;
        }
        return true;
    }

    private boolean deliverOneItem(ItemStack sourceStack, ChestBlockEntity destChest, EntityVillagerTek villager) {
        int emptySlot = -1;
        for (int d = 0; d < destChest.getContainerSize(); d++) {
            ItemStack destStack = destChest.getItem(d);
            if (destStack.isEmpty()) {
                if (emptySlot < 0) {
                    emptySlot = d;
                }
            } else if (VillagerInventory.areItemsStackable(destStack, sourceStack)) {
                int k = Math.min(sourceStack.getCount(), destStack.getMaxStackSize() - destStack.getCount());
                if (k > 0) {
                    destStack.grow(k);
                    destChest.setChanged();
                    if (villager.hasVillage()) {
                        villager.getVillage().onStorageChange(destChest, d, destStack);
                    }
                    sourceStack.shrink(k);
                    if (sourceStack.isEmpty()) {
                        return true;
                    }
                }
            }
        }
        if (emptySlot >= 0) {
            destChest.setItem(emptySlot, sourceStack);
            destChest.setChanged();
            if (villager.hasVillage()) {
                villager.getVillage().onStorageChange(destChest, emptySlot, sourceStack);
            }
            return true;
        }
        return false;
    }
}
