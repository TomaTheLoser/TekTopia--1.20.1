package net.tangotek.tektopia.entities.ai;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Walks to a furnace in a structure and takes the finished items out (port of EntityAIEmptyFurnace). */
public class EmptyFurnaceGoal extends VillagerMoveToGoal {
    static final String TAG_SMELT = "villager_smelt";
    static final String TAG_FUEL = "villager_fuel";
    private static final int RESULT_SLOT = 2;
    private static final int FUEL_SLOT = 1;

    private AbstractFurnaceBlockEntity furnace = null;
    private int pickupTime = -1;
    private final VillageStructureType[] structureTypes;
    private final Predicate<ItemStack> itemPred;
    private final Predicate<EntityVillagerTek> shouldPred;

    public EmptyFurnaceGoal(EntityVillagerTek v, VillageStructureType structure, Predicate<ItemStack> itemPred) {
        this(v, new VillageStructureType[]{structure}, itemPred, p -> true);
    }

    public EmptyFurnaceGoal(EntityVillagerTek v, VillageStructureType[] structures, Predicate<ItemStack> itemPred,
                            Predicate<EntityVillagerTek> shouldPred) {
        super(v);
        this.structureTypes = structures;
        this.itemPred = itemPred;
        this.shouldPred = shouldPred;
    }

    @Override
    public boolean canUse() {
        if (this.villager.isAITick() && this.villager.hasVillage() && this.villager.isWorkTime()
                && this.villager.getInventory().hasSlotFree() && this.shouldPred.test(this.villager)) {
            for (VillageStructure struct : this.villager.getVillage().getStructures(this.structureTypes)) {
                for (BlockPos pos : struct.getSpecialBlocks(net.minecraft.world.level.block.Blocks.FURNACE)) {
                    BlockEntity be = this.villager.level().getBlockEntity(pos);
                    if (be instanceof AbstractFurnaceBlockEntity f && this.itemPred.test(f.getItem(RESULT_SLOT))) {
                        this.furnace = f;
                        return super.canUse();
                    }
                }
            }
        }
        return false;
    }

    @Override
    protected BlockPos getDestinationBlock() {
        return this.furnace != null ? this.furnace.getBlockPos() : null;
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    protected boolean isNearWalkPos() {
        return this.destinationPos != null && this.destinationPos.distSqr(this.villager.blockPosition()) < 2.25;
    }

    @Override
    public boolean canContinueToUse() {
        return this.pickupTime > 0 || super.canContinueToUse();
    }

    @Override
    protected void onArrival() {
        this.pickupTime = 40;
        super.onArrival();
    }

    @Override
    public void tick() {
        this.pickupTime--;
        if (this.pickupTime == 30) {
            this.extractItem();
        }
        super.tick();
    }

    @Override
    public void stop() {
        super.stop();
        this.pickupTime = -1;
        this.furnace = null;
    }

    private void extractItem() {
        if (this.furnace == null || this.furnace.isRemoved()) {
            return;
        }
        ItemStack itemStack = this.furnace.removeItemNoUpdate(RESULT_SLOT);
        if (itemStack.isEmpty()) {
            return;
        }
        var data = this.furnace.getPersistentData();
        ItemStack fuelItem = this.furnace.getItem(FUEL_SLOT);
        int villagerSmelt = data.getInt(TAG_SMELT);
        int villagerFuel = data.getInt(TAG_FUEL);
        int fuelRemaining = fuelItem.getCount() + (this.furnace.getBlockState().getValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT) ? 1 : 0);
        villagerSmelt -= itemStack.getCount();
        // Only items the villager supplied (input and fuel) stay tagged as village goods.
        if (villagerSmelt >= 0 && villagerFuel > 0) {
            VillageItemTags.makeTaggedItem(itemStack, ItemTagType.VILLAGER);
        }
        if (fuelRemaining > villagerFuel) {
            fuelRemaining = 0;
        }
        if (villagerSmelt > 0) {
            data.putInt(TAG_SMELT, villagerSmelt);
        } else {
            data.remove(TAG_SMELT);
        }
        if (fuelRemaining > 0) {
            data.putInt(TAG_FUEL, fuelRemaining);
        } else {
            data.remove(TAG_FUEL);
        }
        this.furnace.setChanged();
        this.villager.getInventory().addItem(itemStack);
    }
}
