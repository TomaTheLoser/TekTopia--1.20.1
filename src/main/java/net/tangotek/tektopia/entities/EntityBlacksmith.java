package net.tangotek.tektopia.entities;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.Tags;
import net.tangotek.tektopia.ModItems;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.entities.ai.CraftItemsGoal;
import net.tangotek.tektopia.entities.ai.EmptyFurnaceGoal;
import net.tangotek.tektopia.entities.ai.SmeltingGoal;
import net.tangotek.tektopia.entities.crafting.Recipe;
import net.tangotek.tektopia.entities.crafting.Recipe.Need;
import net.tangotek.tektopia.storage.ItemDesire;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Blacksmith: smelts ore and charcoal, hammers iron/diamond tools and armor at the anvil, and crafts torches. */
public class EntityBlacksmith extends EntityProfession {
    private static final int WORK_PRIORITY = 50;
    private static final int SKILL_CHANCE_ORE = 4;
    private static final int SKILL_CHANCE_CHARCOAL = 10;

    private static final List<Recipe> ANVIL_SET = buildAnvilSet();
    private static final List<Recipe> BENCH_SET = List.of(recipe("craft_torch", 9, new ItemStack(Items.TORCH, 32),
            List.of(logs(), new Need("coal", s -> s.is(ItemTags.COALS), 8)), 1, 8, 5, 2, 64));

    public EntityBlacksmith(EntityType<? extends EntityProfession> type, Level level) {
        super(type, level, ProfessionType.BLACKSMITH);
        this.getDesireSet().addItemDesire(new ItemDesire("Fuel", SmeltingGoal.getBestFuel(), 1, 6, 10, null));
        this.getDesireSet().addItemDesire(new ItemDesire("IronOre", (Predicate<ItemStack>) (p -> isIronOre(p)),
                0, 8, 16, p -> p.isAIFilterEnabled("smelt_iron")));
        this.getDesireSet().addItemDesire(new ItemDesire("GoldOre", (Predicate<ItemStack>) (p -> isGoldOre(p)),
                0, 8, 16, p -> p.isAIFilterEnabled("smelt_gold")));
        this.getDesireSet().addItemDesire(new ItemDesire("Logs", (Predicate<ItemStack>) (p -> p.is(ItemTags.LOGS_THAT_BURN)),
                0, 4, 8, p -> p.isAIFilterEnabled("smelt_charcoal")));
        ANVIL_SET.forEach(r -> this.getDesireSet().addRecipeDesire(r));
        BENCH_SET.forEach(r -> this.getDesireSet().addRecipeDesire(r));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(WORK_PRIORITY, new EmptyFurnaceGoal(this, VillageStructureType.BLACKSMITH, isSmelted()));
        this.goalSelector.addGoal(WORK_PRIORITY, new CraftItemsGoal(this, ANVIL_SET, "villager_hammer",
                new ItemStack(ModItems.IRON_HAMMER.get()), SoundEvents.ANVIL_PLACE, 60, VillageStructureType.BLACKSMITH,
                Blocks.ANVIL, p -> p.isWorkTime()));
        this.goalSelector.addGoal(WORK_PRIORITY, new CraftItemsGoal(this, BENCH_SET, "villager_craft", 80,
                VillageStructureType.BLACKSMITH, Blocks.CRAFTING_TABLE, p -> p.isWorkTime()));
        this.goalSelector.addGoal(WORK_PRIORITY, new SmeltingGoal(this, VillageStructureType.BLACKSMITH, p -> true,
                bestSmeltable(this), () -> this.tryAddSkill(ProfessionType.BLACKSMITH, SKILL_CHANCE_ORE)));
        // Charcoal: only when the smith has no coal of its own.
        this.goalSelector.addGoal(WORK_PRIORITY, new SmeltingGoal(this, VillageStructureType.BLACKSMITH,
                p -> !SmeltingGoal.hasCoal(p, 1) && p.isAIFilterEnabled("smelt_charcoal"),
                p -> p.is(ItemTags.LOGS_THAT_BURN) ? 1 : -1,
                () -> this.tryAddSkill(ProfessionType.BLACKSMITH, SKILL_CHANCE_CHARCOAL)));
    }

    // ---- recipes ----

    private static Need logs() {
        return new Need("logs", s -> s.is(ItemTags.LOGS), 1);
    }

    private static Need material(Item item, int count) {
        return new Need(item.getDescriptionId(), s -> s.is(item), count);
    }

    private static Recipe recipe(String filter, int chance, ItemStack product, List<Need> needs, int ideal, int limit,
                                 int skillStart, int skillEnd, int storageGoal) {
        return new Recipe(ProfessionType.BLACKSMITH, filter, chance, product, needs, ideal, limit,
                v -> v.getSkillLerp(ProfessionType.BLACKSMITH, skillStart, skillEnd), storageGoal, null);
    }

    /** One tool/armor recipe: `count` of the material, plus a log for tools with a handle. */
    private static void gear(List<Recipe> out, String filter, int chance, Item product, Item material, int count,
                             boolean handle, int ideal, int limit, int skillStart, int skillEnd, int storageGoal) {
        List<Need> needs = new ArrayList<>();
        needs.add(material(material, count));
        if (handle) {
            needs.add(logs());
        }
        out.add(recipe(filter, chance, new ItemStack(product), needs, ideal, limit, skillStart, skillEnd, storageGoal));
    }

    private static List<Recipe> buildAnvilSet() {
        List<Recipe> r = new ArrayList<>();
        Item dia = Items.DIAMOND;
        Item iron = Items.IRON_INGOT;
        //   out, filter, chance, product, material, count, handle, ideal, limit, skill start/end, storage goal
        gear(r, "craft_diamond_sword", 1, Items.DIAMOND_SWORD, dia, 2, true, 2, 1, 9, 3, 1);
        gear(r, "craft_diamond_boots", 1, Items.DIAMOND_BOOTS, dia, 4, false, 2, 1, 9, 3, 1);
        gear(r, "craft_diamond_chestplate", 1, Items.DIAMOND_CHESTPLATE, dia, 8, false, 1, 1, 12, 5, 1);
        gear(r, "craft_diamond_leggings", 1, Items.DIAMOND_LEGGINGS, dia, 7, false, 1, 1, 10, 4, 1);
        gear(r, "craft_diamond_helmet", 1, Items.DIAMOND_HELMET, dia, 5, false, 1, 1, 8, 3, 1);
        gear(r, "craft_diamond_axe", 1, Items.DIAMOND_AXE, dia, 3, true, 1, 1, 9, 3, 1);
        gear(r, "craft_diamond_pickaxe", 1, Items.DIAMOND_PICKAXE, dia, 3, true, 1, 1, 9, 3, 1);
        gear(r, "craft_iron_axe", 2, Items.IRON_AXE, iron, 3, true, 1, 1, 9, 3, 1);
        gear(r, "craft_iron_pickaxe", 2, Items.IRON_PICKAXE, iron, 3, true, 1, 1, 9, 3, 1);
        gear(r, "craft_iron_sword", 2, Items.IRON_SWORD, iron, 2, true, 1, 1, 9, 3, 1);
        gear(r, "craft_iron_hoe", 2, Items.IRON_HOE, iron, 2, true, 2, 3, 9, 3, 1);
        gear(r, "craft_bucket", 3, Items.BUCKET, iron, 3, false, 1, 1, 6, 2, 1);
        gear(r, "craft_shears", 3, Items.SHEARS, iron, 2, false, 1, 1, 6, 2, 2);
        gear(r, "craft_iron_boots", 2, Items.IRON_BOOTS, iron, 4, false, 1, 1, 6, 2, 1);
        gear(r, "craft_iron_chestplate", 1, Items.IRON_CHESTPLATE, iron, 8, false, 1, 1, 12, 5, 1);
        gear(r, "craft_iron_leggings", 1, Items.IRON_LEGGINGS, iron, 7, false, 1, 1, 10, 4, 1);
        gear(r, "craft_iron_helmet", 2, Items.IRON_HELMET, iron, 5, false, 1, 1, 8, 3, 1);
        return r;
    }

    // ---- items ----

    private static boolean isIronOre(ItemStack p) {
        return p.is(Tags.Items.ORES_IRON) || p.is(Tags.Items.RAW_MATERIALS_IRON);
    }

    private static boolean isGoldOre(ItemStack p) {
        return p.is(Tags.Items.ORES_GOLD) || p.is(Tags.Items.RAW_MATERIALS_GOLD);
    }

    /** What the smith takes out of a furnace. */
    private static Predicate<ItemStack> isSmelted() {
        return p -> p.is(Items.IRON_INGOT) || p.is(Items.GOLD_INGOT) || p.is(ItemTags.COALS);
    }

    /** Ore the smith will smelt (when its toggle is on); iron is preferred over gold. */
    private static Function<ItemStack, Integer> bestSmeltable(EntityVillagerTek villager) {
        return p -> {
            if (isIronOre(p) && villager.isAIFilterEnabled("smelt_iron")) {
                return 3;
            }
            return isGoldOre(p) && villager.isAIFilterEnabled("smelt_gold") ? 2 : -1;
        };
    }

    @Override
    protected boolean canVillagerPickupItem(ItemStack itemIn) {
        return ANVIL_SET.stream().anyMatch(r -> r.getProduct().is(itemIn.getItem()))
                || itemIn.is(Items.GOLD_INGOT) || itemIn.is(Items.IRON_INGOT) || itemIn.is(ItemTags.COALS)
                || isIronOre(itemIn)
                || super.canVillagerPickupItem(itemIn);
    }
}
