package net.tangotek.tektopia.pathing;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Walks along the village pathing graph. Outside a village (or when the graph has no route) it uses vanilla pathing. */
public class VillagerNavigation extends GroundPathNavigation {
    private final VillagerPathFinder finder = new VillagerPathFinder();
    private boolean forceVanilla = false;

    /** Stuck handling turns this on to skip the village graph and use vanilla pathing for the next paths. */
    public void setForceVanilla(boolean on) {
        this.forceVanilla = on;
    }

    public VillagerNavigation(Mob mob, Level level) {
        super(mob, level);
        // Vanilla fallback paths treat closed wooden doors as walls unless this is on.
        this.nodeEvaluator.setCanOpenDoors(true);
        this.nodeEvaluator.setCanPassDoors(true);
        // Like vanilla villagers: paths may start in water so a swimming villager can find its way out.
        this.setCanFloat(true);
    }

    @Nullable
    @Override
    protected Path createPath(Set<BlockPos> targets, int regionOffset, boolean offsetUpward, int accuracy, float followRange) {
        if (!this.forceVanilla && this.mob instanceof EntityVillagerTek villager && !targets.isEmpty()) {
            Village village = villager.getVillage();
            if (village != null) {
                BlockPos best = null;
                double bestDist = Double.MAX_VALUE;
                for (BlockPos bp : targets) {
                    double d = bp.distSqr(this.mob.blockPosition());
                    if (d < bestDist) {
                        bestDist = d;
                        best = bp;
                    }
                }
                Path path = this.finder.findPath(village.getPathingGraph(), this.mob, best);
                if (path != null) {
                    return path;
                }
                // TODO: remove this fallback once the village goals only pick graph positions.
            }
        }
        return super.createPath(targets, regionOffset, offsetUpward, accuracy, followRange);
    }
}
