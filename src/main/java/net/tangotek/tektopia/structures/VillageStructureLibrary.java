package net.tangotek.tektopia.structures;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.Village;

public class VillageStructureLibrary extends VillageStructure {
    protected VillageStructureLibrary(Level world, Village v, ItemFrame itemFrame) {
        super(world, v, itemFrame, VillageStructureType.LIBRARY, "Library");
    }

    @Override
    protected void scanSpecialBlock(BlockPos pos, Block block) {
        if (block == Blocks.ENCHANTING_TABLE) {
            this.addSpecialBlock(Blocks.ENCHANTING_TABLE, pos);
        } else if (block == Blocks.BOOKSHELF) {
            this.addSpecialBlock(Blocks.BOOKSHELF, pos);
        } else if (block == Blocks.CRAFTING_TABLE) {
            this.addSpecialBlock(Blocks.CRAFTING_TABLE, pos);
        }

        super.scanSpecialBlock(pos, block);
    }
}
