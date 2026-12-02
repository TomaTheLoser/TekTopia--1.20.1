package net.tangotek.tektopia.structures;

import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.EntityGuard;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** A home with 10 beds that only guards sleep in (port of VillageStructureBarracks). */
public class VillageStructureBarracks extends VillageStructureHome {
    protected VillageStructureBarracks(Level world, Village v, ItemFrame itemFrame) {
        super(world, v, itemFrame, VillageStructureType.BARRACKS, "Barracks", 10);
    }

    @Override
    public boolean canVillagerSleep(EntityVillagerTek villager) {
        return villager instanceof EntityGuard;
    }
}
