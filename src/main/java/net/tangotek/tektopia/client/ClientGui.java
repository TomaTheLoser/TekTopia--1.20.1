package net.tangotek.tektopia.client;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.tangotek.tektopia.ModMenus;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.gui.GuiVillager;

/** Binds the villager menu to its screen. */
@Mod.EventBusSubscriber(modid = Tektopia.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientGui {
    @SubscribeEvent
    public static void onClientSetup(FMLClientSetupEvent event) {
        event.enqueueWork(() -> MenuScreens.register(ModMenus.VILLAGER.get(), GuiVillager::new));
    }
}
