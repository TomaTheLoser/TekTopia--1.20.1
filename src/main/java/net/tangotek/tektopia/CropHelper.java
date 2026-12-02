package net.tangotek.tektopia;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.StemGrownBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraftforge.common.Tags;

/**
 * Block-agnostic crop logic for the farmer. Nothing here lists crops by name (apart from the AI filter
 * names), so crops from other mods work as long as they behave like vanilla crops.
 *
 * A "crop" is any CropBlock, or any bonemealable block with an "age" property (not stems).
 * Melons and pumpkins are handled through their stems: the farmer harvests the fruit block.
 */
public final class CropHelper {
    private CropHelper() {
    }

    /** What the farmer is going to plant, and the item that gets used up. */
    public record PlantChoice(BlockState state, Item seed) {
    }

    @Nullable
    public static IntegerProperty getAgeProperty(BlockState state) {
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty ip && ip.getName().equals("age")) {
                return ip;
            }
        }
        return null;
    }

    /** True for growing plants the farmer can plant and harvest (not stems, not the melon/pumpkin fruit). */
    public static boolean isCropBlockState(BlockState state) {
        Block block = state.getBlock();
        if (block instanceof StemBlock || block instanceof AttachedStemBlock) {
            return false;
        }
        if (block instanceof CropBlock) {
            return true;
        }
        return block instanceof BonemealableBlock && getAgeProperty(state) != null;
    }

    public static boolean isMatureCrop(BlockState state) {
        if (!isCropBlockState(state)) {
            return false;
        }
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        IntegerProperty age = getAgeProperty(state);
        if (age == null) {
            return false;
        }
        int max = 0;
        for (Integer v : age.getPossibleValues()) {
            max = Math.max(max, v);
        }
        return state.getValue(age) >= max;
    }

    /** A mature crop standing on farmland, or a fruit block that an attached stem on farmland is holding. */
    public static boolean isHarvestable(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        if (isMatureCrop(state)) {
            return level.getBlockState(pos.below()).is(Blocks.FARMLAND);
        }
        if (state.getBlock() instanceof StemGrownBlock) {
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos stemPos = pos.relative(d);
                BlockState stem = level.getBlockState(stemPos);
                if (stem.getBlock() instanceof AttachedStemBlock
                        && stem.getValue(AttachedStemBlock.FACING) == d.getOpposite()
                        && level.getBlockState(stemPos.below()).is(Blocks.FARMLAND)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** The harvestable block that belongs to this farmland tile (the crop above it, or its stem's fruit), or null. */
    @Nullable
    public static BlockPos harvestTargetAbove(Level level, BlockPos farmlandPos) {
        BlockPos cropPos = farmlandPos.above();
        if (!level.hasChunkAt(cropPos)) {
            return null;
        }
        BlockState state = level.getBlockState(cropPos);
        if (isMatureCrop(state)) {
            return cropPos;
        }
        if (state.getBlock() instanceof AttachedStemBlock) {
            BlockPos fruitPos = cropPos.relative(state.getValue(AttachedStemBlock.FACING));
            if (isHarvestable(level, fruitPos)) {
                return fruitPos;
            }
        }
        return null;
    }

    /** Suffix of the AI filter ("harvest_" / "plant_" + this) that controls this block. */
    public static String filterKey(Block block) {
        if (block == Blocks.WHEAT) {
            return "tile.crops";
        } else if (block == Blocks.CARROTS) {
            return "tile.carrots";
        } else if (block == Blocks.POTATOES) {
            return "tile.potatoes";
        } else if (block == Blocks.BEETROOTS) {
            return "tile.beetroots";
        } else if (block == Blocks.MELON) {
            return "tile.melons";
        } else if (block == Blocks.PUMPKIN) {
            return "tile.pumpkins";
        } else if (block == Blocks.TORCHFLOWER_CROP) {
            return "tile.torchflowers";
        } else if (block == Blocks.PITCHER_CROP) {
            return "tile.pitcher_plants";
        }
        return "tile.other_crops";
    }

    public static boolean isSeed(ItemStack stack) {
        if (stack.is(Tags.Items.SEEDS)) {
            return true;
        }
        if (stack.getItem() instanceof BlockItem bi) {
            BlockState def = bi.getBlock().defaultBlockState();
            return isCropBlockState(def) || bi.getBlock() instanceof StemBlock;
        }
        return false;
    }

    /**
     * Decides what to plant on an empty tile: the crop that most of the 4 neighbours are (like the original),
     * otherwise the crop that was last harvested on this exact tile. Stems are never planted.
     */
    @Nullable
    public static PlantChoice choosePlant(Level level, BlockPos cropPos, @Nullable Block remembered) {
        Map<Block, Integer> counts = new LinkedHashMap<>();
        Map<Block, BlockPos> samples = new LinkedHashMap<>();
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos np = cropPos.relative(d);
            if (!level.hasChunkAt(np)) {
                continue;
            }
            BlockState ns = level.getBlockState(np);
            if (isCropBlockState(ns) && level.getBlockState(np.below()).is(Blocks.FARMLAND)) {
                counts.merge(ns.getBlock(), 1, Integer::sum);
                samples.putIfAbsent(ns.getBlock(), np);
            }
        }
        Block best = null;
        int bestCount = 0;
        for (Map.Entry<Block, Integer> e : counts.entrySet()) {
            if (e.getValue() > bestCount) {
                best = e.getKey();
                bestCount = e.getValue();
            }
        }
        if (best != null) {
            BlockPos sample = samples.get(best);
            return toChoice(level, sample, level.getBlockState(sample));
        }
        if (remembered != null) {
            return toChoice(level, cropPos, remembered.defaultBlockState());
        }
        return null;
    }

    @Nullable
    private static PlantChoice toChoice(Level level, BlockPos pos, BlockState state) {
        ItemStack seed = state.getBlock().getCloneItemStack(level, pos, state);
        if (seed.getItem() instanceof BlockItem bi) {
            BlockState plant = bi.getBlock().defaultBlockState();
            if (isCropBlockState(plant)) {
                return new PlantChoice(plant, seed.getItem());
            }
        }
        return null;
    }
}
