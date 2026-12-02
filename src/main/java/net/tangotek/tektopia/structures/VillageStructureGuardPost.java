package net.tangotek.tektopia.structures;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.tangotek.tektopia.Village;

/** A single item frame on a spot guards walk to and stand around (port of VillageStructureGuardPost). */
public class VillageStructureGuardPost extends VillageStructure {
    protected long lastVisited = 0L;

    protected VillageStructureGuardPost(Level world, Village v, ItemFrame itemFrame) {
        super(world, v, itemFrame, VillageStructureType.GUARD_POST, "Guard Post");
    }

    @Override
    protected void doFloorScan() {
        super.doFloorScan();
        this.safeSpot = this.door;
    }

    @Override
    public boolean vacateSpecialBlock(BlockPos bp) {
        this.lastVisited = this.world.getGameTime();
        return super.vacateSpecialBlock(bp);
    }

    public long getTimeSinceVisit() {
        return this.world.getGameTime() - this.lastVisited;
    }

    @Override
    protected void scanFloor(BlockPos pos) {
    }

    /** The post's "door" is the nearest village-graph block at or below the frame. */
    @Override
    protected BlockPos findDoor() {
        BlockPos testPos = this.framePos;
        int max = 10;
        while (!this.village.getPathingGraph().isInGraph(testPos) && max > 0) {
            testPos = testPos.below();
            max--;
        }
        return max > 0 ? testPos : null;
    }

    @Override
    public boolean validate() {
        this.isValid = true;
        if (this.door == null) {
            this.isValid = false;
        } else if (this.world.isLoaded(this.door)) {
            Entity e = this.world.getEntity(this.signEntityId);
            if (!(e instanceof ItemFrame itemFrame)) {
                this.debugOut("Village struct frame is missing or wrong type | " + this.getFramePos());
                this.isValid = false;
            } else if (!itemFrame.getPos().equals(this.framePos)) {
                this.debugOut("Village struct center has moved " + this.getFramePos());
                this.isValid = false;
            } else if (!this.type.isItemEqual(itemFrame.getItem())) {
                this.debugOut("Village struct frame item has changed " + this.getFramePos());
                this.isValid = false;
            }
        }
        return this.isValid;
    }
}
