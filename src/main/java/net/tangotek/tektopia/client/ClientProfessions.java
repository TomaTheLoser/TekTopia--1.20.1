package net.tangotek.tektopia.client;

import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.tangotek.tektopia.ModEntities;
import net.tangotek.tektopia.ModProfessions;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Tektopia;

/** Registers the CraftStudio renderer for every profession entity (nitwit included). */
@Mod.EventBusSubscriber(modid = Tektopia.MODID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientProfessions {
    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(ModEntities.NITWIT.get(), RenderCs.provider(ProfessionType.NITWIT));
        ModProfessions.TYPES.forEach((pt, ro) -> {
            if (RenderCs.supports(pt)) {
                event.registerEntityRenderer(ro.get(), RenderCs.provider(pt));
            }
        });
    }
}
