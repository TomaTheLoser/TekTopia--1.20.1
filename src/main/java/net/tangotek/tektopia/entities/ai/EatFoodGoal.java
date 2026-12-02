package net.tangotek.tektopia.entities.ai;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Eats the best food in the inventory when hungry (port of EntityAIEatFood). */
public class EatFoodGoal extends Goal {
    private static final int EAT_TICKS = 80;
    private static final int CHECK_INTERVAL = 10;
    private final EntityVillagerTek villager;
    private ItemStack foodItem = ItemStack.EMPTY;
    private int eatTime = -1;
    private int checkDelay = 0;
    public static final Map<Item, VillagerFood> VILLAGER_FOOD = new HashMap<>();

    private static void registerFood(Item item, int hunger, int happy) {
        registerFood(item, hunger, happy, null);
    }

    private static void registerFood(Item item, int hunger, int happy, BiConsumer<EntityVillagerTek, ItemStack> postEat) {
        VILLAGER_FOOD.put(item, new VillagerFood(item, hunger, happy, postEat));
    }

    public EatFoodGoal(EntityVillagerTek v) {
        this.villager = v;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public boolean canUse() {
        // Own throttle instead of the shared isAITick() window, which other goals consume first.
        if (!this.villager.wantsToEat() || this.villager.isSleeping()) {
            return false;
        }
        // The original eat goal shared priority 50 with sitting, so it never pulled a villager out of a chair.
        if (this.villager.isSitting() && !this.villager.isStarving()) {
            return false;
        }
        if (--this.checkDelay > 0) {
            return false;
        }
        this.checkDelay = CHECK_INTERVAL;
        this.foodItem = this.villager.getInventory().getItem(p -> getFoodScore(p.getItem(), this.villager));
        return !this.foodItem.isEmpty();
    }

    public static int getFoodScore(Item item, EntityVillagerTek v) {
        VillagerFood food = VILLAGER_FOOD.get(item);
        return food != null ? getFoodScore(food, v) : -1;
    }

    public static int getFoodScore(VillagerFood food, EntityVillagerTek v) {
        if (v == null) {
            return food.happy + food.hunger;
        }
        int happy = food.getHappy(v);
        int hunger = food.hunger;
        if (v.getHunger() + hunger > v.getMaxHunger()) {
            hunger = 1;
        }
        if (v.getHappy() + happy > v.getMaxHappy()) {
            happy = 0;
        }
        int happyPotential = happy * 5;
        float happyFactor = 1.0F;
        if (happyPotential > 0) {
            happyFactor = (float) (v.getMaxHappy() - v.getHappy()) / (float) v.getMaxHappy();
        }
        int score = hunger + (int) ((float) happyPotential * happyFactor);
        return Math.max(score, 1);
    }

    @Override
    public void start() {
        this.eatTime = EAT_TICKS;
        this.villager.getNavigation().stop();
        this.villager.equipActionItem(this.foodItem);
        this.villager.playServerAnimation("villager_eat");
    }

    @Override
    public boolean canContinueToUse() {
        return this.eatTime >= 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    private void chomp() {
        this.villager.playSound(SoundEvents.GENERIC_EAT, 1.0F, this.villager.getRandom().nextFloat() * 0.2F + 0.9F);
    }

    @Override
    public void tick() {
        this.eatTime--;
        if (this.eatTime == 60 || this.eatTime == 40 || this.eatTime == 20) {
            this.chomp();
        }
        if (this.eatTime == 0) {
            ItemStack eaten = this.foodItem;
            if (!this.villager.getInventory().removeItems((java.util.function.Predicate<ItemStack>) (p -> ItemStack.isSameItemSameTags(p, eaten)), 1).isEmpty()) {
                VillagerFood food = VILLAGER_FOOD.get(eaten.getItem());
                if (food != null) {
                    food.eat(this.villager, eaten);
                }
                this.chomp();
                if (this.villager.getRandom().nextInt(12) == 0) {
                    this.villager.playSound(SoundEvents.PLAYER_BURP, 1.0F, this.villager.getRandom().nextFloat() * 0.2F + 0.9F);
                }
            }
        }
    }

    @Override
    public void stop() {
        this.villager.unequipActionItem(this.foodItem);
        this.villager.stopServerAnimation("villager_eat");
        this.foodItem = ItemStack.EMPTY;
        this.eatTime = -1;
        this.checkDelay = 0;
    }

    static {
        BiConsumer<EntityVillagerTek, ItemStack> returnBowl = (v, i) -> {
            ItemStack bowl = new ItemStack(Items.BOWL);
            if (VillageItemTags.isTaggedItem(i, ItemTagType.VILLAGER)) {
                VillageItemTags.makeTaggedItem(bowl, ItemTagType.VILLAGER);
            }
            v.getInventory().addItem(bowl);
        };
        registerFood(Items.APPLE, 12, -1);
        registerFood(Items.BAKED_POTATO, 35, 1);
        registerFood(Items.BEETROOT, 7, -1);
        registerFood(Items.BEETROOT_SOUP, 50, 6, returnBowl);
        registerFood(Items.BREAD, 55, 4);
        registerFood(Items.CAKE, 7, 25);
        registerFood(Items.CARROT, 12, -1);
        registerFood(Items.COOKED_BEEF, 70, 14);
        registerFood(Items.COOKED_CHICKEN, 60, 6);
        registerFood(Items.COOKED_MUTTON, 66, 4);
        registerFood(Items.COOKED_PORKCHOP, 70, 14);
        registerFood(Items.COOKIE, 5, 16);
        registerFood(Items.GOLDEN_CARROT, 70, 20);
        registerFood(Items.MELON_SLICE, 6, 3);
        registerFood(Items.MUSHROOM_STEW, 50, 4, returnBowl);
        registerFood(Items.POTATO, 7, -1);
        registerFood(Items.PUMPKIN_PIE, 35, 18);
    }

    public static class VillagerFood {
        private final int happy;
        private final int hunger;
        private final Item item;
        private final BiConsumer<EntityVillagerTek, ItemStack> postEat;

        public VillagerFood(Item item, int hunger, int happy, BiConsumer<EntityVillagerTek, ItemStack> post) {
            this.item = item;
            this.hunger = hunger;
            this.happy = happy;
            this.postEat = post;
        }

        public void eat(EntityVillagerTek v, ItemStack foodItem) {
            boolean isVFood = VillageItemTags.isTaggedItem(foodItem, ItemTagType.VILLAGER);
            int h = this.hunger;
            if (!isVFood) {
                h /= 2;
            }
            v.modifyHunger(h);
            if (isVFood) {
                v.modifyHappy(this.getHappy(v));
            }
            if (this.postEat != null) {
                this.postEat.accept(v, foodItem);
            }
            v.addRecentEat(this.item);
        }

        public int getHappy(EntityVillagerTek villager) {
            return Math.max(this.happy + villager.getRecentEatModifier(this.item), -3);
        }
    }
}
