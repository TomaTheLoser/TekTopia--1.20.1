package net.tangotek.tektopia.entities.ai;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.ForgeHooks;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.storage.VillagerInventory;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Walks to a furnace, fuels it and loads it with something smeltable (port of EntityAISmelting). */
public class SmeltingGoal extends VillagerMoveToGoal {
    private static final int INPUT_SLOT = 0;
    private static final int FUEL_SLOT = 1;
    private static final int DEFAULT_COOK_TIME = 200;

    private AbstractFurnaceBlockEntity furnace = null;
    private int smeltTime = -1;
    private final VillageStructureType[] structureTypes;
    private final Function<ItemStack, Integer> getSmeltable;
    private final Runnable onSmelt;
    private final Predicate<EntityVillagerTek> shouldPred;

    public SmeltingGoal(EntityVillagerTek v, VillageStructureType structure, Predicate<EntityVillagerTek> shouldPred,
                        Function<ItemStack, Integer> getSmeltable, Runnable onSmelt) {
        this(v, new VillageStructureType[]{structure}, shouldPred, getSmeltable, onSmelt);
    }

    public SmeltingGoal(EntityVillagerTek v, VillageStructureType[] structures, Predicate<EntityVillagerTek> shouldPred,
                        Function<ItemStack, Integer> getSmeltable, Runnable onSmelt) {
        super(v);
        this.structureTypes = structures;
        this.getSmeltable = getSmeltable;
        this.onSmelt = onSmelt;
        this.shouldPred = shouldPred;
    }

    private static boolean hasFuel(AbstractFurnaceBlockEntity f) {
        return !f.getItem(FUEL_SLOT).isEmpty();
    }

    private static boolean isLit(AbstractFurnaceBlockEntity f) {
        return f.getBlockState().getValue(AbstractFurnaceBlock.LIT);
    }

    private static boolean canAddFuel(AbstractFurnaceBlockEntity f) {
        return !f.isRemoved() && !hasFuel(f) && !isLit(f);
    }

    private static boolean canAddSmeltable(AbstractFurnaceBlockEntity f) {
        return !f.isRemoved() && f.getItem(INPUT_SLOT).isEmpty() && hasFuel(f);
    }

    @Override
    public boolean canUse() {
        if (this.villager.isAITick() && this.villager.hasVillage() && this.villager.isWorkTime()
                && this.shouldPred.test(this.villager)) {
            for (VillageStructure struct : this.villager.getVillage().getStructures(this.structureTypes)) {
                for (BlockPos pos : struct.getSpecialBlocks(Blocks.FURNACE)) {
                    BlockEntity be = this.villager.level().getBlockEntity(pos);
                    if (!(be instanceof AbstractFurnaceBlockEntity f)) {
                        continue;
                    }
                    if (canAddFuel(f)) {
                        ItemStack fuelItem = getFuel(this.villager);
                        if (!fuelItem.isEmpty()) {
                            this.furnace = f;
                            this.villager.equipActionItem(fuelItem);
                            return super.canUse();
                        }
                    }
                    if (canAddSmeltable(f)) {
                        ItemStack smeltItem = this.villager.getInventory().getItem(this.getSmeltable);
                        if (!smeltItem.isEmpty()) {
                            this.furnace = f;
                            this.villager.equipActionItem(smeltItem);
                            return super.canUse();
                        }
                    }
                }
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        return this.smeltTime > 0 || super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    protected BlockPos getDestinationBlock() {
        return this.furnace != null ? this.furnace.getBlockPos() : null;
    }

    @Override
    public void tick() {
        this.smeltTime--;
        if (this.smeltTime == 5) {
            if (!this.depositFuel()) {
                this.depositSmeltable();
            }
        }
        super.tick();
    }

    @Override
    protected void onArrival() {
        this.smeltTime = 40;
        super.onArrival();
    }

    @Override
    public void stop() {
        super.stop();
        this.villager.unequipActionItem();
        this.smeltTime = -1;
        this.furnace = null;
    }

    private boolean depositFuel() {
        if (this.furnace != null && canAddFuel(this.furnace)) {
            List<ItemStack> fuel = this.villager.getInventory().removeItems(getBestFuel(), 1);
            if (!fuel.isEmpty() && !fuel.get(0).isEmpty()) {
                ItemStack fuelItem = fuel.get(0);
                this.furnace.setItem(FUEL_SLOT, fuelItem);
                if (VillageItemTags.isTaggedItem(fuelItem, ItemTagType.VILLAGER)) {
                    this.furnace.getPersistentData().putInt(EmptyFurnaceGoal.TAG_FUEL, fuelItem.getCount());
                }
                return true;
            }
        }
        return false;
    }

    private boolean depositSmeltable() {
        if (this.furnace != null && canAddSmeltable(this.furnace)) {
            List<ItemStack> bestSmeltList = this.villager.getInventory().removeItems(this.getSmeltable, 1);
            if (!bestSmeltList.isEmpty() && !bestSmeltList.get(0).isEmpty()) {
                ItemStack bestSmelt = bestSmeltList.get(0);
                // Load as many as the fuel in there will burn through.
                int goalCount = this.getBurnTicks(this.furnace) / this.getCookTime(bestSmelt);
                if (goalCount > 1) {
                    bestSmeltList.addAll(this.villager.getInventory().removeItems(
                            (Predicate<ItemStack>) (p -> ItemStack.isSameItemSameTags(p, bestSmelt)), goalCount - 1));
                }
                int itemCount = VillagerInventory.countItems(bestSmeltList);
                bestSmelt.setCount(itemCount);
                if (VillageItemTags.isTaggedItem(bestSmelt, ItemTagType.VILLAGER)) {
                    this.furnace.getPersistentData().putInt(EmptyFurnaceGoal.TAG_SMELT, bestSmelt.getCount());
                }
                this.furnace.setItem(INPUT_SLOT, bestSmelt);
                this.onSmelt.run();
                this.villager.throttledSadness(-2);
                return true;
            }
        }
        return false;
    }

    /** Ticks the furnace will keep burning: the fuel waiting in its slot plus what is left of the current burn. */
    private int getBurnTicks(AbstractFurnaceBlockEntity f) {
        int stored = ForgeHooks.getBurnTime(f.getItem(FUEL_SLOT), RecipeType.SMELTING) * Math.max(f.getItem(FUEL_SLOT).getCount(), 1);
        int remaining = f.saveWithoutMetadata().getShort("BurnTime");
        return stored + Math.max(remaining, 0);
    }

    private int getCookTime(ItemStack stack) {
        return this.villager.level().getRecipeManager()
                .getRecipeFor(RecipeType.SMELTING, new SimpleContainer(stack), this.villager.level())
                .map(r -> Math.max(r.getCookingTime(), 1)).orElse(DEFAULT_COOK_TIME);
    }

    public static boolean hasCoal(EntityVillagerTek villager, int required) {
        return villager.getInventory().getItemCount((Predicate<ItemStack>) (p -> p.is(ItemTags.COALS))) >= required;
    }

    public static ItemStack getFuel(EntityVillagerTek villager) {
        List<ItemStack> fuelItems = villager.getInventory().getItems(getBestFuel(), 1);
        return fuelItems.isEmpty() ? ItemStack.EMPTY : fuelItems.get(0);
    }

    /** Coal, charcoal and burnable logs, scored by how long they burn. */
    public static Function<ItemStack, Integer> getBestFuel() {
        return p -> p.is(ItemTags.COALS) || p.is(ItemTags.LOGS_THAT_BURN)
                ? ForgeHooks.getBurnTime(p, RecipeType.SMELTING)
                : -1;
    }
}
