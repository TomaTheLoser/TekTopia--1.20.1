package net.tangotek.tektopia.structures;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.tangotek.tektopia.Village;

/** Storage room: every chest inside becomes village storage. Crafting tables and furnaces are remembered for crafters. */
public class VillageStructureStorage extends VillageStructure {
    protected Map<BlockPos, ChestBlockEntity> storageBlocks;
    protected Map<BlockPos, ChestBlockEntity> newStorageBlocks;

    protected VillageStructureStorage(Level world, Village v, ItemFrame itemFrame) {
        super(world, v, itemFrame, VillageStructureType.STORAGE, "Storage");
    }

    @Override
    protected void onFloorScanStart() {
        this.newStorageBlocks = new HashMap<>();
    }

    @Override
    protected void scanSpecialBlock(BlockPos pos, Block block) {
        BlockEntity te = this.world.getBlockEntity(pos);
        if (te instanceof ChestBlockEntity chest) {
            this.newStorageBlocks.put(pos.immutable(), chest);
            this.specialAdded = true;
        } else if (block == Blocks.CRAFTING_TABLE) {
            this.addSpecialBlock(Blocks.CRAFTING_TABLE, pos);
        } else if (block == Blocks.FURNACE && this.getUnoccupiedSpecialBlock(Blocks.FURNACE) == null) {
            this.addSpecialBlock(Blocks.FURNACE, pos);
        }
        super.scanSpecialBlock(pos, block);
    }

    @Override
    protected void onFloorScanEnd() {
        if (this.storageBlocks != null) {
            Set<BlockPos> removedKeys = new HashSet<>(this.storageBlocks.keySet());
            removedKeys.removeAll(this.newStorageBlocks.keySet());
            removedKeys.forEach(bp -> this.village.removeStorageChest(this.storageBlocks.get(bp)));
            Set<BlockPos> addedKeys = new HashSet<>(this.newStorageBlocks.keySet());
            addedKeys.removeAll(this.storageBlocks.keySet());
            addedKeys.forEach(bp -> this.village.addStorageChest(this.newStorageBlocks.get(bp)));
            // A chest block entity can be replaced (chunk reload, chest re-placed): swap in the new instance.
            this.newStorageBlocks.forEach((bp, chest) -> {
                ChestBlockEntity old = this.storageBlocks.get(bp);
                if (old != null && old != chest) {
                    this.village.removeStorageChest(old);
                    this.village.addStorageChest(chest);
                }
            });
        } else {
            this.village.resetStorage();
            this.newStorageBlocks.values().forEach(chest -> this.village.addStorageChest(chest));
        }
        this.storageBlocks = this.newStorageBlocks;
    }

    @Override
    public void onDestroy() {
        if (this.storageBlocks != null) {
            this.storageBlocks.values().forEach(chest -> this.village.removeStorageChest(chest));
        }
        super.onDestroy();
    }

    @Override
    public int getMaxAllowed() {
        return 1;
    }
}
