package net.tangotek.tektopia.entities.ai;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Walks to a storage chest and hands in surplus items (port of EntityAIDeliverToStorage2). */
public class DeliverToStorageGoal extends VillagerMoveToGoal {
    private ChestBlockEntity chest;
    private int dropOffTick = -1;
    private ItemStack itemCarryingCopy = ItemStack.EMPTY;
    private int deliveryId = 0;
    private Boolean chestViewer;

    public DeliverToStorageGoal(EntityVillagerTek v) {
        super(v);
    }

    @Override
    protected BlockPos getDestinationBlock() {
        if (this.villager.hasVillage() && !this.itemCarryingCopy.isEmpty()) {
            this.chest = this.villager.getVillage().getAvailableStorageChest(this.itemCarryingCopy, this.villager.blockPosition());
            if (this.chest != null) {
                return this.chest.getBlockPos();
            }
        }
        return null;
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    public boolean canUse() {
        if ((this.villager.isAITick() || this.villager.isStoragePriority()) && this.villager.hasVillage()
                && this.villager.isDeliveryTime()) {
            this.deliveryId = this.villager.getDesireSet().getDeliveryId(this.villager, this.villager.isStoragePriority() ? 1 : 3);
            if (this.deliveryId > 0) {
                this.itemCarryingCopy = this.villager.getDesireSet().getDeliveryItemCopy(this.villager);
                return super.canUse();
            }
        }
        return false;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.dropOffTick >= 0) {
            return true;
        }
        return this.villager.getDesireSet().isDeliveryMatch(this.deliveryId) && super.canContinueToUse();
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
    public void start() {
        super.start();
        if (!this.itemCarryingCopy.isEmpty()) {
            this.villager.equipActionItem(this.itemCarryingCopy);
        }
    }

    @Override
    public boolean isInterruptable() {
        return this.dropOffTick <= 0;
    }

    @Override
    public void tick() {
        super.tick();
        if (this.dropOffTick >= 0) {
            this.dropOffTick--;
            if (this.dropOffTick == 25) {
                this.dropOffItems();
                this.villager.throttledSadness(-1);
            } else if (this.dropOffTick == 0) {
                this.closeChest();
                this.dropOffTick = -1;
            }
        }
    }

    @Override
    public void stop() {
        this.closeChest();
        this.dropOffTick = -1;
        this.deliveryId = 0;
        super.stop();
        if (!this.itemCarryingCopy.isEmpty()) {
            this.villager.unequipActionItem(this.itemCarryingCopy);
            this.itemCarryingCopy = ItemStack.EMPTY;
            this.villager.setStoragePriority();
        }
    }

    @Override
    protected void onArrival() {
        super.onArrival();
        this.dropOffTick = 50;
        this.openChest();
    }

    protected void dropOffItems() {
        if (this.chest != null && this.isNearDestination(5.0) && !this.chest.isRemoved()) {
            this.villager.setStoragePriority();
            if (!this.villager.getDesireSet().deliverItems(this.villager, this.chest, this.deliveryId)) {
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
