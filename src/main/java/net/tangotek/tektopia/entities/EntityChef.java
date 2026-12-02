package net.tangotek.tektopia.entities;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.ai.CraftItemsGoal;
import net.tangotek.tektopia.entities.ai.EatFoodGoal;
import net.tangotek.tektopia.entities.ai.EmptyFurnaceGoal;
import net.tangotek.tektopia.entities.ai.SmeltingGoal;
import net.tangotek.tektopia.entities.crafting.Recipe;
import net.tangotek.tektopia.entities.crafting.Recipe.Need;
import net.tangotek.tektopia.storage.ItemDesire;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Chef: cooks raw meat and potatoes in the kitchen furnaces, makes charcoal, and crafts food at the kitchen's crafting table. */
public class EntityChef extends EntityProfession {
    private static final int WORK_PRIORITY = 50;
    private static final int SKILL_CHANCE_COOK = 3;
    private static final int SKILL_CHANCE_CHARCOAL = 10;

    private static final List<Recipe> CRAFT_SET = buildCraftSet();

    public EntityChef(EntityType<? extends EntityProfession> type, Level level) {
        super(type, level, ProfessionType.CHEF);
        this.getDesireSet().addItemDesire(new ItemDesire("Fuel", SmeltingGoal.getBestFuel(), 1, 6, 10, null));
        this.getDesireSet().addItemDesire(new ItemDesire("Logs", (Predicate<ItemStack>) (p -> p.is(ItemTags.LOGS_THAT_BURN)),
                0, 4, 8, p -> p.isAIFilterEnabled("smelt_charcoal")));
        this.getDesireSet().addItemDesire(new ItemDesire("Cookable", bestCookable(this), 0, this.getSkillLerp(ProfessionType.CHEF, 1, 3) * 8, 0, null));
        CRAFT_SET.forEach(r -> this.getDesireSet().addRecipeDesire(r));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(WORK_PRIORITY, new EmptyFurnaceGoal(this, VillageStructureType.KITCHEN, takeFromFurnace()));
        // Charcoal: only when the chef has no coal of its own.
        this.goalSelector.addGoal(WORK_PRIORITY, new SmeltingGoal(this, VillageStructureType.KITCHEN,
                p -> !hasCoal(p, 1) && p.isAIFilterEnabled("smelt_charcoal"),
                p -> p.is(ItemTags.LOGS_THAT_BURN) ? 1 : 0,
                () -> this.tryAddSkill(ProfessionType.CHEF, SKILL_CHANCE_CHARCOAL)));
        this.goalSelector.addGoal(WORK_PRIORITY, new SmeltingGoal(this, VillageStructureType.KITCHEN, p -> true,
                bestCookable(this), () -> this.tryAddSkill(ProfessionType.CHEF, SKILL_CHANCE_COOK)));
        this.goalSelector.addGoal(WORK_PRIORITY, new CraftItemsGoal(this, CRAFT_SET, "villager_cook", 80,
                VillageStructureType.KITCHEN, Blocks.CRAFTING_TABLE, p -> p.isWorkTime()));
    }

    private static List<Recipe> buildCraftSet() {
        Function<EntityVillagerTek, Integer> fast = v -> v.getSkillLerp(ProfessionType.CHEF, 7, 2);
        return List.of(
                new Recipe(ProfessionType.CHEF, "craft_golden_apple", 2, new ItemStack(Items.GOLDEN_APPLE),
                        List.of(item("gold", Items.GOLD_INGOT, 8), item("apple", Items.APPLE, 1)), 1, 1, fast, 16, null),
                new Recipe(ProfessionType.CHEF, "craft_golden_carrot", 2, new ItemStack(Items.GOLDEN_CARROT),
                        List.of(item("gold", Items.GOLD_INGOT, 1), item("carrot", Items.CARROT, 1)), 3, 3, fast, 16, null),
                new Recipe(ProfessionType.CHEF, "craft_beetroot_soup", 2, new ItemStack(Items.BEETROOT_SOUP),
                        List.of(item("beetroot", Items.BEETROOT, 6), item("bowl", Items.BOWL, 1)), 2, 3, fast, 15, null),
                new Recipe(ProfessionType.CHEF, "craft_cake", 1, new ItemStack(Items.CAKE),
                        List.of(item("milk", Items.MILK_BUCKET, 3), item("sugar", Items.SUGAR, 2),
                                item("egg", Items.EGG, 1), item("wheat", Items.WHEAT, 3)),
                        1, 1, v -> v.getSkillLerp(ProfessionType.CHEF, 10, 5), 1, null) {
                    @Override
                    public ItemStack craft(EntityVillagerTek villager) {
                        List<ItemStack> milks = villager.getInventory().getItems((Predicate<ItemStack>) (p -> p.is(Items.MILK_BUCKET)), 3);
                        int villagerMilks = (int) milks.stream().filter(s -> VillageItemTags.isTaggedItem(s, ItemTagType.VILLAGER)).count();
                        ItemStack result = super.craft(villager);
                        if (result != null) {
                            // The empty buckets go back to the chef, still marked as village goods where the milk was.
                            int plainMilks = 3 - villagerMilks;
                            if (villagerMilks > 0) {
                                villager.getInventory().addItem(VillageItemTags.makeTaggedItem(new ItemStack(Items.BUCKET, villagerMilks), ItemTagType.VILLAGER));
                            }
                            if (plainMilks > 0) {
                                villager.getInventory().addItem(new ItemStack(Items.BUCKET, plainMilks));
                            }
                        }
                        return result;
                    }
                },
                new Recipe(ProfessionType.CHEF, "craft_bread", 6, new ItemStack(Items.BREAD),
                        List.of(item("wheat", Items.WHEAT, 3)), 3, 5, v -> v.getSkillLerp(ProfessionType.CHEF, 5, 2), 32, null),
                new Recipe(ProfessionType.CHEF, "craft_wooden_bowl", 10, new ItemStack(Items.BOWL),
                        List.of(new Need("logs", s -> s.is(ItemTags.LOGS), 1)), 3, 3,
                        v -> v.getSkillLerp(ProfessionType.CHEF, 5, 1), 3, v -> !hasPersonalGoal(v, Items.BOWL, 3)),
                new Recipe(ProfessionType.CHEF, "craft_sugar", 15, new ItemStack(Items.SUGAR),
                        List.of(item("sugar_cane", Items.SUGAR_CANE, 1)), 3, 4,
                        v -> v.getSkillLerp(ProfessionType.CHEF, 3, 1), 32, v -> !hasPersonalGoal(v, Items.SUGAR, 6)),
                new Recipe(ProfessionType.CHEF, "craft_pumpkin_pie", 2, new ItemStack(Items.PUMPKIN_PIE),
                        List.of(item("pumpkin", Items.PUMPKIN, 1), item("sugar", Items.SUGAR, 1), item("egg", Items.EGG, 1)),
                        3, 4, v -> v.getSkillLerp(ProfessionType.CHEF, 9, 4), 1, null),
                new Recipe(ProfessionType.CHEF, "craft_cookie", 4, new ItemStack(Items.COOKIE),
                        List.of(item("wheat", Items.WHEAT, 2), item("cocoa_beans", Items.COCOA_BEANS, 1)),
                        3, 3, v -> v.getSkillLerp(ProfessionType.CHEF, 6, 2), 3, null));
    }

    private static Need item(String name, net.minecraft.world.item.Item item, int count) {
        return new Need(name, s -> s.is(item), count);
    }

    /** True when the villager already carries `count` of the item (so crafting more for storage can wait). */
    private static boolean hasPersonalGoal(EntityVillagerTek villager, net.minecraft.world.item.Item item, int count) {
        return villager.getInventory().getItemCount((Predicate<ItemStack>) (p -> p.is(item))) >= count;
    }

    /** Finished food and spent-fuel byproducts the chef collects from a furnace. */
    private static Predicate<ItemStack> takeFromFurnace() {
        return p -> isCooked(p) || p.is(ItemTags.COALS);
    }

    private static boolean isCooked(ItemStack p) {
        return p.is(Items.COOKED_CHICKEN) || p.is(Items.COOKED_BEEF) || p.is(Items.COOKED_MUTTON)
                || p.is(Items.COOKED_PORKCHOP) || p.is(Items.BAKED_POTATO);
    }

    protected static boolean hasCoal(EntityVillagerTek villager, int required) {
        return villager.getInventory().getItemCount((Predicate<ItemStack>) (p -> p.is(ItemTags.COALS))) >= required;
    }

    /** Raw food the chef will cook (when its toggle is on), scored by the value of the cooked result. */
    private static Function<ItemStack, Integer> bestCookable(EntityVillagerTek villager) {
        return p -> {
            if (p.is(Items.BEEF) && villager.isAIFilterEnabled("cook_beef")) {
                return EatFoodGoal.getFoodScore(Items.COOKED_BEEF, null);
            } else if (p.is(Items.PORKCHOP) && villager.isAIFilterEnabled("cook_pork")) {
                return EatFoodGoal.getFoodScore(Items.COOKED_PORKCHOP, null);
            } else if (p.is(Items.CHICKEN) && villager.isAIFilterEnabled("cook_chicken")) {
                return EatFoodGoal.getFoodScore(Items.COOKED_CHICKEN, null);
            } else if (p.is(Items.MUTTON) && villager.isAIFilterEnabled("cook_mutton")) {
                return EatFoodGoal.getFoodScore(Items.COOKED_MUTTON, null);
            } else if (p.is(Items.POTATO) && villager.isAIFilterEnabled("cook_potato")) {
                return EatFoodGoal.getFoodScore(Items.BAKED_POTATO, null);
            }
            return -1;
        };
    }
}
