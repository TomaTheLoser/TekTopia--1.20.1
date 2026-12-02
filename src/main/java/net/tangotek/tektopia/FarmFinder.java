package net.tangotek.tektopia;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Finds the farmland patches around a village by random probing (port of FarmFinder). */
public class FarmFinder {
    private final List<VillageFarm> farms = new ArrayList<>();
    private final Level level;
    private final Village village;
    private double totalFarmWeight;
    private int discoverTick = 0;

    public FarmFinder(Level level, Village village) {
        this.level = level;
        this.village = village;
    }

    @Nullable
    public BlockPos getFarmland(Predicate<BlockPos> pred) {
        double roll = this.level.random.nextDouble() * this.totalFarmWeight;
        for (VillageFarm farm : this.farms) {
            if (farm.getWeightScore() >= roll) {
                BlockPos pos = farm.getFarmland(pred);
                if (pos != null) {
                    return pos;
                }
            }
            roll -= farm.getWeightScore();
        }
        return null;
    }

    @Nullable
    public BlockPos getMaxAgeCrop() {
        double roll = this.level.random.nextDouble() * this.totalFarmWeight;
        for (VillageFarm farm : this.farms) {
            if (farm.getWeightScore() >= roll) {
                BlockPos pos = farm.getMaxAgeCrop();
                if (pos != null) {
                    return pos;
                }
            }
            roll -= farm.getWeightScore();
        }
        return null;
    }

    public void update() {
        for (VillageFarm farm : this.farms) {
            farm.update(this.village.getCenter());
        }
        // Probing is the expensive part, so it only runs every few ticks.
        this.discoverTick++;
        if (this.discoverTick % 5 != 0) {
            return;
        }
        int i = 0;
        while (i < 15 && !this.findRandomFarm(0.3F) && !this.findRandomFarm(0.6F) && !this.findRandomFarm(1.0F)) {
            i++;
        }
    }

    private boolean findRandomFarm(float distanceScale) {
        int distance = Math.max(1, (int) ((float) this.village.getSize() * distanceScale));
        int height = (int) (20.0F * distanceScale);
        BlockPos center = this.village.getCenter();
        int x = center.getX() + distance - this.level.random.nextInt(distance * 2);
        int z = center.getZ() + distance - this.level.random.nextInt(distance * 2);
        if (!this.level.hasChunkAt(new BlockPos(x, center.getY(), z))) {
            return false;
        }
        int y;
        if (this.level.random.nextInt(10) < 6) {
            // Farmland is almost always the top block of its column, so the surface is a much better guess than a random height.
            y = this.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        } else {
            AABB box = this.village.getAABB();
            int minY = (int) box.minY;
            int maxY = (int) box.maxY;
            y = minY - height + this.level.random.nextInt(Math.max(1, maxY - minY + height * 2));
        }
        BlockPos testPos = new BlockPos(x, y, z);
        if (!VillageFarm.isFarmLand(this.level, testPos)) {
            return false;
        }
        for (VillageFarm farm : this.farms) {
            if (farm.isBlockInside(testPos)) {
                return false;
            }
        }
        VillageFarm newFarm = new VillageFarm(this.level, testPos, this.village);
        this.farms.add(newFarm);
        this.farms.removeIf(this::isFullyContained);
        this.totalFarmWeight = this.farms.stream().mapToDouble(VillageFarm::getWeightScore).sum();
        Collections.sort(this.farms, Comparator.comparingDouble(VillageFarm::getWeightScore));
        return true;
    }

    private boolean isFullyContained(VillageFarm farm) {
        for (VillageFarm f : this.farms) {
            if (f != farm && boxContainsBox(f.getAABB(), farm.getAABB())) {
                return true;
            }
        }
        return false;
    }

    private static boolean boxContainsBox(AABB b1, AABB b2) {
        return b1.minX <= b2.minX && b1.maxX >= b2.maxX && b1.minZ <= b2.minZ && b1.maxZ >= b2.maxZ
                && b1.minY <= b2.minY && b1.maxY >= b2.maxY;
    }

    public void onCropGrow(BlockPos pos) {
        for (VillageFarm farm : this.farms) {
            farm.onCropGrow(pos);
        }
    }

    public void rememberCrop(BlockPos cropPos, net.minecraft.world.level.block.Block block) {
        for (VillageFarm farm : this.farms) {
            if (farm.isBlockInside(cropPos.below())) {
                farm.rememberCrop(cropPos, block);
            }
        }
    }

    public void forgetCrop(BlockPos cropPos) {
        for (VillageFarm farm : this.farms) {
            farm.forgetCrop(cropPos);
        }
    }

    @Nullable
    public net.minecraft.world.level.block.Block getRememberedCrop(BlockPos cropPos) {
        for (VillageFarm farm : this.farms) {
            if (farm.isBlockInside(cropPos.below())) {
                net.minecraft.world.level.block.Block block = farm.getRememberedCrop(cropPos);
                if (block != null) {
                    return block;
                }
            }
        }
        return null;
    }
}
