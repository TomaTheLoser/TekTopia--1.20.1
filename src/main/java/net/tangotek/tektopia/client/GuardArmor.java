package net.tangotek.tektopia.client;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.client.cs.CsModel;
import net.tangotek.tektopia.entities.EntityGuard;

/**
 * Shows only the guard model's armor nodes that match what the guard wears (port of RenderGuard.updateArmor).
 * Node names are Armor + slot (Chest, Leg, Head, Feet) + material (Iron, Diamond) + part; "Capt" parts need the captain.
 * Netherite pieces use the Diamond nodes but are drawn by NetheriteArmorLayer with the netherite texture.
 */
public final class GuardArmor {
    private static final EquipmentSlot[] SLOTS = {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.HEAD, EquipmentSlot.FEET};
    private static final String[] PREFIXES = {"ArmorChest", "ArmorLeg", "ArmorHead", "ArmorFeet"};

    private GuardArmor() {
    }

    private static boolean isNetherite(ArmorItem armor) {
        return armor.getMaterial().getName().equals("netherite");
    }

    public static boolean hasNetherite(EntityGuard guard) {
        for (EquipmentSlot slot : SLOTS) {
            if (guard.getItemBySlot(slot).getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == slot && isNetherite(armor)) {
                return true;
            }
        }
        return false;
    }

    /** Main pass: iron/diamond/other armor. Netherite pieces are hidden here. */
    public static void update(CsModel model, EntityGuard guard) {
        apply(model, guard, false);
    }

    /** Netherite pass: only netherite armor nodes visible, every other node skips drawing. */
    public static void showNetherite(CsModel model, EntityGuard guard) {
        model.forEachPart((name, part) -> part.skipDraw = !name.startsWith("Armor"));
        apply(model, guard, true);
    }

    public static void endNetherite(CsModel model) {
        model.forEachPart((name, part) -> part.skipDraw = false);
    }

    private static void apply(CsModel model, EntityGuard guard, boolean netherite) {
        model.forEachPart((name, part) -> {
            if (!name.startsWith("Armor")) {
                return;
            }
            part.visible = false;
            if (guard.isSleeping()) {
                return;
            }
            for (int i = 0; i < SLOTS.length; i++) {
                if (!name.startsWith(PREFIXES[i])) {
                    continue;
                }
                ItemStack stack = guard.getItemBySlot(SLOTS[i]);
                if (stack.getItem() instanceof ArmorItem armor && armor.getEquipmentSlot() == SLOTS[i]) {
                    if (isNetherite(armor) != netherite) {
                        return;
                    }
                    String material = armor.getMaterial().getName();
                    if (!material.equals("iron") && !material.equals("diamond")) {
                        // The model only has iron and diamond sets: netherite and modded armor with toughness 2+ show as diamond,
                        // everything else (gold, chain, leather, weak modded) as iron.
                        material = armor.getMaterial().getToughness() >= 2.0F ? "diamond" : "iron";
                    }
                    String rest = name.substring(PREFIXES[i].length());
                    if (rest.toLowerCase().startsWith(material)) {
                        part.visible = !rest.substring(material.length()).startsWith("Capt") || guard.isCaptain();
                    }
                }
                return;
            }
        });
    }
}
