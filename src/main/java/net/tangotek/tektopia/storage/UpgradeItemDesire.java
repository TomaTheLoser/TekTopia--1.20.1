package net.tangotek.tektopia.storage;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Wants the best-scoring items (tools, food): fetches anything scoring above what is already carried. */
public class UpgradeItemDesire extends ItemDesire {
    int scoreCutoff;
    int currentlyHaveIdeal = 0;
    Function<ItemStack, Integer> upgradeFunction = p -> {
        int diff = this.neededItemFunction.apply(p) - this.scoreCutoff;
        return diff > 0 ? diff : -1;
    };

    public UpgradeItemDesire(String name, Function<ItemStack, Integer> itemFunction, int required, int ideal, int limit, Predicate<EntityVillagerTek> should) {
        super(name, itemFunction, required, ideal, limit, should);
    }

    @Override
    public void onStorageUpdated(EntityVillagerTek villager, ItemStack updatedItem) {
        if (this.upgradeFunction.apply(updatedItem) > 0) {
            this.storageDirty = true;
        }
    }

    @Override
    protected void updateStorage(EntityVillagerTek villager) {
        if (this.storageDirty && villager.hasVillage()) {
            this.pickUpChest = villager.getVillage().getStorageChestWithItem(this.upgradeFunction);
            this.storageDirty = false;
        }
    }

    @Override
    protected void updateSelf(EntityVillagerTek villager) {
        if (this.selfDirty && villager.hasVillage()) {
            List<ItemStack> itemList = villager.getInventory().getItems(this.neededItemFunction, 0);
            this.currentlyHave = 0;
            this.currentlyHaveIdeal = 0;
            int cutOff = 0;
            for (ItemStack item : itemList) {
                this.currentlyHave += item.getCount();
                if (this.currentlyHave >= this.idealCount && cutOff <= 0) {
                    cutOff = this.neededItemFunction.apply(item);
                    this.currentlyHaveIdeal = this.currentlyHave;
                }
            }
            if (cutOff != this.scoreCutoff) {
                this.scoreCutoff = cutOff;
                this.storageDirty = true;
            }
            this.selfDirty = false;
        }
    }

    @Override
    public boolean shouldPickUp(EntityVillagerTek villager) {
        if ((this.shouldNeed == null || this.shouldNeed.test(villager)) && villager.hasVillage()) {
            this.update(villager);
            return this.pickUpChest != null;
        }
        return false;
    }

    @Override
    protected Function<ItemStack, Integer> getStoragePickUpFunction() {
        return this.upgradeFunction;
    }

    @Override
    protected int getQuantityToTake(EntityVillagerTek villager, ItemStack item) {
        int thisScore = this.neededItemFunction.apply(item);
        if (thisScore < 0) {
            return item.getCount();
        }
        Function<ItemStack, Integer> betterThan = p -> this.neededItemFunction.apply(p) - thisScore >= 0 ? 1 : -1;
        int itemsToTake = this.idealCount - villager.getInventory().getItemCount(betterThan);
        return Math.min(itemsToTake, item.getCount());
    }

    @Override
    public int getDeliverToStorage(EntityVillagerTek villager, ItemStack itemStack) {
        this.update(villager);
        int thisScore = this.neededItemFunction.apply(itemStack);
        if (thisScore < 0) {
            return itemStack.getCount();
        }
        int thisLimit = villager.isStoragePriority() ? this.idealCount : this.limitCount;
        if (this.currentlyHave - thisLimit > 0) {
            if (thisScore < this.scoreCutoff) {
                return Math.min(this.currentlyHave - this.idealCount, itemStack.getCount());
            }
            if (thisScore == this.scoreCutoff) {
                return Math.min(this.currentlyHaveIdeal - this.idealCount, itemStack.getCount());
            }
        }
        return 0;
    }
}
