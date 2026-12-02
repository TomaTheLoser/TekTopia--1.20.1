package net.tangotek.tektopia.entities.ai;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.EntityFarmer;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Hoes dirt or grass that is a gap inside a farm back into farmland (port of EntityAITillDirt). */
public class TillDirtGoal extends VillagerMoveToGoal {
    private boolean active = false;
    private int hoeTime = 0;
    private ItemStack bestTool = ItemStack.EMPTY;

    public TillDirtGoal(EntityVillagerTek villager) {
        super(villager);
    }

    @Override
    protected BlockPos getDestinationBlock() {
        Village village = this.villager.getVillage();
        if (village != null) {
            BlockPos tilePos = village.requestFarmland(this::canTill);
            if (tilePos != null) {
                return tilePos.above();
            }
        }
        return null;
    }

    @Override
    public boolean canUse() {
        if (this.villager.isAITick() && this.villager.hasVillage() && this.villager.isWorkTime() && this.villager.isAIFilterEnabled("till_dirt")) {
            List<ItemStack> toolList = this.villager.getInventory().getItems(EntityFarmer.getBestHoe(), 1);
            if (!toolList.isEmpty()) {
                this.bestTool = toolList.get(0);
                return super.canUse();
            }
            this.bestTool = ItemStack.EMPTY;
        }
        return false;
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
        if (this.hoeTime > 0) {
            this.villager.getLookControl().setLookAt(this.destinationPos.getX() + 0.5, this.destinationPos.getY() - 0.5, this.destinationPos.getZ() + 0.5);
            this.hoeTime--;
            if (this.hoeTime == 10) {
                this.stopHoeing();
                BlockPos soil = this.destinationPos.below();
                if (this.canTill(soil)) {
                    this.villager.level().setBlock(soil, Blocks.FARMLAND.defaultBlockState(), 3);
                    this.villager.level().playSound(null, soil, SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0F, 1.0F);
                }
                this.villager.tryAddSkill(ProfessionType.FARMER, 14);
                if (!this.bestTool.isEmpty()) {
                    this.villager.damageItem(this.bestTool, 3);
                }
                this.villager.modifyHunger(-2);
            } else if (this.hoeTime <= 0) {
                this.active = false;
                this.villager.throttledSadness(-3);
            }
        }
    }

    @Override
    protected BlockPos findWalkPos() {
        return this.destinationPos;
    }

    @Override
    protected void onStuck() {
        this.active = false;
        super.onStuck();
    }

    @Override
    protected void onArrival() {
        this.startHoeing();
        super.onArrival();
    }

    private boolean canTill(BlockPos pos) {
        if (!this.villager.level().hasChunkAt(pos)) {
            return false;
        }
        Block block = this.villager.level().getBlockState(pos).getBlock();
        return (block == Blocks.DIRT || block == Blocks.GRASS_BLOCK) && this.villager.level().isEmptyBlock(pos.above());
    }

    private void startHoeing() {
        if (this.canTill(this.destinationPos.below())) {
            int reductionTime = 40 * this.villager.getSkillLerp(ProfessionType.FARMER, 0, 3);
            this.hoeTime = 250 - reductionTime;
            if (this.bestTool.getItem() == Items.WOODEN_HOE) {
                this.hoeTime += 80;
            }
            this.villager.getNavigation().stop();
            this.villager.playServerAnimation("villager_hoe");
            this.villager.equipActionItem(this.bestTool);
        } else {
            this.active = false;
        }
    }

    private void stopHoeing() {
        this.villager.stopServerAnimation("villager_hoe");
        this.villager.unequipActionItem();
    }

    @Override
    public void stop() {
        this.active = false;
        this.hoeTime = 0;
        this.stopHoeing();
        super.stop();
    }
}
