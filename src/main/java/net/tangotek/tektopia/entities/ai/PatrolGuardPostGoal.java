package net.tangotek.tektopia.entities.ai;

import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureGuardPost;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Walks to the guard post that was visited longest ago (port of EntityAIPatrolGuardPost). */
public class PatrolGuardPostGoal extends PatrolPointGoal {
    private VillageStructureGuardPost guardPost;

    public PatrolGuardPostGoal(EntityVillagerTek v, Predicate<EntityVillagerTek> shouldPred, int distanceFromPoint) {
        super(v, shouldPred, distanceFromPoint);
    }

    @Override
    public boolean canUse() {
        return this.villager.isAIFilterEnabled("patrol_guard_post") && super.canUse();
    }

    @Override
    protected BlockPos getPatrolPoint() {
        List<VillageStructure> posts = this.villager.getVillage().getStructures(VillageStructureType.GUARD_POST);
        Collections.shuffle(posts);
        long minVisitTime = 400L;
        VillageStructureGuardPost result = null;
        for (VillageStructure s : posts) {
            if (s instanceof VillageStructureGuardPost post && post.getDoor() != null && !post.isSpecialBlockOccupied(post.getDoor())) {
                long timeSince = post.getTimeSinceVisit();
                if (timeSince > minVisitTime) {
                    minVisitTime = timeSince;
                    result = post;
                } else if (post == this.guardPost) {
                    result = post;
                }
            }
        }
        this.guardPost = result;
        return this.guardPost != null ? this.guardPost.getDoor() : null;
    }

    @Override
    public void start() {
        super.start();
        this.villager.throttledSadness(-1);
        if (this.guardPost != null) {
            this.guardPost.occupySpecialBlock(this.guardPost.getDoor());
        }
    }

    @Override
    public void stop() {
        if (this.guardPost != null) {
            this.guardPost.vacateSpecialBlock(this.guardPost.getDoor());
        }
        super.stop();
    }
}
