package net.tangotek.tektopia.entities;

import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraftforge.common.Tags;
import net.tangotek.tektopia.CropHelper;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.ai.HarvestFarmGoal;
import net.tangotek.tektopia.entities.ai.PlantFarmGoal;
import net.tangotek.tektopia.entities.ai.TillDirtGoal;
import net.tangotek.tektopia.entities.ai.CraftItemsGoal;
import net.tangotek.tektopia.entities.crafting.Recipe;
import net.tangotek.tektopia.structures.VillageStructureType;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.block.Blocks;
import java.util.List;
import net.tangotek.tektopia.storage.ItemDesire;
import net.tangotek.tektopia.storage.UpgradeItemDesire;

/**
 * Farmer: harvests every mature crop it finds, replants it, and hoes gaps in the fields.
 * Which blocks count as crops is decided by {@link CropHelper}, not by a fixed list.
 */
public class EntityFarmer extends EntityProfession {
    /** Seeds are only picked up while the farmer holds fewer than this (there is no storage to deliver them to yet). */
    private static final int SEED_CAP = 16;

    /** Work goals sit above the idle check (20) and below the sleep/wander/move goals. */
    private static final int WORK_PRIORITY = 50;

    /** Wooden hoe from any log, made at the storage room's crafting table when the farmer has none. */
    private static final List<Recipe> CRAFT_SET = List.of(new Recipe(ProfessionType.FARMER, "craft_wooden_hoe", 3,
            new ItemStack(Items.WOODEN_HOE),
            List.of(new Recipe.Need("logs", s -> s.is(ItemTags.LOGS), 1)),
            1, 1, v -> v.getSkillLerp(ProfessionType.FARMER, 11, 2), 1, v -> !hasHoe(v)) {
        @Override
        public ItemStack craft(net.tangotek.tektopia.entities.EntityVillagerTek villager) {
            ItemStack result = super.craft(villager);
            villager.modifyHappy(-5);
            return result;
        }
    });

    private static boolean hasHoe(net.tangotek.tektopia.entities.EntityVillagerTek villager) {
        return !villager.getInventory().getItems(getBestHoe(), 1).isEmpty();
    }

    public EntityFarmer(EntityType<? extends EntityProfession> type, Level level) {
        super(type, level, ProfessionType.FARMER);
        // What the farmer carries: seeds/replantables for the fields, the best hoe, and a small stock of produce.
        // Everything else (and any surplus above the limits) is handed in at the storage room.
        this.getDesireSet().addItemDesire(new ItemDesire("Seeds",
                (java.util.function.Predicate<ItemStack>) CropHelper::isSeed, 1, 8, 16, null));
        this.getDesireSet().addItemDesire(new ItemDesire("Produce",
                (java.util.function.Predicate<ItemStack>) (p -> this.isHarvestItem(p) && !CropHelper.isSeed(p)), 0, 0, 12, null));
        CRAFT_SET.forEach(r -> this.getDesireSet().addRecipeDesire(r));
        this.getDesireSet().addItemDesire(new UpgradeItemDesire("Hoe", getBestHoe(), 1, 1, 1, p -> p.isWorkTime()));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(WORK_PRIORITY, new CraftItemsGoal(this, CRAFT_SET, "villager_craft", 80,
                VillageStructureType.STORAGE, Blocks.CRAFTING_TABLE, p -> p.isWorkTime()));
        this.goalSelector.addGoal(WORK_PRIORITY, new PlantFarmGoal(this));
        this.goalSelector.addGoal(WORK_PRIORITY, new TillDirtGoal(this));
        this.goalSelector.addGoal(WORK_PRIORITY, new HarvestFarmGoal(this));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        this.getInventory().addItem(VillageItemTags.makeTaggedItem(new ItemStack(Items.WOODEN_HOE), ItemTagType.VILLAGER));
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    /** Hoes score by durability, so the best one is used first. */
    public static Function<ItemStack, Integer> getBestHoe() {
        return p -> p.getItem() instanceof HoeItem ? p.getMaxDamage() + 1 : -1;
    }

    /** Anything a crop can drop (vanilla and modded crops share the forge:crops tag). */
    public boolean isHarvestItem(ItemStack stack) {
        return stack.is(Tags.Items.CROPS)
                || stack.is(Items.MELON_SLICE) || stack.is(Items.MELON) || stack.is(Items.PUMPKIN)
                || stack.is(Items.TORCHFLOWER) || stack.is(Items.PITCHER_PLANT) || stack.is(Items.SWEET_BERRIES)
                || VillageItemTags.isTaggedItem(stack, ItemTagType.VILLAGER) && stack.getItem().isEdible();
    }

    @Override
    protected boolean canVillagerPickupItem(ItemStack itemIn) {
        return this.isHarvestItem(itemIn) || CropHelper.isSeed(itemIn) || super.canVillagerPickupItem(itemIn);
    }

    @Override
    protected ItemStack modifyPickUpStack(ItemStack itemStack) {
        Item item = itemStack.getItem();
        if (item == Items.CARROT || item == Items.POTATO) {
            int skill = this.getSkill(this.getProfessionType());
            if (itemStack.getCount() >= 2 && this.getRandom().nextInt(100) > skill) {
                itemStack.setCount(itemStack.getCount() - 1);
            }
        } else if (CropHelper.isSeed(itemStack) && !this.isHarvestItem(itemStack)) {
            int have = this.getInventory().getItemCount((Predicate<ItemStack>) i -> i.getItem() == item);
            int room = SEED_CAP - have;
            if (room <= 0) {
                return ItemStack.EMPTY;
            }
            if (itemStack.getCount() > room) {
                itemStack.setCount(room);
            }
        }
        return itemStack;
    }
}
