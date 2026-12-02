package net.tangotek.tektopia;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Tells villages when blocks change so their pathing graph can update. */
@Mod.EventBusSubscriber(modid = Tektopia.MODID)
public class PathingEvents {
    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof ServerLevel level) {
            VillageManager.get(level).onBlockUpdate(event.getPos());
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && !(event.getPlacedBlock().getBlock() instanceof DoorBlock)) {
            VillageManager.get(level).onBlockUpdate(event.getPos());
        }
    }
}
