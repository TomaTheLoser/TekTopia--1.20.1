package net.tangotek.tektopia;

import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.entities.EntityFarmer;
import net.tangotek.tektopia.entities.EntityProfession;
import net.tangotek.tektopia.entities.EntityVendor;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Entity types for all professions except NITWIT (see ModEntities) and CAPTAIN (aura only). */
public class ModProfessions {
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, Tektopia.MODID);
    public static final Map<ProfessionType, RegistryObject<EntityType<EntityProfession>>> TYPES = new EnumMap<>(ProfessionType.class);

    static {
        for (ProfessionType pt : ProfessionType.values()) {
            if (pt == ProfessionType.NITWIT || pt == ProfessionType.CAPTAIN) {
                continue;
            }
            TYPES.put(pt, ENTITIES.register(pt.name, () -> EntityType.Builder.<EntityProfession>of(
                            (type, level) -> create(pt, type, level), MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build(Tektopia.MODID + ":" + pt.name)));
        }
    }

    /** Professions with their own behaviour get their own class; the rest are plain EntityProfession for now. */
    private static EntityProfession create(ProfessionType pt, EntityType<? extends EntityProfession> type, Level level) {
        if (pt == ProfessionType.ARCHITECT || pt == ProfessionType.TRADESMAN) {
            return new EntityVendor(type, level, pt);
        } else if (pt == ProfessionType.FARMER) {
            return new EntityFarmer(type, level);
        } else if (pt == ProfessionType.BLACKSMITH) {
            return new net.tangotek.tektopia.entities.EntityBlacksmith(type, level);
        } else if (pt == ProfessionType.CHEF) {
            return new net.tangotek.tektopia.entities.EntityChef(type, level);
        } else if (pt == ProfessionType.NOMAD) {
            return new net.tangotek.tektopia.entities.EntityNomad(type, level);
        } else if (pt == ProfessionType.GUARD) {
            return new net.tangotek.tektopia.entities.EntityGuard(type, level);
        } else if (pt == ProfessionType.CLERIC) {
            return new net.tangotek.tektopia.entities.EntityCleric(type, level);
        } else if (pt == ProfessionType.BARD) {
            return new net.tangotek.tektopia.entities.EntityBard(type, level);
        } else if (pt == ProfessionType.LUMBERJACK) {
            return new net.tangotek.tektopia.entities.EntityLumberjack(type, level);
        }
        return new EntityProfession(type, level, pt);
    }

    public static int roles(ProfessionType pt) {
        return switch (pt) {
            case GUARD, CLERIC -> VillagerRole.VILLAGER.value | VillagerRole.DEFENDER.value;
            case NOMAD -> VillagerRole.VISITOR.value;
            case ARCHITECT, TRADESMAN -> VillagerRole.VENDOR.value;
            default -> VillagerRole.VILLAGER.value;
        };
    }

    /** Entity type for a profession, or null when it has none. */
    public static EntityType<? extends EntityVillagerTek> typeFor(ProfessionType pt) {
        if (pt == ProfessionType.NITWIT) {
            return ModEntities.NITWIT.get();
        }
        RegistryObject<EntityType<EntityProfession>> ro = TYPES.get(pt);
        return ro == null ? null : ro.get();
    }

    public static void register(IEventBus bus) {
        ENTITIES.register(bus);
        bus.addListener(ModProfessions::onAttributes);
    }

    private static void onAttributes(EntityAttributeCreationEvent event) {
        TYPES.forEach((pt, ro) -> event.put(ro.get(), (pt == ProfessionType.GUARD
                ? net.tangotek.tektopia.entities.EntityGuard.createGuardAttributes()
                : EntityVillagerTek.createAttributes()).build()));
    }
}
