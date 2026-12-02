package net.tangotek.tektopia.storage;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.entities.EntityVillagerTek;

public class VillagerInventory extends SimpleContainer {
    private final EntityVillagerTek owner;

    public VillagerInventory(EntityVillagerTek villager, int slotCount) {
        super(slotCount);
        this.owner = villager;
    }

    /** Original "villagerItems" rule is hard-coded off, so villagers see every item. */
    public static boolean canVillagerSee(ItemStack itemStack) {
        return true;
    }

    private record Match(ItemStack stack, int slot, int score) {
    }

    public List<ItemStack> removeItems(Function<ItemStack, Integer> func, int itemCount) {
        return this.findItems(func, itemCount, true);
    }

    public List<ItemStack> removeItems(Predicate<ItemStack> pred, int itemCount) {
        return this.findItems(p -> pred.test(p) ? 1 : 0, itemCount, true);
    }

    public List<ItemStack> getItems(Predicate<ItemStack> pred, int itemCount) {
        return this.findItems(p -> pred.test(p) ? 1 : 0, itemCount, false);
    }

    public ItemStack getItem(Function<ItemStack, Integer> func) {
        List<ItemStack> items = this.findItems(func, 1, false);
        return !items.isEmpty() ? items.get(0) : ItemStack.EMPTY;
    }

    public List<ItemStack> getItems(Function<ItemStack, Integer> func, int itemCount) {
        return this.findItems(func, itemCount, false);
    }

    public List<ItemStack> getItemsByStack(Function<ItemStack, Integer> func, int itemCount) {
        return this.findItems(func, itemCount, false);
    }

    public int getItemCount(Predicate<ItemStack> pred) {
        return this.getItemCount((Function<ItemStack, Integer>) item -> pred.test(item) ? 1 : -1);
    }

    public int getItemCount(Function<ItemStack, Integer> func) {
        int count = 0;
        for (ItemStack itemStack : this.getItems(func, 0)) {
            count += itemStack.getCount();
        }
        return count;
    }

    public void cloneFrom(VillagerInventory other) {
        for (int i = 0; i < other.getContainerSize(); i++) {
            this.addItem(other.getItem(i));
        }
    }

    public static int countItems(List<ItemStack> items) {
        return items.stream().mapToInt(ItemStack::getCount).sum();
    }

    private List<ItemStack> findItems(Function<ItemStack, Integer> func, int itemCount, boolean remove) {
        List<ItemStack> outList = new ArrayList<>();
        int needed = itemCount > 0 ? itemCount : Integer.MAX_VALUE;
        List<Match> matched = new ArrayList<>();

        for (int i = 0; i < this.getContainerSize(); i++) {
            ItemStack itemStack = this.getItem(i);
            if (canVillagerSee(itemStack)) {
                int score = func.apply(itemStack);
                if (score > 0) {
                    matched.add(new Match(itemStack, i, score));
                }
            }
        }

        matched.sort(Comparator.comparingInt(Match::score));

        for (int i = matched.size() - 1; i >= 0 && needed > 0; i--) {
            Match m = matched.get(i);
            ItemStack itemStack = m.stack();
            if (remove) {
                if (itemStack.getCount() <= needed) {
                    outList.add(itemStack);
                    this.setItem(m.slot(), ItemStack.EMPTY);
                    needed -= itemStack.getCount();
                } else {
                    itemStack.shrink(needed);
                    ItemStack newItem = itemStack.copy();
                    newItem.setCount(needed);
                    outList.add(newItem);
                    needed = 0;
                    this.onInventoryUpdated(newItem);
                }
            } else {
                outList.add(itemStack);
                needed -= itemStack.getCount();
            }
        }
        return outList;
    }

    private void onInventoryUpdated(ItemStack itemStack) {
        if (this.owner != null && !this.owner.level().isClientSide) {
            this.owner.onInventoryUpdated(itemStack);
        }
    }

    public void deleteOverstock(Item itemOuter, int max) {
        this.deleteOverstock((Predicate<ItemStack>) (p -> p.getItem() == itemOuter), max);
    }

    public void deleteOverstock(Predicate<ItemStack> predicate, int max) {
        int count = 0;
        for (int i = 0; i < this.getContainerSize(); i++) {
            ItemStack itemStack = this.getItem(i);
            if (predicate.test(itemStack)) {
                if (count >= max) {
                    this.setItem(i, ItemStack.EMPTY);
                } else if (count + itemStack.getCount() > max) {
                    itemStack.setCount(max - count);
                    this.onInventoryUpdated(itemStack);
                    count = max;
                } else {
                    count += itemStack.getCount();
                }
            }
        }
    }

    public boolean hasSlotFree() {
        for (int i = 0; i < this.getContainerSize(); i++) {
            if (this.getItem(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /** Ported as-is: the original only adds EMPTY stacks here (looks like an original bug). */
    public void mergeItems(VillagerInventory other) {
        for (int i = 0; i < other.getContainerSize(); i++) {
            ItemStack itemStack = other.getItem(i);
            if (itemStack.isEmpty()) {
                this.addItem(itemStack);
            }
        }
    }

    @Override
    public ItemStack addItem(ItemStack stack) {
        ItemStack newItem = stack.copy();
        int emptySlot = -1;

        for (int i = 0; i < this.getContainerSize(); i++) {
            ItemStack oldItem = this.getItem(i);
            if (oldItem.isEmpty() && emptySlot < 0) {
                emptySlot = i;
            } else if (areItemsStackable(oldItem, newItem)) {
                int j = Math.min(this.getMaxStackSize(), oldItem.getMaxStackSize());
                int k = Math.min(newItem.getCount(), j - oldItem.getCount());
                if (k > 0) {
                    oldItem.grow(k);
                    newItem.shrink(k);
                    if (newItem.isEmpty()) {
                        this.onInventoryUpdated(oldItem);
                        this.setChanged();
                        return ItemStack.EMPTY;
                    }
                }
            }
        }

        if (emptySlot >= 0 && !newItem.isEmpty()) {
            this.setItem(emptySlot, newItem);
            return ItemStack.EMPTY;
        }
        if (newItem.getCount() != stack.getCount()) {
            this.setChanged();
        }
        return newItem;
    }

    @Override
    public ItemStack removeItemNoUpdate(int index) {
        ItemStack itemStack = super.removeItemNoUpdate(index);
        if (!itemStack.isEmpty()) {
            this.onInventoryUpdated(itemStack);
        }
        return itemStack;
    }

    @Override
    public void setItem(int index, ItemStack stack) {
        ItemStack oldItem = this.getItem(index);
        super.setItem(index, stack);
        if (!oldItem.isEmpty()) {
            this.onInventoryUpdated(oldItem);
        }
        this.onInventoryUpdated(stack);
    }

    public static boolean areItemsStackable(ItemStack a, ItemStack b) {
        return ItemStack.isSameItemSameTags(a, b);
    }

    public void writeNBT(CompoundTag compound) {
        ListTag list = new ListTag();
        for (int i = 0; i < this.getContainerSize(); i++) {
            ItemStack itemStack = this.getItem(i);
            if (!itemStack.isEmpty()) {
                list.add(itemStack.save(new CompoundTag()));
            }
        }
        compound.put("Inventory", list);
    }

    public void readNBT(CompoundTag compound) {
        this.clearContent();
        ListTag list = compound.getList("Inventory", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            ItemStack itemStack = ItemStack.of(list.getCompound(i));
            if (!itemStack.isEmpty()) {
                this.addItem(itemStack);
            }
        }
    }
}
