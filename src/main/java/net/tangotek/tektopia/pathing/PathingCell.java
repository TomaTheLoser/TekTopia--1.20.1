package net.tangotek.tektopia.pathing;

import net.minecraft.core.BlockPos;

public class PathingCell {
    public final int x;
    public final int y;
    public final int z;
    public final byte level;

    public PathingCell(BlockPos bp, byte level) {
        this(bp.getX(), bp.getY(), bp.getZ(), level);
    }

    private PathingCell(int x, int y, int z, byte level) {
        this.x = x;
        this.y = y;
        this.z = z;
        this.level = level;
    }

    public BlockPos getBlockPos() {
        return new BlockPos(this.x, this.y, this.z);
    }

    public PathingCell up() {
        return this.up((byte) 1);
    }

    public PathingCell up(byte levels) {
        return new PathingCell(this.x >> levels, this.y >> levels, this.z >> levels, (byte) (this.level + levels));
    }

    @Override
    public boolean equals(Object o) {
        if (!(o instanceof PathingCell other)) {
            return false;
        }
        return this.x == other.x && this.y == other.y && this.z == other.z && this.level == other.level;
    }

    @Override
    public String toString() {
        return "[" + this.level + "][" + this.x + ", " + this.y + ", " + this.z + "]";
    }

    public static int hashCode(int x, int z) {
        return 31 * x + z;
    }

    @Override
    public int hashCode() {
        return hashCode(this.x, this.z);
    }
}
