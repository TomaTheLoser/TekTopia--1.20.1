package net.tangotek.tektopia.pathing;

public class PathStep {
    private final PathingNode node;
    private final PathStep parentStep;
    private int totalPathDistance;
    private int distanceToHere = 0;
    private final int heuristic;
    private PathStep previous;
    private PathStep nextStep = null;

    public PathStep(PathingNode node, PathStep neighbor, PathingNode target, PathStep parentStep) {
        this.node = node;
        this.heuristic = calcHeuristic(target, node);
        this.previous = neighbor;
        this.parentStep = parentStep;
        if (neighbor != null) {
            this.distanceToHere = this.neighborAdjacent(neighbor);
        }
        this.totalPathDistance = this.distanceToHere + this.heuristic;
    }

    private static int calcHeuristic(PathingNode target, PathingNode here) {
        double dx = Math.abs(target.getCell().x - here.getCell().x);
        double dy = Math.abs(target.getCell().y - here.getCell().y);
        double dz = Math.abs(target.getCell().z - here.getCell().z);
        return (int) Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    public PathStep getParentStep() {
        return this.parentStep;
    }

    public PathingNode getNode() {
        return this.node;
    }

    public PathStep getNextStep() {
        return this.nextStep;
    }

    private int neighborAdjacent(PathStep neighbor) {
        int newDist = neighbor.distanceToHere + 1;
        if (neighbor.node.getCell().y != this.node.getCell().y) {
            newDist += 8;
        }
        return newDist;
    }

    public boolean updateDistance(PathStep neighbor) {
        int newDist = this.neighborAdjacent(neighbor);
        if (newDist < this.distanceToHere) {
            this.distanceToHere = newDist;
            this.totalPathDistance = this.distanceToHere + this.heuristic;
            this.previous = neighbor;
            return true;
        }
        return false;
    }

    public PathStep reverseSteps() {
        PathStep step = this;
        while (step.previous != null) {
            step.previous.nextStep = step;
            step = step.previous;
        }
        return step;
    }

    public int getTotalPathDistance() {
        return this.totalPathDistance;
    }
}
