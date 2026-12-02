package net.tangotek.tektopia.structures;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.Village;

public class VillageStructureKitchen extends VillageStructure {
    protected VillageStructureKitchen(Level world, Village v, ItemFrame itemFrame) {
        super(world, v, itemFrame, VillageStructureType.KITCHEN, "Kitchen");
    }

    @Override
    protected void scanSpecialBlock(BlockPos pos, Block block) {
        if (block == Blocks.CRAFTING_TABLE) {
            this.addSpecialBlock(Blocks.CRAFTING_TABLE, pos);
        } else if (block == Blocks.FURNACE) {
            this.addSpecialBlock(Blocks.FURNACE, pos);
        }

        super.scanSpecialBlock(pos, block);
    }
}
