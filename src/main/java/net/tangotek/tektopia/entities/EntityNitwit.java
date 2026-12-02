package net.tangotek.tektopia.entities;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.VillagerRole;

public class EntityNitwit extends EntityVillagerTek {
    public EntityNitwit(EntityType<? extends EntityNitwit> type, Level level) {
        super(type, level, ProfessionType.NITWIT, VillagerRole.VILLAGER.value);
    }
}
