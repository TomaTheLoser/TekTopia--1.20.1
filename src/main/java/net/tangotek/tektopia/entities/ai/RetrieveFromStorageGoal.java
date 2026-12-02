package net.tangotek.tektopia.entities.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.storage.ItemDesire;

/** Walks to a storage chest and takes what the villager needs (port of EntityAIRetrieveFromStorage2). */
public class RetrieveFromStorageGoal extends VillagerMoveToGoal {
    private ChestBlockEntity chest;
    private ItemDesire retrieveDesire;
    private int pickUpTick = -1;
    private ItemStack itemTaken = ItemStack.EMPTY;
    private Boolean chestViewer;

    public RetrieveFromStorageGoal(EntityVillagerTek v) {
        super(v);
    }

    @Override
    protected BlockPos getDestinationBlock() {
        return this.chest != null ? this.chest.getBlockPos() : null;
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    public boolean canUse() {
        if ((this.villager.isAITick() || this.villager.isStoragePriority()) && this.villager.hasVillage()) {
            this.retrieveDesire = this.villager.getDesireSet().getNeededDesire(this.villager);
            if (this.retrieveDesire != null && this.villager.getInventory().hasSlotFree()) {
                this.chest = this.retrieveDesire.getPickUpChest(this.villager);
                if (this.chest != null) {
                    return super.canUse();
                }
            }
        }
        return false;
    }

    @Override
    public boolean isInterruptable() {
        return this.pickUpTick <= 0;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.pickUpTick > 0) {
            return true;
        }
        return this.retrieveDesire != null && this.chest == this.retrieveDesire.getPickUpChest(this.villager) && super.canContinueToUse();
    }

    @Override
    protected BlockPos findWalkPos() {
        BlockPos result = super.findWalkPos();
        if (result == null) {
            BlockPos pos = this.destinationPos;
            for (BlockPos test : new BlockPos[]{pos.west(2), pos.east(2), pos.north(2), pos.south(2)}) {
                if (this.isWalkable(test)) {
                    return test;
                }
            }
        }
        return result;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.pickUpTick > 0) {
            this.pickUpTick--;
            if (this.pickUpTick == 30) {
                this.pickUpItems();
            } else if (this.pickUpTick == 10) {
                this.closeChest();
            }
        }
    }

    @Override
    public void stop() {
        this.closeChest();
        this.pickUpTick = -1;
        if (!this.itemTaken.isEmpty()) {
            this.villager.unequipActionItem(this.itemTaken);
            this.itemTaken = ItemStack.EMPTY;
            this.villager.setStoragePriority();
        }
        super.stop();
    }

    @Override
    protected void onArrival() {
        super.onArrival();
        this.pickUpTick = 50;
        this.openChest();
    }

    protected void pickUpItems() {
        if (this.chest != null && this.isNearDestination(5.0) && !this.chest.isRemoved()) {
            this.itemTaken = this.retrieveDesire.pickUpItems(this.villager);
            if (!this.itemTaken.isEmpty()) {
                this.villager.setStoragePriority();
                ItemStack leftOver = this.villager.getInventory().addItem(this.itemTaken.copy());
                if (!leftOver.isEmpty()) {
                    this.villager.getDesireSet().forceUpdate();
                }
            } else {
                this.villager.getDesireSet().forceUpdate();
            }
        }
    }

    private void openChest() {
        BlockEntity te = this.villager.level().getBlockEntity(this.destinationPos);
        if (te instanceof ChestBlockEntity c) {
            this.chestViewer = Boolean.TRUE;
            this.setChest(c, true);
        }
    }

    private void closeChest() {
        if (this.chestViewer != null && this.destinationPos != null) {
            BlockEntity te = this.villager.level().getBlockEntity(this.destinationPos);
            if (te instanceof ChestBlockEntity c) {
                this.setChest(c, false);
            }
        }
        this.chestViewer = null;
    }

    /** Plays the real chest lid animation + sound; startOpen(player) gets undone by the chest's own recheck. */
    private void setChest(net.minecraft.world.level.block.entity.ChestBlockEntity c, boolean open) {
        net.minecraft.world.level.Level l = this.villager.level();
        net.minecraft.core.BlockPos p = c.getBlockPos();
        l.blockEvent(p, c.getBlockState().getBlock(), 1, open ? 1 : 0);
        l.playSound(null, p, open ? net.minecraft.sounds.SoundEvents.CHEST_OPEN : net.minecraft.sounds.SoundEvents.CHEST_CLOSE,
                net.minecraft.sounds.SoundSource.BLOCKS, 0.5F, l.random.nextFloat() * 0.1F + 0.9F);
    }
}
