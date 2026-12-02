package net.tangotek.tektopia.blockfinder;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.LeavesBlock;
import net.tangotek.tektopia.Village;

/** Finds tree bases around a village by probing for leaves (port of TreeScanner + BlockScanner). */
public class TreeScanner {
    private final Village village;
    private final Random rng = new Random();
    private final int scansPerTick;
    private long tickCount = 0;
    private long releaseTick = 0;
    private final List<BlockPos> scanned = new ArrayList<>();
    private final LinkedList<BlockPos> recent = new LinkedList<>();
    private final Map<BlockPos, Long> claimed = new HashMap<>();

    public TreeScanner(Village village, int scansPerTick) {
        this.village = village;
        this.scansPerTick = scansPerTick;
    }

    public boolean hasBlocks() {
        return !this.scanned.isEmpty();
    }

    public void update() {
        this.tickCount++;
        if (!this.recent.isEmpty()) {
            BlockPos r = this.recent.removeFirst();
            for (int x = -7; x <= 7; x++) {
                for (int z = -7; z <= 7; z++) {
                    this.scanBlock(r.offset(x, 2, z));
                }
            }
        }
        for (int i = 0; i < this.scansPerTick; i++) {
            float mod = this.rng.nextFloat();
            int radius = Math.max((int) (this.village.getSize() * mod), 20);
            int vert = (int) (20.0F * mod) + 5;
            var box = this.village.getAABB();
            int x = this.village.getCenter().getX() + radius - this.rng.nextInt(radius * 2);
            int yMin = (int) box.minY - vert;
            int y = yMin + this.rng.nextInt(Math.max((int) box.maxY + vert - yMin, 0) + 1);
            int z = this.village.getCenter().getZ() + radius - this.rng.nextInt(radius * 2);
            this.scanBlock(new BlockPos(x, y, z));
        }
        if (this.releaseTick-- < 0) {
            this.releaseTick = 100;
            this.claimed.values().removeIf(t -> this.tickCount - t > 2400);
        }
    }

    private void scanBlock(BlockPos pos) {
        if (this.village.isInVillage(pos)) {
            BlockPos tree = this.testBlock(this.village.getLevel(), pos);
            if (tree != null && !this.scanned.contains(tree) && !this.claimed.containsKey(tree)) {
                this.scanned.add(tree);
                this.recent.add(tree);
            }
        }
    }

    @Nullable
    private BlockPos testBlock(Level level, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !isLeaf(level.getBlockState(pos))) {
            return null;
        }
        // A trunk anywhere under / beside this leaf (canopies are wide, so look a bit further than the original).
        for (int dy = -1; dy >= -3; dy--) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    BlockPos t = treeTest(level, pos.offset(x, dy, z));
                    if (t != null) {
                        return t;
                    }
                }
            }
        }
        return null;
    }

    /** Closest unclaimed tree to `from`, or null. */
    @Nullable
    public BlockPos requestTree(BlockPos from) {
        this.scanned.sort((a, b) -> Double.compare(a.distSqr(from), b.distSqr(from)));
        while (!this.scanned.isEmpty()) {
            BlockPos bp = this.scanned.remove(0);
            if (isLog(this.village.getLevel().getBlockState(bp))) {
                this.claimed.put(bp, this.tickCount);
                return bp;
            }
        }
        return null;
    }

    public void releaseClaim(BlockPos pos) {
        this.claimed.remove(pos);
    }

    /**
     * Returns the base log of the tree at/above `bp`: the trunk stands on dirt/sand and natural leaves hang
     * around it. (The original demanded foliage on BOTH the west and east side at one height, which rejected
     * many perfectly normal trees.)
     */
    @Nullable
    public static BlockPos treeTest(Level level, BlockPos bp) {
        while (isLog(level.getBlockState(bp))) {
            bp = bp.below();
            BlockState ground = level.getBlockState(bp);
            if (ground.is(BlockTags.DIRT) || ground.is(BlockTags.SAND)) {
                BlockPos base = bp.above();
                return hasFoliage(level, base) ? base : null;
            }
        }
        return null;
    }

    private static boolean hasFoliage(Level level, BlockPos base) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        int leaves = 0;
        for (int dy = 2; dy <= 14; dy++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    m.set(base.getX() + x, base.getY() + dy, base.getZ() + z);
                    if (level.hasChunkAt(m) && isLeaf(level.getBlockState(m)) && ++leaves >= 4) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    public static boolean isLog(BlockState s) {
        return s.is(BlockTags.LOGS);
    }

    public static boolean isLeaf(BlockState s) {
        return s.is(BlockTags.LEAVES) && (!s.hasProperty(LeavesBlock.PERSISTENT) || !s.getValue(LeavesBlock.PERSISTENT));
    }
}
