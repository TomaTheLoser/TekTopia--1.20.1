package net.tangotek.tektopia.entities;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.ModProfessions;
import net.tangotek.tektopia.ProfessionType;

/** One class for every profession; the profession is chosen by the registered EntityType. */
public class EntityProfession extends EntityVillagerTek {
    public EntityProfession(EntityType<? extends EntityProfession> type, Level level, ProfessionType profession) {
        super(type, level, profession, ModProfessions.roles(profession));
    }
}
