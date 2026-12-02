package net.tangotek.tektopia.items;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.VillageItemTags;

public class ItemStructureToken extends Item {
    private final int cost;

    public ItemStructureToken(Item.Properties props, int cost) {
        super(props.stacksTo(1));
        this.cost = cost;
    }

    public int getBaseCost() {
        return cost;
    }

    /** Glows in an item frame once the village accepts the structure (original hasEffect). */
    @Override
    public boolean isFoil(ItemStack stack) {
        return stack.isFramed() && VillageItemTags.isTaggedItem(stack, ItemTagType.STRUCTURE);
    }

    // TODO: getCost(Village) price scaling, town hall capability, tooltip
}
