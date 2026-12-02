package net.tangotek.tektopia;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.player.PlayerSleepInBedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureHome;

/** Port of TekVillager.onPlayerSleepEvent: a player cannot use a bed a villager is sleeping in. */
@Mod.EventBusSubscriber(modid = Tektopia.MODID)
public class SleepEvents {
    @SubscribeEvent
    public static void onPlayerSleep(PlayerSleepInBedEvent event) {
        BlockPos pos = event.getPos();
        if (pos == null || !(event.getEntity().level() instanceof ServerLevel level)) {
            return;
        }
        if (!VillageStructureHome.isBed(level, pos)) {
            return;
        }
        for (Village v : VillageManager.get(level).villages) {
            for (VillageStructure s : v.getHomes()) {
                if (s instanceof VillageStructureHome home && !home.canSleepAt(pos)) {
                    event.setResult(Player.BedSleepingProblem.NOT_POSSIBLE_HERE);
                    return;
                }
            }
        }
    }
}
