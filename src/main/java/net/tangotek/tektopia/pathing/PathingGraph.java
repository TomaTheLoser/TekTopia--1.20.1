package net.tangotek.tektopia.pathing;

import java.util.Deque;
import java.util.LinkedList;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.tangotek.tektopia.Village;

/** Hierarchical walkable-block graph of one village, grown from the Town Hall door. */
public class PathingGraph {
    /** Original value was 16000 per tick; lowered so a phone does not lag on the first scan. */
    private static final int NODES_PER_TICK = 4000;

    protected final Level level;
    protected final Village village;
    private final PathingCellMap baseCellMap;
    private final Deque<PathingNode> nodeProcessQueue = new LinkedList<>();
    private boolean initialQueueComplete = false;

    public PathingGraph(Level level, Village v) {
        this.level = level;
        this.village = v;
        this.baseCellMap = new PathingCellMap(120);
    }

    public int nodeCount() {
        return this.baseCellMap.nodeCount();
    }

    public boolean isProcessing() {
        return !this.nodeProcessQueue.isEmpty() || this.baseCellMap.nodeCount() <= 0;
    }

    public void seedVillage(BlockPos bp) {
        byte clearanceHeight = 0;
        if (BasePathingNode.isPassable(this.level, bp) && BasePathingNode.isPassable(this.level, bp.above())) {
            clearanceHeight = 2;
            if (BasePathingNode.isPassable(this.level, bp.above(2))) {
                clearanceHeight++;
            }
        }
        if (clearanceHeight >= 2) {
            BasePathingNode baseNode = new BasePathingNode(bp, clearanceHeight);
            this.baseCellMap.putNode(baseNode, this.level);
            this.nodeProcessQueue.addLast(baseNode);
        }
    }

    /** Nodes that had a neighbour in a not-yet-loaded chunk; retried once that chunk loads (fixes graph holes after a restart). */
    private final java.util.Set<BasePathingNode> deferred = new java.util.LinkedHashSet<>();
    private int deferTick = 0;

    public void deferNode(BasePathingNode node) {
        this.deferred.add(node);
    }

    private void retryDeferred() {
        java.util.Iterator<BasePathingNode> it = this.deferred.iterator();
        while (it.hasNext()) {
            BasePathingNode n = it.next();
            if (n.isDestroyed()) {
                it.remove();
                continue;
            }
            BlockPos bp = n.getBlockPos();
            boolean ready = true;
            for (BlockPos nb : new BlockPos[]{bp.east(), bp.west(), bp.south(), bp.north()}) {
                if (this.isInRange(nb) && !this.level.hasChunkAt(nb)) {
                    ready = false;
                    break;
                }
            }
            if (ready) {
                it.remove();
                this.addLastNode(n);
            }
        }
    }

    public void update() {
        if (++this.deferTick >= 40) {
            this.deferTick = 0;
            this.retryDeferred();
        }
        this.processNodeQueue();
    }

    private void processNodeQueue() {
        int processed = 0;
        while (!this.nodeProcessQueue.isEmpty() && processed < NODES_PER_TICK) {
            PathingNode node = this.nodeProcessQueue.pollFirst();
            if (node != null && !node.isDestroyed()) {
                node.process(this.level, this.baseCellMap, this);
            }
            processed++;
        }
        if (this.nodeProcessQueue.isEmpty() && this.baseCellMap.nodeCount() > 1000) {
            this.initialQueueComplete = true;
        }
    }

    public boolean isInitialQueueComplete() {
        return this.initialQueueComplete;
    }

    public boolean isInRange(BlockPos bp) {
        return this.village.isInVillage(bp);
    }

    public void addFirstNode(PathingNode node) {
        if (!node.isDestroyed() && !node.isQueued()) {
            node.queue();
            this.nodeProcessQueue.addFirst(node);
        }
    }

    public void addLastNode(PathingNode node) {
        if (!node.isDestroyed() && !node.isQueued()) {
            node.queue();
            this.nodeProcessQueue.addLast(node);
        }
    }

    public void onBlockUpdate(Level level, BlockPos bp) {
        BasePathingNode baseNode;
        while ((baseNode = this.baseCellMap.getNodeYRange(bp.getX(), bp.getY() - 2, bp.getY() + 1, bp.getZ())) != null) {
            this.baseCellMap.removeNode(baseNode, this);
        }
        this.baseCellMap.updateNodes(bp.getX() + 1, bp.getY() - 2, bp.getY() + 1, bp.getZ(), this);
        this.baseCellMap.updateNodes(bp.getX() - 1, bp.getY() - 2, bp.getY() + 1, bp.getZ(), this);
        this.baseCellMap.updateNodes(bp.getX(), bp.getY() - 2, bp.getY() + 1, bp.getZ() + 1, this);
        this.baseCellMap.updateNodes(bp.getX(), bp.getY() - 2, bp.getY() + 1, bp.getZ() - 1, this);
        if (this.isInitialQueueComplete()) {
            this.processNodeQueue();
        }
    }

    public boolean isInGraph(BlockPos bp) {
        return this.getBaseNode(bp.getX(), bp.getY(), bp.getZ()) != null;
    }

    public BasePathingNode getBaseNode(int x, int y, int z) {
        return this.baseCellMap.getNode(x, y, z);
    }

    public BasePathingNode getNodeYRange(int x, int y1, int y2, int z) {
        return this.baseCellMap.getNodeYRange(x, y1, y2, z);
    }

    public BasePathingNode getNearbyBaseNode(Vec3 pos, double widthX, double height, double widthZ) {
        BasePathingNode node = this.getBaseNode(Mth.floor(pos.x), Mth.floor(pos.y), Mth.floor(pos.z));
        if (node == null) {
            double halfX = widthX / 2.0;
            double halfZ = widthZ / 2.0;
            BlockPos corner1 = BlockPos.containing(pos.x - halfX, pos.y - 1.0, pos.z - halfZ);
            BlockPos corner2 = BlockPos.containing(pos.x + halfX, pos.y + height, pos.z + halfZ);
            for (BlockPos bp : BlockPos.betweenClosed(corner1, corner2)) {
                node = this.getBaseNode(bp.getX(), bp.getY(), bp.getZ());
                if (node != null) {
                    break;
                }
            }
        }
        return node;
    }

    public BasePathingNode getEdgeNode(BlockPos origin, Double minDist) {
        return this.baseCellMap.getEdgeNode(origin, minDist);
    }
}
