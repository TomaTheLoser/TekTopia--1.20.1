package net.tangotek.tektopia;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** One creative tab holding every TekTopia item and spawn egg. */
public class ModTab {
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Tektopia.MODID);

    public static final RegistryObject<CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.literal("TekTopia"))
                    .icon(() -> new ItemStack(ModItems.HEART.get()))
                    .displayItems((params, out) -> {
                        ModItems.ITEMS.getEntries().forEach(ro -> out.accept(ro.get()));
                        ModEggs.EGGS.getEntries().forEach(ro -> out.accept(ro.get()));
                    })
                    .build());

    public static void register(IEventBus bus) {
        TABS.register(bus);
    }
}
