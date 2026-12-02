package net.tangotek.tektopia.pathing;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public class PathingNode {
    protected final PathingCell cell;
    protected PathingNode parent = null;
    protected boolean queued = false;
    protected boolean destroyed = false;
    public Set<PathingNode> connections = new HashSet<>();
    public Set<PathingNode> children = new HashSet<>();

    public PathingNode(PathingCell cell) {
        this.cell = cell;
    }

    public PathingCell getCell() {
        return this.cell;
    }

    public BlockPos getBlockPos() {
        return this.getCell().getBlockPos();
    }

    public void process(Level level, PathingCellMap cellMap, PathingGraph graph) {
        this.queued = false;
        this.updateConnections(level, cellMap, graph);
    }

    public int updateConnections(Level level, PathingCellMap cellMap, PathingGraph graph) {
        Set<PathingNode> lastConnections = new HashSet<>(this.connections);
        for (PathingNode child : this.children) {
            for (PathingNode childConnection : child.connections) {
                if (childConnection.parent != null && childConnection.parent != this) {
                    lastConnections.remove(childConnection.parent);
                    if (this.connections.contains(childConnection.parent)) {
                        this.checkParentLink(childConnection.parent);
                    } else {
                        connectNodes(this, childConnection.parent, graph);
                    }
                }
            }
        }
        for (PathingNode toBreak : lastConnections) {
            this.breakConnection(toBreak, graph);
        }
        if (this.parent == null && this.cell.level < 4) {
            this.parent = new PathingNode(this.getCell().up());
            this.parent.addChild(this);
            graph.addLastNode(this.parent);
        }
        return this.connections.size();
    }

    public void queue() {
        this.queued = true;
    }

    public boolean isQueued() {
        return this.queued;
    }

    public PathingNode getConnection(int x, int z) {
        for (PathingNode node : this.connections) {
            if (node.getCell().x == this.cell.x + x && node.getCell().z == this.cell.z + z) {
                return node;
            }
        }
        return null;
    }

    public boolean isConnected(PathingNode node) {
        return this.connections.contains(node);
    }

    protected static void connectNodes(PathingNode node1, PathingNode node2, PathingGraph graph) {
        node1.connections.add(node2);
        node1.checkParentLink(node2);
        node2.connections.add(node1);
        node2.checkParentLink(node1);
        if (node1.parent != node2.parent) {
            if (node1.parent != null && node1.connections.size() > 0) {
                graph.addLastNode(node1.parent);
            }
            if (node2.parent != null && node2.connections.size() > 0) {
                graph.addLastNode(node2.parent);
            }
        }
    }

    protected void breakConnection(PathingNode node2, PathingGraph graph) {
        this.connections.remove(node2);
        node2.connections.remove(this);
        if (this.parent != node2.parent && node2.parent != null) {
            graph.addLastNode(node2.parent);
        }
    }

    protected void checkParentLink(PathingNode node) {
        if (this.parent == null && node.parent != null && node.parent.cell.equals(this.cell.up())) {
            node.parent.addChild(this);
        }
    }

    protected void removeChild(PathingNode child) {
        child.parent = null;
        this.children.remove(child);
    }

    protected void addChild(PathingNode child) {
        child.parent = this;
        this.children.add(child);
    }

    public PathingNode getParent() {
        return this.parent;
    }

    public PathingNode getParent(int levels) {
        PathingNode p = this;
        while (p.parent != null && levels > 0) {
            p = p.parent;
            levels--;
        }
        return p;
    }

    public PathingNode getTopParent() {
        PathingNode p = this;
        while (p.parent != null) {
            p = p.parent;
        }
        return p;
    }

    public boolean isDestroyed() {
        return this.destroyed;
    }

    public void destroy(PathingGraph graph) {
        this.destroyed = true;
        new HashSet<>(this.connections).forEach(c -> this.breakConnection(c, graph));
        if (this.parent != null) {
            PathingNode par = this.parent;
            this.parent.removeChild(this);
            if (par.children.size() <= 0) {
                par.destroy(graph);
            }
        }
    }

    @Override
    public String toString() {
        return this.cell.toString();
    }
}
