package net.tangotek.tektopia.entities.ai;

import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.tangotek.tektopia.CropHelper;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/**
 * Plants an empty farmland tile with whatever the tiles around it grow, using seeds from the inventory
 * (port of EntityAIPlantFarm, made block-agnostic).
 */
public class PlantFarmGoal extends VillagerMoveToGoal {
    private boolean active = false;
    private int plantTime = 0;
    private BlockState plantState = null;
    private Item seedItem = null;

    public PlantFarmGoal(EntityVillagerTek villager) {
        super(villager);
    }

    private Predicate<BlockPos> isPlantable() {
        return bp -> this.villager.level().getBlockState(bp).is(Blocks.FARMLAND) && this.villager.level().isEmptyBlock(bp.above());
    }

    @Override
    protected BlockPos getDestinationBlock() {
        Village village = this.villager.getVillage();
        if (village == null) {
            return null;
        }
        BlockPos farmPos = village.requestFarmland(this.isPlantable());
        if (farmPos == null) {
            return null;
        }
        BlockPos cropPos = farmPos.above();
        CropHelper.PlantChoice choice = CropHelper.choosePlant(this.villager.level(), cropPos, village.getRememberedCrop(cropPos));
        if (choice == null) {
            return null;
        }
        if (!this.villager.isAIFilterEnabled("plant_" + CropHelper.filterKey(choice.state().getBlock()))) {
            return null;
        }
        Item seed = choice.seed();
        if (this.villager.getInventory().getItemCount((Predicate<ItemStack>) i -> i.getItem() == seed) >= 1
                && choice.state().canSurvive(this.villager.level(), cropPos)) {
            this.plantState = choice.state();
            this.seedItem = seed;
            return cropPos;
        }
        return null;
    }

    @Override
    public boolean canUse() {
        return this.villager.isAITick() && this.villager.hasVillage() && this.villager.isWorkTime() && super.canUse();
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
        if (this.plantTime > 0) {
            this.villager.getLookControl().setLookAt(this.destinationPos.getX() + 0.5, this.destinationPos.getY(), this.destinationPos.getZ() + 0.5);
            this.plantTime--;
            if (this.plantTime == 10) {
                this.stopPlanting();
                this.plantCrop();
            } else if (this.plantTime <= 0) {
                this.active = false;
            }
        }
    }

    @Override
    protected void onStuck() {
        this.active = false;
        super.onStuck();
    }

    @Override
    protected void onArrival() {
        this.startPlanting();
        super.onArrival();
    }

    private void startPlanting() {
        if (this.isPlantable().test(this.destinationPos.below())) {
            int animationCycles = this.villager.getSkillLerp(ProfessionType.FARMER, 6, 1);
            this.plantTime = (int) (50.0F * (float) animationCycles / 30.0F * 20.0F) + 10;
            this.villager.getNavigation().stop();
            this.villager.playServerAnimation("villager_take");
        } else {
            this.active = false;
        }
    }

    private void stopPlanting() {
        this.villager.stopServerAnimation("villager_take");
    }

    private void plantCrop() {
        Level level = this.villager.level();
        if (this.isNearDestination(4.0) && this.isPlantable().test(this.destinationPos.below())
                && this.plantState.canSurvive(level, this.destinationPos)) {
            level.setBlock(this.destinationPos, this.plantState, 3);
            level.playSound(null, this.destinationPos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.villager.modifyHunger(-1);
            Item seed = this.seedItem;
            this.villager.getInventory().removeItems((Predicate<ItemStack>) is -> is.getItem() == seed, 1);
            this.villager.tryAddSkill(ProfessionType.FARMER, 16);
        }
    }

    @Override
    public void stop() {
        this.active = false;
        this.plantTime = 0;
        this.stopPlanting();
        super.stop();
    }
}
