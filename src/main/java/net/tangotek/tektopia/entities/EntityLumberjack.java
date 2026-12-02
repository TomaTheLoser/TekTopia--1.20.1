package net.tangotek.tektopia.entities;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.ai.ChopTreeGoal;
import net.tangotek.tektopia.entities.ai.CraftItemsGoal;
import net.tangotek.tektopia.entities.ai.PickUpItemGoal;
import net.tangotek.tektopia.entities.crafting.Recipe;
import net.tangotek.tektopia.storage.ItemDesireNoDeliver;
import net.tangotek.tektopia.storage.UpgradeItemDesire;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Lumberjack: fells trees found by the village tree scanner, replants saplings, crafts a wooden axe when it has none. */
public class EntityLumberjack extends EntityProfession {
    private static final int WORK_PRIORITY = 50;
    private static final String[] WOODS = {"oak", "spruce", "birch", "jungle", "acacia", "dark_oak"};

    private static final List<Recipe> CRAFT_SET = List.of(new Recipe(ProfessionType.LUMBERJACK, "craft_wooden_axe", 3,
            new ItemStack(Items.WOODEN_AXE),
            List.of(new Recipe.Need("logs", s -> s.is(ItemTags.LOGS), 1)),
            1, 1, v -> v.getSkillLerp(ProfessionType.LUMBERJACK, 11, 2), 1, v -> !hasAxe(v)) {
        @Override
        public ItemStack craft(EntityVillagerTek villager) {
            ItemStack result = super.craft(villager);
            villager.modifyHappy(-5);
            return result;
        }
    });

    private static boolean hasAxe(EntityVillagerTek v) {
        return !v.getInventory().getItems(getBestAxe(v), 1).isEmpty();
    }

    public EntityLumberjack(EntityType<? extends EntityProfession> type, Level level) {
        super(type, level, ProfessionType.LUMBERJACK);
        this.getDesireSet().addItemDesire(new UpgradeItemDesire("Axe", getBestAxe(this), 1, 1, 1, p -> p.isWorkTime()));
        for (String wood : WOODS) {
            this.getDesireSet().addItemDesire(new ItemDesireNoDeliver("Sapling " + wood, isSapling(wood), 0, 10, 60, null));
        }
        CRAFT_SET.forEach(r -> this.getDesireSet().addRecipeDesire(r));
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(WORK_PRIORITY, new CraftItemsGoal(this, CRAFT_SET, "villager_craft", 80,
                VillageStructureType.STORAGE, Blocks.CRAFTING_TABLE, p -> p.isWorkTime()));
        List<PickUpItemGoal.PickUpData> pickUps = new java.util.ArrayList<>();
        for (String wood : WOODS) {
            pickUps.add(new PickUpItemGoal.PickUpData(isSapling(wood), 60, "pickup_" + wood + "_saplings"));
        }
        pickUps.add(new PickUpItemGoal.PickUpData(p -> p.is(Items.APPLE), 10, "pickup_apples"));
        this.goalSelector.addGoal(WORK_PRIORITY, new PickUpItemGoal(this, pickUps, 1));
        this.goalSelector.addGoal(WORK_PRIORITY, new ChopTreeGoal(this, true));
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide && this.tickCount % 100 == 0) {
            net.tangotek.tektopia.Tektopia.LOGGER.info("[LJ-DEBUG] {} village={} work={} sleeping={} nav.done={} noAi={} trees={} axe={} running={}",
                    this.getId(), this.hasVillage(), this.isWorkTime(), this.isSleeping(), this.getNavigation().isDone(), this.isNoAi(),
                    this.hasVillage() && this.getVillage().hasTrees(), hasAxe(this),
                    this.goalSelector.getRunningGoals().map(w -> w.getGoal().getClass().getSimpleName()).toList());
        }
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        this.getInventory().addItem(new ItemStack(Items.OAK_SAPLING, 16));
        this.getInventory().addItem(VillageItemTags.makeTaggedItem(new ItemStack(Items.WOODEN_AXE), ItemTagType.VILLAGER));
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    /** Axes score higher the fewer swings they need, so the best axe is used first. */
    public static Function<ItemStack, Integer> getBestAxe(EntityVillagerTek villager) {
        return p -> p.getItem() instanceof AxeItem ? 50 - ChopTreeGoal.getChopCount(villager, p) : -1;
    }

    public static Predicate<ItemStack> isSapling(String wood) {
        net.minecraft.world.item.Item sapling = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(
                new net.minecraft.resources.ResourceLocation("minecraft", wood + "_sapling"));
        // Unknown woods (mangrove, ...) resolve to AIR; never let that match an empty stack.
        return p -> sapling != null && sapling != Items.AIR && p.getItem() == sapling;
    }

    public static boolean isSaplingItem(ItemStack p) {
        return p.is(ItemTags.SAPLINGS);
    }

    @Override
    protected boolean canVillagerPickupItem(ItemStack itemIn) {
        return itemIn.is(ItemTags.LOGS) || isSaplingItem(itemIn) || itemIn.is(Items.APPLE) || super.canVillagerPickupItem(itemIn);
    }

    @Override
    protected ItemStack modifyPickUpStack(ItemStack itemStack) {
        if (itemStack.is(Items.APPLE)) {
            VillageItemTags.makeTaggedItem(itemStack, ItemTagType.VILLAGER);
        }
        return itemStack;
    }
}
