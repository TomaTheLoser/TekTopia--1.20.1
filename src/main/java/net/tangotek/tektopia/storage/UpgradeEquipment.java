package net.tangotek.tektopia.storage;

import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Wants a better item for an equipment slot: equips the best one it carries and fetches upgrades from storage. */
public class UpgradeEquipment extends ItemDesire {
    private final Function<ItemStack, Integer> upgradeFunction;
    private final EquipmentSlot equipSlot;
    private int currentScore = 0;

    public UpgradeEquipment(String name, Function<ItemStack, Integer> itemFunction, EquipmentSlot equipSlot, Predicate<EntityVillagerTek> should) {
        super(name, itemFunction, 0, 0, 0, should);
        this.equipSlot = equipSlot;
        this.upgradeFunction = p -> {
            int diff = this.neededItemFunction.apply(p) - this.currentScore;
            return diff > 0 ? diff : -1;
        };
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
        if (this.selfDirty) {
            int oldScore = this.currentScore;
            villager.equipBestGear(this.equipSlot, this.neededItemFunction);
            this.currentScore = this.neededItemFunction.apply(villager.getGear(this.equipSlot));
            if (this.currentScore != oldScore) {
                this.storageDirty = true;
            }
            this.selfDirty = false;
        }
    }

    @Override
    public boolean shouldPickUp(EntityVillagerTek villager) {
        if ((this.shouldNeed == null || this.shouldNeed.test(villager)) && villager.hasVillage() && villager.isWorkTime()) {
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
        return Math.min(1, item.getCount());
    }

    @Override
    public int getDeliverToStorage(EntityVillagerTek villager, ItemStack itemStack) {
        this.update(villager);
        return itemStack.getCount();
    }
}
