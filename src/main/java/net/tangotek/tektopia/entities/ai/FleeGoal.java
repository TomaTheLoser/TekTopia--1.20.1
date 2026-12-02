package net.tangotek.tektopia.entities.ai;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.VillagerRole;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.pathing.BasePathingNode;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureHome;

/** Runs away from whatever {@link EntityVillagerTek#isFleeFrom} says is a threat (port of EntityAIFleeEntity). */
public class FleeGoal extends VillagerMoveToGoal {
    private final float avoidDistance;
    private Entity fleeEntity;
    private BlockPos fleePos;

    public FleeGoal(EntityVillagerTek villager, float avoidDistance) {
        super(villager);
        this.avoidDistance = avoidDistance;
    }

    @Override
    public boolean canUse() {
        if (!this.villager.isAITick() || !this.villager.hasVillage()) {
            return false;
        }
        List<Entity> threats = this.villager.level().getEntities(this.villager,
                this.villager.getBoundingBox().inflate(this.avoidDistance, 8.0, this.avoidDistance),
                e -> e.isAlive() && this.villager.getSensing().hasLineOfSight(e) && this.villager.isFleeFrom(e));
        if (threats.isEmpty()) {
            return false;
        }
        this.fleeEntity = threats.get(0);
        VillageStructureHome home = this.villager.getHome();
        if (home != null && home.isBlockInside(this.villager.blockPosition()) && VillageStructure.isWoodDoor(this.villager.level(), home.getDoor())
                && !home.isBlockInside(this.fleeEntity.blockPosition())) {
            return false;
        }
        this.fleePos = this.findPosAwayFrom(this.fleeEntity);
        return this.fleePos != null && super.canUse();
    }

    private BlockPos findPosAwayFrom(Entity threat) {
        Vec3 me = this.villager.position();
        Vec3 enemy = threat.position();
        BlockPos bed = this.villager.getBedPos();
        Vec3 delta;
        if (bed != null) {
            if (this.villager.blockPosition().distSqr(bed) < 256.0) {
                return bed;
            }
            delta = Vec3.atCenterOf(bed).subtract(me);
        } else if (this.villager.blockPosition().distSqr(this.villager.getVillage().getOrigin()) < 1600.0) {
            delta = me.subtract(enemy);
        } else {
            delta = me.subtract(Vec3.atCenterOf(this.villager.getVillage().getOrigin()));
        }
        Vec3 norm = delta.normalize();
        Vec3 dir = new Vec3(norm.x, 0.0, norm.z);
        if (this.villager.getVillage().getAABB().contains(me) && me.add(dir).distanceToSqr(enemy) < me.distanceToSqr(enemy)) {
            dir = dir.yRot((float) Math.toRadians(60.0));
            if (me.add(dir).distanceToSqr(enemy) < me.distanceToSqr(enemy)) {
                dir = dir.yRot((float) Math.toRadians(-120.0));
            }
        }
        Vec3 far = me.add(dir.scale(16.0));
        BlockPos farBlock = BlockPos.containing(far);
        for (int i = 0; i < 20; i++) {
            int r = i + 3;
            BlockPos test = farBlock.offset(this.villager.getRandom().nextInt(r * 2) - r, 0, this.villager.getRandom().nextInt(r * 2) - r);
            BasePathingNode node = this.villager.getVillage().getPathingGraph().getNodeYRange(test.getX(), test.getY() - 5, test.getY() + 5, test.getZ());
            if (node != null) {
                return node.getBlockPos();
            }
        }
        return null;
    }

    /** Also runs from a chair or a bed. */
    @Override
    protected boolean canNavigate() {
        return this.villager.onGround() || this.villager.isSitting() || this.villager.isSleeping();
    }

    @Override
    protected BlockPos getDestinationBlock() {
        return this.fleePos;
    }

    @Override
    public void start() {
        if (!(this.fleeEntity instanceof EntityVillagerTek)) {
            if (!this.villager.isRole(VillagerRole.DEFENDER)) {
                this.villager.modifyHappy(-2);
            }
            if (this.villager.getRandom().nextInt(2) == 0) {
                this.villager.playSound(ModSoundEvents.villagerAfraid.get(), 1.0F, 1.0F);
            }
        }
        super.start();
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(EntityVillagerTek.MovementMode.RUN);
    }

    @Override
    public void stop() {
        this.fleeEntity = null;
        super.stop();
    }
}
