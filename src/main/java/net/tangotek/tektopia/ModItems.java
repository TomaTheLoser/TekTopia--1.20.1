package net.tangotek.tektopia;

import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.tangotek.tektopia.items.ItemHeart;
import net.tangotek.tektopia.items.ItemProfessionToken;
import net.tangotek.tektopia.items.ItemStructureToken;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ModItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, Tektopia.MODID);

    public static final RegistryObject<Item> IRON_HAMMER = ITEMS.register("iron_hammer",
            () -> new SwordItem(Tiers.IRON, 3, -2.4F, new Item.Properties()));

    public static final RegistryObject<Item> BEER = ITEMS.register("beer",
            () -> new Item(new Item.Properties().food(new FoodProperties.Builder()
                    .nutrition(1).saturationMod(4.0F)
                    .effect(() -> new MobEffectInstance(MobEffects.CONFUSION, 160, 0), 0.5F)
                    .build())));

    public static final RegistryObject<Item> NITWIT_SPAWN_EGG = ITEMS.register("nitwit_spawn_egg",
            () -> new ForgeSpawnEggItem(ModEntities.NITWIT, 0x8B5A2B, 0x3E7A2B, new Item.Properties()));

    public static final RegistryObject<Item> HEART = ITEMS.register("heart",
            () -> new ItemHeart(new Item.Properties()));

    public static final List<RegistryObject<Item>> STRUCTURE_TOKENS = new ArrayList<>();

    private static RegistryObject<Item> structureToken(String name, int cost) {
        RegistryObject<Item> ro = ITEMS.register("structure_" + name, () -> new ItemStructureToken(new Item.Properties(), cost));
        STRUCTURE_TOKENS.add(ro);
        return ro;
    }

    public static final RegistryObject<Item> STRUCTURE_TAVERN = structureToken("tavern", 45);
    public static final RegistryObject<Item> STRUCTURE_TOWNHALL = structureToken("townhall", 0);
    public static final RegistryObject<Item> STRUCTURE_SCHOOL = structureToken("school", 35);
    public static final RegistryObject<Item> STRUCTURE_STORAGE = structureToken("storage", 0);
    public static final RegistryObject<Item> STRUCTURE_SHEEPPEN = structureToken("sheeppen", 18);
    public static final RegistryObject<Item> STRUCTURE_MINESHAFT = structureToken("mineshaft", 3);
    public static final RegistryObject<Item> STRUCTURE_PIGPEN = structureToken("pigpen", 18);
    public static final RegistryObject<Item> STRUCTURE_HOME2 = structureToken("home2", 6);
    public static final RegistryObject<Item> STRUCTURE_HOME4 = structureToken("home4", 13);
    public static final RegistryObject<Item> STRUCTURE_HOME6 = structureToken("home6", 20);
    public static final RegistryObject<Item> STRUCTURE_COWPEN = structureToken("cowpen", 20);
    public static final RegistryObject<Item> STRUCTURE_LIBRARY = structureToken("library", 30);
    public static final RegistryObject<Item> STRUCTURE_CHICKENCOOP = structureToken("chickencoop", 16);
    public static final RegistryObject<Item> STRUCTURE_BUTCHER = structureToken("butcher", 25);
    public static final RegistryObject<Item> STRUCTURE_BLACKSMITH = structureToken("blacksmith", 30);
    public static final RegistryObject<Item> STRUCTURE_GUARD_POST = structureToken("guard_post", 2);
    public static final RegistryObject<Item> STRUCTURE_MERCHANT_STALL = structureToken("merchant_stall", 20);
    public static final RegistryObject<Item> STRUCTURE_KITCHEN = structureToken("kitchen", 18);
    public static final RegistryObject<Item> STRUCTURE_BARRACKS = structureToken("barracks", 35);

    public static final Map<ProfessionType, RegistryObject<Item>> PROFESSION_TOKENS = new EnumMap<>(ProfessionType.class);

    private static void professionToken(ProfessionType pt, int cost) {
        PROFESSION_TOKENS.put(pt, ITEMS.register("prof_" + pt.name, () -> new ItemProfessionToken(new Item.Properties(), pt, cost)));
    }

    static {
        professionToken(ProfessionType.BARD, 15);
        professionToken(ProfessionType.BLACKSMITH, 5);
        professionToken(ProfessionType.BUTCHER, 4);
        professionToken(ProfessionType.CHEF, 7);
        professionToken(ProfessionType.CLERIC, 12);
        professionToken(ProfessionType.DRUID, 12);
        professionToken(ProfessionType.ENCHANTER, 15);
        professionToken(ProfessionType.FARMER, 3);
        professionToken(ProfessionType.GUARD, 5);
        professionToken(ProfessionType.CAPTAIN, 3);
        professionToken(ProfessionType.LUMBERJACK, 3);
        professionToken(ProfessionType.MINER, 4);
        professionToken(ProfessionType.RANCHER, 4);
        professionToken(ProfessionType.TEACHER, 8);
        professionToken(ProfessionType.CHILD, 0);
        professionToken(ProfessionType.NITWIT, 0);
        professionToken(ProfessionType.NOMAD, 0);
    }

    public static void register(IEventBus bus) {
        ITEMS.register(bus);
        bus.addListener(ModItems::addToCreativeTabs);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.COMBAT) event.accept(IRON_HAMMER);
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) event.accept(BEER);
        if (event.getTabKey() == CreativeModeTabs.SPAWN_EGGS) event.accept(NITWIT_SPAWN_EGG);
        if (event.getTabKey() == CreativeModeTabs.INGREDIENTS) event.accept(HEART);
        if (event.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) {
            STRUCTURE_TOKENS.forEach(t -> event.accept(t));
            PROFESSION_TOKENS.values().forEach(t -> event.accept(t));
        }
    }
}
