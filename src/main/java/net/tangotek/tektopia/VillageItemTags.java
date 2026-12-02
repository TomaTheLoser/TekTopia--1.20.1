package net.tangotek.tektopia;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** Item tag helpers (from the original ModItems). */
public class VillageItemTags {
    private static final String VILLAGE = "village";
    private static final String VILLAGE_ID = "villageId";

    public static boolean isTaggedItem(ItemStack stack, ItemTagType tag) {
        CompoundTag t = stack.getTagElement(VILLAGE);
        return t != null && t.getBoolean(tag.tag);
    }

    public static ItemStack makeTaggedItem(ItemStack stack, ItemTagType tag) {
        if (!isTaggedItem(stack, tag)) {
            stack.getOrCreateTagElement(VILLAGE).putBoolean(tag.tag, true);
        }
        return stack;
    }

    public static ItemStack createTaggedItem(Item item, ItemTagType tag) {
        return makeTaggedItem(new ItemStack(item), tag);
    }

    public static ItemStack untagItem(ItemStack stack, ItemTagType tag) {
        if (isTaggedItem(stack, tag)) {
            stack.getOrCreateTagElement(VILLAGE).putBoolean(tag.tag, false);
        }
        return stack;
    }

    public static void bindItemToVillage(ItemStack stack, Village v) {
        stack.getOrCreateTagElement(VILLAGE).putUUID(VILLAGE_ID, v.getTownData().getUUID());
    }

    public static boolean isItemVillageBound(ItemStack stack) {
        CompoundTag t = stack.getTagElement(VILLAGE);
        return t != null && t.hasUUID(VILLAGE_ID);
    }

    public static boolean isItemVillageBound(ItemStack stack, Village v) {
        CompoundTag t = stack.getTagElement(VILLAGE);
        return t != null && t.hasUUID(VILLAGE_ID) && t.getUUID(VILLAGE_ID).equals(v.getTownData().getUUID());
    }
}
