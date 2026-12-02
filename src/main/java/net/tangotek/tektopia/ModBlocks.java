package net.tangotek.tektopia;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import net.tangotek.tektopia.blocks.ChairBlock;
import net.tangotek.tektopia.entities.EntityVillagerTek;

public class ModBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, Tektopia.MODID);

    public static final RegistryObject<Block> CHAIR = BLOCKS.register("chair", ChairBlock::new);
    public static final RegistryObject<Item> CHAIR_ITEM = ModItems.ITEMS.register("chair",
            () -> new BlockItem(CHAIR.get(), new Item.Properties()));

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
    }

    /**
     * A villager breaks a block. The drops are spawned in the world; with makeVillagerItem they carry the VILLAGER tag
     * (replaces the 1.12 HarvestDropsEvent hook).
     */
    public static void villagerDestroyBlock(BlockPos pos, EntityVillagerTek villager, boolean dropBlock, boolean makeVillagerItem) {
        if (!(villager.level() instanceof ServerLevel level)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        if (dropBlock) {
            for (ItemStack drop : Block.getDrops(state, level, pos, level.getBlockEntity(pos), villager, ItemStack.EMPTY)) {
                if (makeVillagerItem) {
                    VillageItemTags.makeTaggedItem(drop, ItemTagType.VILLAGER);
                }
                Block.popResource(level, pos, drop);
            }
        }
        level.destroyBlock(pos, false, villager);
    }
}
