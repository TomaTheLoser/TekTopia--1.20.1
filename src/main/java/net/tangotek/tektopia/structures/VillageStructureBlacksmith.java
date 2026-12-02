package net.tangotek.tektopia.structures;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.Village;

public class VillageStructureBlacksmith extends VillageStructure {
    protected VillageStructureBlacksmith(Level world, Village v, ItemFrame itemFrame) {
        super(world, v, itemFrame, VillageStructureType.BLACKSMITH, "Blacksmith");
    }

    @Override
    protected void scanSpecialBlock(BlockPos pos, Block block) {
        if (block == Blocks.ANVIL || block == Blocks.CHIPPED_ANVIL || block == Blocks.DAMAGED_ANVIL) {
            this.addSpecialBlock(Blocks.ANVIL, pos);
        } else if (block == Blocks.CRAFTING_TABLE) {
            this.addSpecialBlock(Blocks.CRAFTING_TABLE, pos);
        } else if (block == Blocks.FURNACE) {
            this.addSpecialBlock(Blocks.FURNACE, pos);
        }

        super.scanSpecialBlock(pos, block);
    }
}
