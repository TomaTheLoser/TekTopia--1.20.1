package net.tangotek.tektopia.entities.ai;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import net.tangotek.tektopia.VillageManager;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.pathing.BasePathingNode;
import net.tangotek.tektopia.pathing.VillagerNavigation;
import net.tangotek.tektopia.structures.VillageStructure;

/**
 * Base for goals that walk to a block along the village graph (port of EntityAIMoveToBlock).
 * Smarter than the original: a villager that stops making progress escalates through repath, another standing
 * spot, vanilla pathing (ignoring the village graph), a nudge back onto the graph, and only then gives up.
 */
public abstract class VillagerMoveToGoal extends Goal {
    /** Ticks between progress samples; two samples without movement count as stuck. */
    private static final int SAMPLE_TIME = 20;
    private static final int GIVE_UP_COOLDOWN = 100;
    protected final EntityVillagerTek villager;
    private BlockPos walkPos;
    protected BlockPos destinationPos;
    private int pathUpdateTick = 20;
    private boolean arrived = false;
    private boolean stuck = false;

    private int sampleTick = SAMPLE_TIME;
    private int stillSamples = 0;
    private int repathDelay = 0;
    private int stuckLevel = 0;
    private Vec3 samplePos = Vec3.ZERO;
    private Vec3 escalationPos = Vec3.ZERO;
    private final Set<BlockPos> failedWalk = new HashSet<>();
    private BlockPos blockedDest;
    private long blockedUntil;

    protected VillagerMoveToGoal(EntityVillagerTek villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    protected abstract BlockPos getDestinationBlock();

    protected abstract void updateMovementMode();

    protected void onArrival() {
    }

    @Override
    public boolean canUse() {
        if (this.villager.hasVillage() && this.canNavigate()) {
            this.destinationPos = this.getDestinationBlock();
            if (this.destinationPos != null) {
                if (this.destinationPos.equals(this.blockedDest) && this.villager.level().getGameTime() < this.blockedUntil) {
                    return false;
                }
                this.resetProgress();
                this.stuck = false;
                this.arrived = false;
                this.pathUpdateTick = 40;
                this.doMove();
                if (this.stuck) {
                    this.blockDestination();
                }
                return !this.stuck;
            }
        }
        return false;
    }

    private void resetProgress() {
        this.stuckLevel = 0;
        this.stillSamples = 0;
        this.sampleTick = SAMPLE_TIME;
        this.repathDelay = 0;
        this.samplePos = this.villager.position();
        this.escalationPos = this.samplePos;
        this.failedWalk.clear();
        this.setForceVanilla(false);
    }

    private void blockDestination() {
        this.blockedDest = this.destinationPos;
        this.blockedUntil = this.villager.level().getGameTime() + GIVE_UP_COOLDOWN;
    }

    private void setForceVanilla(boolean on) {
        if (this.villager.getNavigation() instanceof VillagerNavigation nav) {
            nav.setForceVanilla(on);
        }
    }

    protected boolean isNearWalkPos() {
        return this.walkPos != null && this.walkPos.distSqr(this.villager.blockPosition()) <= 1.0;
    }

    protected boolean isNearDestination(double range) {
        return this.destinationPos.distSqr(this.villager.blockPosition()) < range * range;
    }

    protected boolean canNavigate() {
        return this.villager.onGround() || this.villager.isInWater();
    }

    @Override
    public void start() {
        this.updateMovementMode();
    }

    @Override
    public boolean canContinueToUse() {
        return !this.arrived && !this.stuck;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        this.pathUpdateTick--;
        if (this.pathUpdateTick <= 0 && !this.arrived) {
            this.pathUpdateTick = 40;
            this.villager.updateMovement(this.arrived);
        }
        if (!this.arrived && this.isNearWalkPos()) {
            this.arrived = true;
            this.villager.getNavigation().stop();
            this.onArrival();
        }
        if (this.arrived) {
            return;
        }
        if (this.villager.getNavigation().isDone() && --this.repathDelay <= 0) {
            this.repathDelay = 5;
            this.doMove();
        }
        this.sampleProgress();
        if (this.stuck) {
            this.stuck = false;
            if (!this.resolveStuck()) {
                this.stuck = true;
                this.blockDestination();
                this.onStuck();
            }
        }
    }

    /** Standing still while not at the walk spot (path or no path) counts as stuck, so nothing can idle forever. */
    private void sampleProgress() {
        if (--this.sampleTick > 0) {
            return;
        }
        this.sampleTick = SAMPLE_TIME;
        Vec3 pos = this.villager.position();
        if (pos.distanceToSqr(this.samplePos) < 0.25) {
            if (++this.stillSamples >= 2) {
                this.stillSamples = 0;
                this.stuck = true;
            }
        } else {
            this.stillSamples = 0;
        }
        this.samplePos = pos;
        // Made it well clear of the trouble spot: the next problem starts from a clean slate.
        if (this.stuckLevel > 0 && pos.distanceToSqr(this.escalationPos) > 36.0) {
            this.stuckLevel = 0;
            this.failedWalk.clear();
            this.setForceVanilla(false);
        }
    }

    /** One escalation step per stuck event. Returns false when everything has been tried. */
    private boolean resolveStuck() {
        this.escalationPos = this.villager.position();
        if (this.attemptStuckFix()) {
            this.villager.getNavigation().stop();
            this.doMove();
            return true;
        }
        this.stuckLevel++;
        switch (this.stuckLevel) {
            case 1:
                break;
            case 2:
                if (this.walkPos != null) {
                    this.failedWalk.add(this.walkPos);
                }
                break;
            case 3:
                this.setForceVanilla(true);
                break;
            case 4:
                this.unstick();
                break;
            default:
                return false;
        }
        this.villager.getNavigation().stop();
        this.doMove();
        return true;
    }

    /** Jump, and if the villager is off the village graph, put it back on the nearest graph node. */
    private void unstick() {
        this.villager.getJumpControl().jump();
        if (this.villager.getVillage() == null) {
            return;
        }
        BasePathingNode node = this.villager.getVillage().getPathingGraph().getNearbyBaseNode(this.villager.position(), 7.0, 4.0, 7.0);
        if (node != null) {
            BlockPos bp = node.getBlockPos();
            if (bp.distSqr(this.villager.blockPosition()) > 2.0) {
                this.villager.teleportTo(bp.getX() + 0.5, bp.getY(), bp.getZ() + 0.5);
            }
        }
    }

    protected boolean attemptStuckFix() {
        return false;
    }

    protected void onStuck() {
        this.submitStuck();
        this.villager.getNavigation().stop();
    }

    protected void onPathFailed(BlockPos pos) {
        this.submitStuck();
        this.stuck = true;
    }

    private void submitStuck() {
        if (this.villager.level() instanceof ServerLevel sl) {
            VillageManager.get(sl).submitStuck(this.villager.blockPosition());
        }
    }

    public BlockPos getWalkPos() {
        return this.walkPos;
    }

    protected BlockPos findWalkPos() {
        BlockPos pos = this.destinationPos;
        BlockPos diff = this.villager.blockPosition().subtract(pos);
        Direction f = Direction.getNearest((float) diff.getX(), 0.0F, (float) diff.getZ());
        Direction cw = f.getClockWise();
        Direction ccw = f.getCounterClockWise();
        Direction op = f.getOpposite();
        BlockPos[] tests = {
                pos.relative(f), pos.relative(f).relative(cw), pos.relative(f).relative(ccw),
                pos.relative(cw), pos.relative(ccw),
                pos.relative(op), pos.relative(op).relative(cw), pos.relative(op).relative(ccw), pos};
        for (BlockPos test : tests) {
            if (this.isWalkable(test)) {
                return test;
            }
        }
        return null;
    }

    /** Any other walkable spot within two blocks of the destination that has not failed yet. */
    private BlockPos alternateWalkPos() {
        List<BlockPos> options = new ArrayList<>();
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos test = this.destinationPos.offset(dx, dy, dz);
                    if (!this.failedWalk.contains(test) && this.isWalkable(test)) {
                        options.add(test);
                    }
                }
            }
        }
        return options.isEmpty() ? null : options.get(this.villager.getRandom().nextInt(options.size()));
    }

    protected boolean isWalkable(BlockPos pos) {
        if (this.villager.getVillage() != null) {
            BasePathingNode node = this.villager.getVillage().getPathingGraph().getBaseNode(pos.getX(), pos.getY(), pos.getZ());
            return node != null && !VillageStructure.isWoodDoor(this.villager.level(), pos) && !VillageStructure.isGate(this.villager.level(), pos);
        }
        return false;
    }

    private boolean tryMove(BlockPos pos) {
        return this.villager.getNavigation().moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, this.villager.getAIMoveSpeed());
    }

    /** In water: swim to the nearest village graph node (the shore) first, then carry on normally. */
    private boolean leaveWater() {
        BlockPos c = this.villager.blockPosition();
        var graph = this.villager.getVillage().getPathingGraph();
        int[] dys = {0, 1, -1, 2, -2};
        for (int r = 1; r <= 12; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    for (int dy : dys) {
                        BasePathingNode node = graph.getBaseNode(c.getX() + dx, c.getY() + dy, c.getZ() + dz);
                        if (node != null) {
                            BlockPos shore = node.getBlockPos();
                            if (this.tryMove(shore)) {
                                this.walkPos = shore;
                                return true;
                            }
                            return false;
                        }
                    }
                }
            }
        }
        return false;
    }

    protected void doMove() {
        this.arrived = false;
        if (this.villager.isInWater() && this.villager.getVillage() != null && this.leaveWater()) {
            return;
        }
        this.walkPos = this.findWalkPos();
        if (this.walkPos != null && this.failedWalk.contains(this.walkPos)) {
            this.walkPos = this.alternateWalkPos();
        }
        if (this.walkPos == null) {
            this.stuck = true;
        } else if (!this.isNearWalkPos() && this.canNavigate()) {
            if (!this.tryMove(this.walkPos)) {
                // No route to this spot: try other spots next to the destination before declaring failure.
                this.failedWalk.add(this.walkPos);
                BlockPos alt = this.alternateWalkPos();
                if (alt != null && this.tryMove(alt)) {
                    this.walkPos = alt;
                } else {
                    this.onPathFailed(this.walkPos);
                    return;
                }
            }
            this.villager.getLookControl().setLookAt(this.walkPos.getX() + 0.5, this.walkPos.getY(), this.walkPos.getZ() + 0.5);
        }
    }

    protected boolean hasArrived() {
        return this.arrived;
    }

    protected void setArrived() {
        this.arrived = true;
    }

    @Override
    public void stop() {
        this.arrived = false;
        this.setForceVanilla(false);
        this.villager.resetMovement();
    }
}
