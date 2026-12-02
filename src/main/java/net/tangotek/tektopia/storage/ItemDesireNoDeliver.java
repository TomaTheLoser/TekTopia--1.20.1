package net.tangotek.tektopia.storage;

import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Like ItemDesire, but matching items are never handed in to storage. */
public class ItemDesireNoDeliver extends ItemDesire {
    public ItemDesireNoDeliver(String name, Predicate<ItemStack> pred, int required, int ideal, int limit, Predicate<EntityVillagerTek> shouldNeed) {
        super(name, pred, required, ideal, limit, shouldNeed);
    }

    @Override
    public int getDeliverToStorage(EntityVillagerTek villager, ItemStack itemStack) {
        return this.neededItemFunction.apply(itemStack) < 0 ? itemStack.getCount() : 0;
    }
}
