package net.tangotek.tektopia;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** One connected patch of farmland at a single height (port of VillageFarm). */
public class VillageFarm {
    private static int nextId = 1;
    public static int MAX_AREA = 1000;
    private static final int MAX_TILES = 2500;

    private final int farmId;
    private int cropUpdateTick;
    protected final Level level;
    private int distanceToVillageCenter;
    protected AABB aabb;
    protected List<BlockPos> fullCrops = new ArrayList<>();
    protected Set<BlockPos> activeFarmland = new HashSet<>();
    /** Crop that was last harvested on a tile, so a field that was emptied completely can be replanted. */
    private final Map<BlockPos, Block> replantMemory = new HashMap<>();
    private int blocks = 0;
    private double weightScore;

    public VillageFarm(Level level, BlockPos startPos, Village village) {
        this.farmId = nextId++;
        this.level = level;
        this.floodFill(startPos);
        this.distanceToVillageCenter = (int) this.getFarmCenter().distanceTo(Vec3.atCenterOf(village.getCenter()));
        this.cropUpdateTick = 500 + level.random.nextInt(500);
        this.updateWeightScore(village.getSize());
    }

    /** Iterative (a long strip of farmland would overflow the stack of a recursive fill). */
    private void floodFill(BlockPos start) {
        Set<BlockPos> tested = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        int y = start.getY();
        int minX = start.getX();
        int maxX = minX;
        int minZ = start.getZ();
        int maxZ = minZ;
        int count = 0;
        while (!queue.isEmpty() && tested.size() < MAX_TILES) {
            BlockPos pos = queue.poll();
            if (!tested.add(pos) || !isFarmLand(this.level, pos)) {
                continue;
            }
            if ((maxX - minX) * (maxZ - minZ) >= MAX_AREA) {
                continue;
            }
            count++;
            minX = Math.min(minX, pos.getX());
            maxX = Math.max(maxX, pos.getX());
            minZ = Math.min(minZ, pos.getZ());
            maxZ = Math.max(maxZ, pos.getZ());
            BlockPos target = CropHelper.harvestTargetAbove(this.level, pos);
            if (target != null && !this.fullCrops.contains(target)) {
                this.fullCrops.add(target);
            }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos next = pos.relative(d);
                if (!tested.contains(next)) {
                    queue.add(next);
                }
            }
        }
        this.blocks = count;
        this.aabb = new AABB(minX, y, minZ, maxX, y, maxZ);
    }

    public int size() {
        return this.blocks;
    }

    public void updateWeightScore(int villageSize) {
        this.weightScore = (double) villageSize / (double) Math.max(1, this.distanceToVillageCenter) * (double) this.blocks;
    }

    public double getWeightScore() {
        return this.weightScore;
    }

    private Vec3 getFarmCenter() {
        return this.aabb.getCenter();
    }

    public boolean isBlockInside(BlockPos pos) {
        return pos.getX() >= this.aabb.minX && pos.getX() <= this.aabb.maxX
                && pos.getZ() >= this.aabb.minZ && pos.getZ() <= this.aabb.maxZ
                && pos.getY() >= this.aabb.minY && pos.getY() <= this.aabb.maxY;
    }

    /** Hands out (and forgets) a random harvestable block; the list is rebuilt every few hundred ticks. */
    @Nullable
    public BlockPos getMaxAgeCrop() {
        while (!this.fullCrops.isEmpty()) {
            BlockPos pos = this.fullCrops.remove(this.level.random.nextInt(this.fullCrops.size()));
            if (CropHelper.isHarvestable(this.level, pos)) {
                return pos;
            }
        }
        return null;
    }

    /** A random tile of this farm (anything inside the bounds) that passes the test and sits next to farmland and water. */
    @Nullable
    public BlockPos getFarmland(Predicate<BlockPos> pred) {
        for (int i = 0; i < 20; i++) {
            int x = Mth.nextInt(this.level.random, (int) this.aabb.minX, (int) this.aabb.maxX);
            int z = Mth.nextInt(this.level.random, (int) this.aabb.minZ, (int) this.aabb.maxZ);
            BlockPos pos = new BlockPos(x, (int) this.aabb.minY, z);
            if (this.level.hasChunkAt(pos) && !this.activeFarmland.contains(pos) && this.isFarmlandAdjacent(pos)
                    && pred.test(pos) && this.isNearWater(pos)) {
                this.activeFarmland.add(pos);
                return pos;
            }
        }
        return null;
    }

    private boolean isFarmlandAdjacent(BlockPos pos) {
        int count = 0;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (isFarmLand(this.level, pos.relative(d))) {
                count++;
            }
        }
        return count >= 2;
    }

    /** Same reach as vanilla farmland hydration: 4 blocks sideways, same level or one above. */
    private boolean isNearWater(BlockPos pos) {
        for (BlockPos test : BlockPos.betweenClosed(pos.offset(-4, 0, -4), pos.offset(4, 1, 4))) {
            if (this.level.hasChunkAt(test) && this.level.getFluidState(test).is(FluidTags.WATER)) {
                return true;
            }
        }
        return false;
    }

    public int distanceToVillageCenter() {
        return this.distanceToVillageCenter;
    }

    public void update(BlockPos villageCenter) {
        this.cropUpdateTick--;
        if (this.cropUpdateTick <= 0) {
            this.refreshFullCrops();
            this.activeFarmland.clear();
        }
    }

    private void refreshFullCrops() {
        this.fullCrops.clear();
        for (int x = (int) this.aabb.minX; x <= (int) this.aabb.maxX; x++) {
            for (int z = (int) this.aabb.minZ; z <= (int) this.aabb.maxZ; z++) {
                BlockPos farmlandPos = new BlockPos(x, (int) this.aabb.minY, z);
                if (this.level.hasChunkAt(farmlandPos)) {
                    BlockPos target = CropHelper.harvestTargetAbove(this.level, farmlandPos);
                    if (target != null && !this.fullCrops.contains(target)) {
                        this.fullCrops.add(target);
                    }
                }
            }
        }
        this.cropUpdateTick = 250 + this.level.random.nextInt(250);
    }

    /** A crop (or melon/pumpkin stem next to it) just grew at pos. */
    public void onCropGrow(BlockPos pos) {
        this.checkGrown(pos);
        for (Direction d : Direction.Plane.HORIZONTAL) {
            this.checkGrown(pos.relative(d));
        }
    }

    private void checkGrown(BlockPos pos) {
        if (this.isBlockInside(pos.below()) && !this.fullCrops.contains(pos) && CropHelper.isHarvestable(this.level, pos)) {
            this.fullCrops.add(pos.immutable());
        }
    }

    public void rememberCrop(BlockPos cropPos, Block block) {
        this.replantMemory.put(cropPos.immutable(), block);
    }

    public void forgetCrop(BlockPos cropPos) {
        this.replantMemory.remove(cropPos);
    }

    @Nullable
    public Block getRememberedCrop(BlockPos cropPos) {
        return this.replantMemory.get(cropPos);
    }

    public AABB getAABB() {
        return this.aabb;
    }

    public Vec3 getCenter() {
        return this.aabb.getCenter();
    }

    public String debug() {
        return "Farm #" + this.farmId + "  fullCrops: " + this.fullCrops.size() + " W: " + (int) this.getWeightScore()
                + "  C: " + BlockPos.containing(this.getCenter()) + " XZ: " + (this.aabb.maxX - this.aabb.minX) + ", "
                + (this.aabb.maxZ - this.aabb.minZ);
    }

    public int getArea() {
        return (int) (this.aabb.maxX - this.aabb.minX) * (int) (this.aabb.maxZ - this.aabb.minZ);
    }

    public static boolean isFarmLand(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.FARMLAND);
    }
}
