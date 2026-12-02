package net.tangotek.tektopia.entities.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.StemGrownBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.tangotek.tektopia.CropHelper;
import net.tangotek.tektopia.ModBlocks;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/**
 * Walks to a fully grown crop (or a melon/pumpkin) and harvests it (port of EntityAIHarvestFarm).
 * Replanting is left to {@link PlantFarmGoal}, like in the original.
 */
public class HarvestFarmGoal extends VillagerMoveToGoal {
    private boolean active = false;
    private int harvestTime = 0;

    public HarvestFarmGoal(EntityVillagerTek villager) {
        super(villager);
    }

    @Override
    protected BlockPos getDestinationBlock() {
        Village village = this.villager.getVillage();
        // Villagers have no storage chest yet, so stop harvesting instead of losing crops when the inventory is full.
        if (village == null || !this.villager.getInventory().hasSlotFree()) {
            return null;
        }
        BlockPos cropPos = village.requestMaxAgeCrop();
        if (cropPos != null) {
            Block block = this.villager.level().getBlockState(cropPos).getBlock();
            if (this.villager.isAIFilterEnabled("harvest_" + CropHelper.filterKey(block))) {
                return cropPos;
            }
        }
        return null;
    }

    @Override
    public boolean canUse() {
        return this.villager.isAITick() && this.villager.hasVillage() && this.villager.isWorkTime() && super.canUse();
    }

    @Override
    protected BlockPos findWalkPos() {
        // Crops are walk-through, so stand on the crop itself; fruit blocks are solid, so stand next to them.
        if (!(this.villager.level().getBlockState(this.destinationPos).getBlock() instanceof StemGrownBlock)
                && this.isWalkable(this.destinationPos)) {
            return this.destinationPos;
        }
        return super.findWalkPos();
    }

    @Override
    public void start() {
        this.active = true;
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        return this.active;
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    public void tick() {
        super.tick();
        if (this.harvestTime > 0) {
            this.villager.getLookControl().setLookAt(this.destinationPos.getX() + 0.5, this.destinationPos.getY() + 0.5, this.destinationPos.getZ() + 0.5);
            this.harvestTime--;
            if (this.harvestTime == 30) {
                this.stopHarvesting();
                this.gatherResources();
            } else if (this.harvestTime == 0) {
                this.villager.pickupItems(4);
                this.active = false;
            }
        }
    }

    @Override
    public boolean isInterruptable() {
        return this.harvestTime > 30 || this.harvestTime <= 0;
    }

    @Override
    protected void onStuck() {
        this.active = false;
        super.onStuck();
    }

    @Override
    protected void onArrival() {
        this.startHarvesting();
        super.onArrival();
    }

    private void startHarvesting() {
        if (CropHelper.isHarvestable(this.villager.level(), this.destinationPos)) {
            int animationCycles = this.villager.getSkillLerp(ProfessionType.FARMER, 7, 2);
            this.harvestTime = (int) (60.0F * (float) animationCycles / 30.0F * 20.0F) + 30;
            this.villager.getNavigation().stop();
            this.villager.playServerAnimation("villager_pickup");
        } else {
            this.active = false;
        }
    }

    private void stopHarvesting() {
        this.villager.stopServerAnimation("villager_pickup");
    }

    private void gatherResources() {
        Level level = this.villager.level();
        Village village = this.villager.getVillage();
        if (!this.isNearDestination(4.0) || !CropHelper.isHarvestable(level, this.destinationPos)) {
            return;
        }
        BlockState state = level.getBlockState(this.destinationPos);
        Block block = state.getBlock();
        boolean fruit = block instanceof StemGrownBlock;
        ModBlocks.villagerDestroyBlock(this.destinationPos, this.villager, true, true);
        if (!fruit) {
            if (village != null) {
                village.rememberCrop(this.destinationPos, block);
            }
            // Unskilled farmers sometimes trample the soil back to dirt; the tilling goal fixes it again.
            int ruinerChance = this.villager.getSkillLerp(ProfessionType.FARMER, 2, 10);
            if (level.random.nextInt(ruinerChance) == 0) {
                // The farmer is standing on this soil; like vanilla's FarmBlock.turnToDirt, lift anything on it out of the new
                // full-height block, or the farmer ends up inside it and sinks out of the world.
                BlockPos soil = this.destinationPos.below();
                level.setBlock(soil, Block.pushEntitiesUp(level.getBlockState(soil), Blocks.DIRT.defaultBlockState(), level, soil), 3);
                if (village != null) {
                    village.forgetCrop(this.destinationPos);
                }
            }
        }
        this.villager.tryAddSkill(ProfessionType.FARMER, 12);
        this.villager.throttledSadness(-2);
        this.villager.modifyHunger(-1);
    }

    @Override
    public void stop() {
        this.active = false;
        this.harvestTime = 0;
        this.stopHarvesting();
        super.stop();
    }
}
