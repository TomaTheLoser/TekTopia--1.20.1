package net.tangotek.tektopia.structures;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.EntityBard;
import net.tangotek.tektopia.entities.EntityVillagerTek;

public class VillageStructureTavern extends VillageStructure {
    private EntityBard performingBard = null;

    protected VillageStructureTavern(Level world, Village v, ItemFrame itemFrame) {
        super(world, v, itemFrame, VillageStructureType.TAVERN, "Tavern");
    }

    @Override
    protected void scanSpecialBlock(BlockPos pos, Block block) {
        if (block == Blocks.NOTE_BLOCK) {
            this.addSpecialBlock(Blocks.NOTE_BLOCK, pos);
        }
        super.scanSpecialBlock(pos, block);
    }

    public void setPerformingBard(EntityBard bard) {
        this.performingBard = bard;
    }

    public EntityBard getPerformingBard() {
        return this.performingBard;
    }

    @Override
    public int getSitTime(EntityVillagerTek villager) {
        return 3000 + villager.getRandom().nextInt(2000);
    }

    @Override
    protected boolean shouldVillagerSit(EntityVillagerTek villager) {
        return true;
    }
}
