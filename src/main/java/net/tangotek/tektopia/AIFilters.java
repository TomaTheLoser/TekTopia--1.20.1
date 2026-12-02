package net.tangotek.tektopia;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** Per-profession AI filter names (the toggles shown in the villager AI screen). Mirrors the original registerAIFilter calls. */
public final class AIFilters {
    private static final List<String> BASE = List.of("read_book", "visit_tavern");
    private static final Map<ProfessionType, List<String>> BY_PROFESSION = new EnumMap<>(ProfessionType.class);

    static {
        BY_PROFESSION.put(ProfessionType.BARD, List.of(
            "perform_wander",
            "perform_tavern"));
        BY_PROFESSION.put(ProfessionType.BLACKSMITH, List.of(
            "smelt_iron",
            "smelt_gold",
            "smelt_charcoal",
            "craft_diamond_sword",
            "craft_diamond_boots",
            "craft_diamond_chestplate",
            "craft_diamond_leggings",
            "craft_diamond_helmet",
            "craft_diamond_axe",
            "craft_diamond_pickaxe",
            "craft_iron_axe",
            "craft_iron_pickaxe",
            "craft_iron_sword",
            "craft_iron_hoe",
            "craft_bucket",
            "craft_shears",
            "craft_iron_boots",
            "craft_iron_chestplate",
            "craft_iron_leggings",
            "craft_iron_helmet",
            "craft_torch"));
        BY_PROFESSION.put(ProfessionType.BUTCHER, List.of(
            "retrieve_chickens",
            "retrieve_cows",
            "retrieve_pigs",
            "retrieve_sheep",
            "butcher_animals",
            "craft_wooden_axe",
            "craft_leather_chestplate",
            "craft_leather_leggings",
            "craft_leather_boots",
            "craft_leather_helmet"));
        BY_PROFESSION.put(ProfessionType.CHEF, List.of(
            "cook_beef",
            "cook_pork",
            "cook_mutton",
            "cook_chicken",
            "cook_potato",
            "smelt_charcoal",
            "craft_golden_apple",
            "craft_golden_carrot",
            "craft_beetroot_soup",
            "craft_cake",
            "craft_bread",
            "craft_wooden_bowl",
            "craft_sugar",
            "craft_pumpkin_pie",
            "craft_cookie"));
        BY_PROFESSION.put(ProfessionType.CHILD, List.of(
            "play_tag",
            "attend_school"));
        BY_PROFESSION.put(ProfessionType.CLERIC, List.of(
            "cast_bless",
            "cast_heal"));
        BY_PROFESSION.put(ProfessionType.DRUID, List.of(
            "cast_earth_reform",
            "cast_growth_crops",
            "cast_growth_trees"));
        BY_PROFESSION.put(ProfessionType.ENCHANTER, List.of(
            "enchant_iron_sword",
            "enchant_iron_axe",
            "enchant_iron_pickaxe",
            "enchant_iron_chestplate",
            "enchant_iron_helmet",
            "enchant_iron_boots",
            "enchant_iron_leggings",
            "enchant_leather_chestplate",
            "enchant_leather_helmet",
            "enchant_leather_boots",
            "enchant_leather_leggings",
            "enchant_diamond_sword",
            "enchant_diamond_axe",
            "enchant_diamond_pickaxe",
            "enchant_diamond_chestplate",
            "enchant_diamond_helmet",
            "enchant_diamond_boots",
            "enchant_diamond_leggings",
            "enchant_book",
            "craft_paper",
            "craft_book"));
        BY_PROFESSION.put(ProfessionType.FARMER, List.of(
            "harvest_tile.crops",
            "harvest_tile.carrots",
            "harvest_tile.potatoes",
            "harvest_tile.beetroots",
            "harvest_tile.melons",
            "harvest_tile.pumpkins",
            "harvest_tile.torchflowers",
            "harvest_tile.pitcher_plants",
            "harvest_tile.other_crops",
            "plant_tile.crops",
            "plant_tile.carrots",
            "plant_tile.potatoes",
            "plant_tile.beetroots",
            "plant_tile.torchflowers",
            "plant_tile.pitcher_plants",
            "plant_tile.other_crops",
            "till_dirt",
            "gather_cane",
            "craft_wooden_hoe"));
        BY_PROFESSION.put(ProfessionType.GUARD, List.of(
            "guard_super_attack",
            "salute",
            "eat_golden_apple",
            "pickup_emeralds",
            "patrol_guard_post",
            "practice_melee",
            "equip_leather_armor",
            "equip_iron_armor",
            "equip_diamond_armor",
            "equip_enchanted_armor",
            "equip_iron_sword",
            "equip_diamond_sword",
            "equip_enchanted_sword",
            "craft_wooden_sword"));
        BY_PROFESSION.put(ProfessionType.LUMBERJACK, List.of(
            "chop_tree_oak",
            "chop_tree_birch",
            "chop_tree_jungle",
            "chop_tree_spruce",
            "chop_tree_acacia",
            "chop_tree_dark_oak",
            "pickup_oak_saplings",
            "pickup_spruce_saplings",
            "pickup_birch_saplings",
            "pickup_jungle_saplings",
            "pickup_acacia_saplings",
            "pickup_dark_oak_saplings",
            "pickup_apples",
            "craft_wooden_axe"));
        BY_PROFESSION.put(ProfessionType.MINER, List.of(
            "smelt_charcoal",
            "mining",
            "craft_wooden_pickaxe",
            "craft_charcoal_torch",
            "craft_coal_torch"));
        BY_PROFESSION.put(ProfessionType.RANCHER, List.of(
            "return_lost_animals",
            "feed_cow",
            "feed_sheep",
            "feed_chicken",
            "feed_pig",
            "harvest_cow",
            "harvest_sheep"));
        BY_PROFESSION.put(ProfessionType.TEACHER, List.of(
            "teach_school",
            "craft_name_tag"));
    }

    private AIFilters() {
    }

    /** Base filters followed by the profession's own, in registration order. */
    public static List<String> forProfession(ProfessionType pt) {
        List<String> out = new ArrayList<>(BASE);
        out.addAll(BY_PROFESSION.getOrDefault(pt, List.of()));
        return out;
    }
}
