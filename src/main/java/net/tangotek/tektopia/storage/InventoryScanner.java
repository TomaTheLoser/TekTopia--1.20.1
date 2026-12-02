package net.tangotek.tektopia.storage;

import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

/** Watches one container slot per call and reports when a slot's stack size changed. */
public class InventoryScanner {
    private final Container inv;
    private int slot = 0;
    private final int[] slotHashes;

    public InventoryScanner(Container i) {
        this.inv = i;
        this.slotHashes = new int[i.getContainerSize()];
    }

    public int tickSlot() {
        this.slot++;
        if (this.slot >= this.inv.getContainerSize()) {
            this.slot = 0;
        }
        int hash = this.getSlotHash(this.slot);
        if (hash != this.slotHashes[this.slot]) {
            this.slotHashes[this.slot] = hash;
            return this.slot;
        }
        return -1;
    }

    public void updateSlotSilent(int slot) {
        if (slot >= 0 && slot < this.slotHashes.length) {
            this.slotHashes[slot] = this.getSlotHash(slot);
        }
    }

    public ItemStack getChangedItem() {
        return this.inv.getItem(this.slot);
    }

    private int getSlotHash(int slot) {
        return this.inv.getItem(slot).getCount();
    }
}
