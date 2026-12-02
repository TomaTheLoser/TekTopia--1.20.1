package net.tangotek.tektopia.pathing;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.tangotek.tektopia.structures.VillageStructure;

/** Walkable block position (level 0 of the pathing graph). */
public class BasePathingNode extends PathingNode {
    private final byte clearanceHeight;

    public BasePathingNode(BlockPos bp, byte ch) {
        super(new PathingCell(bp, (byte) 0));
        this.clearanceHeight = ch;
    }

    public byte getClearanceHeight() {
        return this.clearanceHeight;
    }

    @Override
    public int updateConnections(Level level, PathingCellMap cellMap, PathingGraph graph) {
        this.checkConnection(level, cellMap, graph, 1, 0);
        this.checkConnection(level, cellMap, graph, -1, 0);
        this.checkConnection(level, cellMap, graph, 0, 1);
        this.checkConnection(level, cellMap, graph, 0, -1);
        if (this.parent == null) {
            this.parent = new PathingNode(this.getCell().up());
            this.parent.addChild(this);
            graph.addLastNode(this.parent);
        }
        return 0;
    }

    private void checkConnection(Level level, PathingCellMap cellMap, PathingGraph graph, int x, int z) {
        BlockPos neighbor = this.getBlockPos().offset(x, 0, z);
        // Deviation: never force-load chunks (the original did not care in 1.12).
        if (!graph.isInRange(neighbor)) {
            return;
        }
        if (!level.hasChunkAt(neighbor)) {
            graph.deferNode(this);
            return;
        }
        PathingNode connected = this.getConnection(x, z);
        if (connected == null) {
            boolean newNode = false;
            BasePathingNode node = this.getExistingNeighbor(cellMap, x, z);
            if (node == null) {
                node = this.checkWalkableNeighbor(level, x, z);
                if (node != null) {
                    newNode = true;
                }
            }
            if (node != null && this.canWalkTo(node)) {
                connectNodes(this, node, graph);
                if (newNode) {
                    graph.addFirstNode(node);
                    cellMap.putNode(node, level);
                }
            }
        } else {
            this.checkParentLink(connected);
        }
    }

    private BasePathingNode checkWalkableNeighbor(Level level, int x, int z) {
        BlockPos bp = this.getBlockPos().offset(x, 0, z);
        if (!canWalkOn(level, bp)) {
            bp = bp.below();
            if (!canWalkOn(level, bp)) {
                bp = bp.below();
                if (!canWalkOn(level, bp)) {
                    bp = null;
                }
            }
        }
        if (bp != null) {
            bp = bp.above();
            byte clearance = 0;
            if (isPassable(level, bp) && isPassable(level, bp.above(1))) {
                clearance = 2;
                if (isPassable(level, bp.above(2))) {
                    clearance++;
                }
            }
            if (clearance >= 2) {
                return new BasePathingNode(bp, clearance);
            }
        }
        return null;
    }

    public static boolean isPassable(Level level, BlockPos bp) {
        BlockState state = level.getBlockState(bp);
        if ((state.getBlock() instanceof LiquidBlock)) {
            return false;
        }
        return state.getCollisionShape(level, bp).isEmpty() || isPortal(level, bp);
    }

    private static boolean isPortal(Level level, BlockPos bp) {
        return VillageStructure.isWoodDoor(level, bp) || VillageStructure.isGate(level, bp);
    }

    public static boolean canWalkOn(Level level, BlockPos bp) {
        if (!isPassable(level, bp)) {
            BlockState state = level.getBlockState(bp);
            return !(state.getBlock() instanceof LiquidBlock) && !(state.getBlock() instanceof FenceBlock) && !(state.getBlock() instanceof WallBlock);
        }
        return false;
    }

    private boolean canWalkTo(BasePathingNode node) {
        return node.getCell().y == this.getCell().y - 1 && node.getClearanceHeight() >= 3
                || node.getCell().y == this.getCell().y
                || node.getCell().y == this.getCell().y + 1 && this.getClearanceHeight() >= 3;
    }

    private BasePathingNode getExistingNeighbor(PathingCellMap cellMap, int x, int z) {
        return cellMap.getNodeYRange(this.getCell().x + x, this.getCell().y - 1, this.getCell().y + 1, this.getCell().z + z);
    }
}
