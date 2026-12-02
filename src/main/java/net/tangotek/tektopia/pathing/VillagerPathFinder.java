package net.tangotek.tektopia.pathing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.PriorityQueue;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;

/** Hierarchical A* over the village pathing graph (port of the original PathFinder). */
public class VillagerPathFinder {
    /** Safety cap so a disconnected target cannot freeze the server (the original had none). */
    private static final int MAX_CLOSED_NODES = 20000;

    private final PriorityQueue<PathStep> openSteps = new PriorityQueue<>(Comparator.comparingInt(PathStep::getTotalPathDistance));
    private final Set<PathingNode> closedNodes = new HashSet<>();

    @Nullable
    public Path findPath(PathingGraph graph, Mob mob, BlockPos target) {
        PathingNode endNode = graph.getBaseNode(target.getX(), target.getY(), target.getZ());
        if (endNode == null) {
            endNode = graph.getNodeYRange(target.getX(), target.getY() - 1, target.getY() + 1, target.getZ());
        }
        PathingNode startNode = this.getStart(graph, mob);
        if (startNode == null || endNode == null) {
            return null;
        }
        PathStep firstStep = null;
        int maxLevel = endNode.getTopParent().getCell().level;
        for (int level = maxLevel; level >= 0; level--) {
            PathingNode localStart = startNode.getParent(level);
            PathingNode localEnd = endNode.getParent(level);
            firstStep = this.findLevelPath(new PathStep(localStart, null, localEnd, firstStep), localEnd);
        }
        return this.finalizePath(firstStep, target);
    }

    private PathStep findLevelPath(PathStep startPoint, PathingNode endNode) {
        this.openSteps.clear();
        this.closedNodes.clear();
        this.openSteps.add(startPoint);
        while (true) {
            PathStep current = this.openSteps.poll();
            if (current == null || this.closedNodes.size() > MAX_CLOSED_NODES) {
                return null;
            }
            this.closedNodes.add(current.getNode());
            if (current.getNode() == endNode) {
                return current.reverseSteps();
            }
            for (PathingNode connectedNode : current.getNode().connections) {
                if (this.closedNodes.contains(connectedNode)) {
                    continue;
                }
                boolean isOpen = false;
                PathStep stepToAdd = null;
                Iterator<PathStep> itr = this.openSteps.iterator();
                while (itr.hasNext()) {
                    PathStep step = itr.next();
                    if (step.getNode().equals(connectedNode)) {
                        if (step.updateDistance(current)) {
                            itr.remove();
                            stepToAdd = step;
                        }
                        isOpen = true;
                        break;
                    }
                }
                if (!isOpen) {
                    if (current.getParentStep() == null) {
                        stepToAdd = new PathStep(connectedNode, current, endNode, null);
                    } else if (connectedNode.getParent() == current.getParentStep().getNode()) {
                        stepToAdd = new PathStep(connectedNode, current, endNode, current.getParentStep());
                    } else if (current.getParentStep().getNextStep() != null
                            && connectedNode.getParent() == current.getParentStep().getNextStep().getNode()) {
                        stepToAdd = new PathStep(connectedNode, current, endNode, current.getParentStep().getNextStep());
                    }
                }
                if (stepToAdd != null) {
                    this.openSteps.add(stepToAdd);
                }
            }
        }
    }

    @Nullable
    private Path finalizePath(PathStep firstStep, BlockPos target) {
        List<Node> list = new ArrayList<>();
        for (PathStep step = firstStep; step != null; step = step.getNextStep()) {
            PathingCell cell = step.getNode().getCell();
            list.add(new Node(cell.x, cell.y, cell.z));
        }
        return list.isEmpty() ? null : new Path(list, target, true);
    }

    @Nullable
    private PathingNode getStart(PathingGraph graph, Mob mob) {
        Level level = mob.level();
        AABB box = mob.getBoundingBox();
        int i;
        if (mob.isInWater()) {
            i = (int) box.minY;
            BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos(Mth.floor(mob.getX()), i, Mth.floor(mob.getZ()));
            while (level.getFluidState(mp).is(FluidTags.WATER) && mp.getY() < level.getMaxBuildHeight()) {
                mp.setY(mp.getY() + 1);
            }
            i = mp.getY();
        } else if (mob.onGround()) {
            i = Mth.floor(box.minY + 0.5);
        } else {
            BlockPos bp = mob.blockPosition();
            while ((level.getBlockState(bp).isAir() || level.getBlockState(bp).getCollisionShape(level, bp).isEmpty())
                    && bp.getY() > level.getMinBuildHeight()) {
                bp = bp.below();
            }
            i = bp.above().getY();
        }
        BlockPos here = mob.blockPosition();
        PathingNode node = graph.getBaseNode(here.getX(), i, here.getZ());
        if (node == null) {
            node = graph.getBaseNode(here.getX(), i + 1, here.getZ());
        }
        if (node == null) {
            BlockPos[] corners = {
                    BlockPos.containing(box.minX, i, box.minZ), BlockPos.containing(box.minX, i, box.maxZ),
                    BlockPos.containing(box.maxX, i, box.minZ), BlockPos.containing(box.maxX, i, box.maxZ)};
            for (BlockPos c : corners) {
                node = graph.getNodeYRange(c.getX(), c.getY() - 1, c.getY(), c.getZ());
                if (node != null) {
                    return node;
                }
            }
        }
        return node;
    }
}
