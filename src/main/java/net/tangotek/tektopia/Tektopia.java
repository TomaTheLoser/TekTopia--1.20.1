package net.tangotek.tektopia;

import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.slf4j.Logger;

@Mod(Tektopia.MODID)
public class Tektopia {
    public static final String MODID = "tektopia";
    public static final Logger LOGGER = LogUtils.getLogger();

    public Tektopia() {
        LOGGER.info("TekTopia loading");
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModSoundEvents.register(bus);
        ModAttributes.register(bus);
        ModEntities.register(bus);
        ModBlocks.register(bus);
        ModItems.register(bus);
        ModProfessions.register(bus);
        ModEggs.register(bus);
        ModTab.register(bus);
        ModMenus.register(bus);
        ModNetwork.register();
    }
}
