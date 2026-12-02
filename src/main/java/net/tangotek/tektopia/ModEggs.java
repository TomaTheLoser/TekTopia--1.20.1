package net.tangotek.tektopia;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

/** One spawn egg per profession entity (the nitwit egg stays in ModItems). */
public class ModEggs {
    public static final DeferredRegister<Item> EGGS = DeferredRegister.create(ForgeRegistries.ITEMS, Tektopia.MODID);

    static {
        ModProfessions.TYPES.forEach((pt, type) -> {
            if (pt == ProfessionType.ARCHITECT || pt == ProfessionType.TRADESMAN) {
                return;
            }
            EGGS.register(pt.name + "_spawn_egg",
                () -> new ForgeSpawnEggItem(type, 0x8B5A2B, 0x3E7A2B, new Item.Properties()) {
                    @Override
                    public Component getName(ItemStack stack) {
                        return Component.literal(pt.name.substring(0, 1).toUpperCase() + pt.name.substring(1) + " Spawn Egg");
                    }
                });
        });
    }

    public static void register(IEventBus bus) {
        EGGS.register(bus);
    }
}
