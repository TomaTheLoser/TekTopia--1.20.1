package net.tangotek.tektopia.pathing;

import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.NavigableSet;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public class PathingCellMap {
    private final int defaultCapacity;
    private int nodeCount = 0;
    private BasePathingNode firstNode = null;
    private final Map<Integer, Map<Integer, Set<BasePathingNode>>> baseNodes;
    private final NavigableSet<BasePathingNode> edgeNodes = new TreeSet<>(
            Comparator.comparingInt(a -> (int) a.getBlockPos().distSqr(this.firstNode.getBlockPos())));
    private final Random rnd = new Random();

    public PathingCellMap(int defaultMapCapacity) {
        this.defaultCapacity = defaultMapCapacity;
        this.baseNodes = new HashMap<>(this.defaultCapacity);
    }

    public void putNode(BasePathingNode node, Level level) {
        if (this.firstNode == null) {
            this.firstNode = node;
            this.edgeNodes.add(node);
        }
        Map<Integer, Set<BasePathingNode>> zMap = this.baseNodes.computeIfAbsent(node.getCell().x, k -> new HashMap<>(this.defaultCapacity));
        Set<BasePathingNode> nodeSet = zMap.computeIfAbsent(node.getCell().z, k -> new HashSet<>());
        if (this.rnd.nextInt(30) == 0) {
            int edgeDist = this.getAxisDistance(this.firstNode.getBlockPos(), node.getBlockPos());
            if (edgeDist < 115 && level.canSeeSky(node.getBlockPos())) {
                this.edgeNodes.add(node);
                if (this.edgeNodes.size() > 10) {
                    this.edgeNodes.pollFirst();
                }
            }
        }
        if (!nodeSet.add(node)) {
            throw new IllegalArgumentException("Duplicate BasePathingNode encountered");
        }
        this.nodeCount++;
    }

    private int getAxisDistance(BlockPos bp1, BlockPos bp2) {
        return Math.max(Math.abs(bp1.getX() - bp2.getX()), Math.abs(bp1.getZ() - bp2.getZ()));
    }

    public void removeNode(BasePathingNode node, PathingGraph graph) {
        Set<BasePathingNode> nodeSet = this.getXZSet(node.getCell().x, node.getCell().z);
        if (nodeSet != null && nodeSet.remove(node)) {
            node.destroy(graph);
            this.nodeCount--;
        }
    }

    public int nodeCount() {
        return this.nodeCount;
    }

    public BasePathingNode getEdgeNode(BlockPos origin, double minDist) {
        if (!this.edgeNodes.isEmpty()) {
            int index = this.rnd.nextInt(this.edgeNodes.size());
            int i = 0;
            for (BasePathingNode edgeNode : this.edgeNodes) {
                if (i == index) {
                    return edgeNode;
                }
                i++;
            }
        }
        return null;
    }

    public BasePathingNode getNode(int x, int y, int z) {
        return this.getNodeYRange(x, y, y, z);
    }

    public BasePathingNode getNodeYRange(int x, int y1, int y2, int z) {
        Set<BasePathingNode> nodeSet = this.getXZSet(x, z);
        if (nodeSet != null) {
            for (BasePathingNode node : nodeSet) {
                if (node.getCell().y >= y1 && node.getCell().y <= y2) {
                    return node;
                }
            }
        }
        return null;
    }

    public void updateNodes(int x, int y1, int y2, int z, PathingGraph graph) {
        Set<BasePathingNode> nodeSet = this.getXZSet(x, z);
        if (nodeSet != null) {
            for (BasePathingNode node : nodeSet) {
                if (node.getCell().y >= y1 && node.getCell().y <= y2) {
                    graph.addFirstNode(node);
                }
            }
        }
    }

    private Set<BasePathingNode> getXZSet(int x, int z) {
        Map<Integer, Set<BasePathingNode>> zMap = this.baseNodes.get(x);
        return zMap != null ? zMap.get(z) : null;
    }
}
