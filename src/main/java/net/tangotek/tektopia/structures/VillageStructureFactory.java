package net.tangotek.tektopia.structures;

import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.Village;

public class VillageStructureFactory {
    /** Returns null for types not ported yet. */
    public static VillageStructure create(VillageStructureType t, Level w, Village v, ItemFrame i) {
        VillageStructure struct = t.create(w, v, i);
        if (struct != null) {
            struct.setup();
        }
        return struct;
    }

    public static VillageStructureType getByItem(ItemStack i) {
        for (VillageStructureType t : VillageStructureType.values()) {
            if (t.isItemEqual(i)) {
                return t;
            }
        }
        return null;
    }
}
