package net.tangotek.tektopia.entities.crafting;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.storage.VillagerInventory;

/** A craftable item: what it needs (item predicate + count), what it makes, and when the villager should make it. */
public class Recipe {
    /** One ingredient: any stack matching `match`, `count` of them. */
    public record Need(String name, Predicate<ItemStack> match, int count) {
    }

    private final ProfessionType profession;
    private final int skillChance;
    private final ItemStack product;
    private final List<Need> needs;
    private final int storageGoal;
    public final int idealCount;
    public final int limitCount;
    public final String aiFilter;
    public final Predicate<EntityVillagerTek> shouldCraft;
    private final Function<EntityVillagerTek, Integer> iterations;

    public Recipe(ProfessionType pt, String aiFilter, int skillChance, ItemStack itemProduct, List<Need> needs, int idealCount,
                  int limitCount, Function<EntityVillagerTek, Integer> animationIterations, int storageGoal,
                  Predicate<EntityVillagerTek> pred) {
        this.profession = pt;
        this.skillChance = skillChance;
        this.aiFilter = aiFilter;
        this.product = itemProduct;
        this.needs = needs;
        this.storageGoal = storageGoal;
        this.shouldCraft = pred;
        this.iterations = animationIterations;
        this.idealCount = idealCount;
        this.limitCount = limitCount;
    }

    public boolean hasItems(EntityVillagerTek villager) {
        for (Need need : this.needs) {
            if (villager.getInventory().getItemCount(need.match()) < need.count()) {
                return false;
            }
        }
        return true;
    }

    public String getAiFilter() {
        return this.aiFilter;
    }

    /** Consumes the ingredients and returns the product, or null when something is missing. */
    public ItemStack craft(EntityVillagerTek villager) {
        boolean nonVillagerItems = false;
        for (Need need : this.needs) {
            List<ItemStack> items = villager.getInventory().removeItems(need.match(), need.count());
            if (VillagerInventory.countItems(items) != need.count()) {
                return null;
            }
            nonVillagerItems |= items.stream().anyMatch(s -> !VillageItemTags.isTaggedItem(s, ItemTagType.VILLAGER));
        }
        villager.tryAddSkill(this.profession, this.skillChance);
        ItemStack result = this.product.copy();
        if (!nonVillagerItems) {
            VillageItemTags.makeTaggedItem(result, ItemTagType.VILLAGER);
        }
        return result;
    }

    public ItemStack getProduct() {
        return this.product;
    }

    public List<Need> getNeeds() {
        return this.needs;
    }

    public boolean shouldCraft(EntityVillagerTek villager) {
        if (villager.hasVillage() && villager.isAIFilterEnabled(this.aiFilter)) {
            int storageCount = villager.getVillage().getStorageCount(p -> p.getItem() == this.product.getItem());
            return storageCount < this.storageGoal && (this.shouldCraft == null || this.shouldCraft.test(villager));
        }
        return false;
    }

    public int getAnimationIterations(EntityVillagerTek v) {
        return this.iterations.apply(v);
    }
}
