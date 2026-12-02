package net.tangotek.tektopia.structures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.ListIterator;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.tickjob.TickJob;

/** House with beds; each bed holds one resident (port of VillageStructureHome). */
public class VillageStructureHome extends VillageStructure {
    /** Special-block key for every bed colour (the original used the single bed block). */
    public static final Block BED_KEY = Blocks.RED_BED;

    private final List<EntityVillagerTek> residents = new ArrayList<>();
    private final int maxBeds;

    protected VillageStructureHome(Level world, Village v, ItemFrame itemFrame, VillageStructureType structureType, String name, int maxBeds) {
        super(world, v, itemFrame, structureType, name);
        this.maxBeds = maxBeds;
    }

    @Override
    protected void setupServerJobs() {
        this.addJob(new TickJob(40, 40, true, this::evictResidents));
        super.setupServerJobs();
    }

    public List<EntityVillagerTek> getResidents() {
        return Collections.unmodifiableList(this.residents);
    }

    @Override
    public void onDestroy() {
        for (EntityVillagerTek resident : this.residents) {
            resident.clearHome();
        }
        for (BlockPos bed : new ArrayList<>(this.getSpecialBlocks(BED_KEY))) {
            this.setBedColor(bed, Blocks.RED_BED);
        }
        super.onDestroy();
    }

    public static boolean isBed(Level w, BlockPos bp) {
        return w.hasChunkAt(bp) && w.getBlockState(bp).getBlock() instanceof BedBlock;
    }

    public static boolean isBedFoot(Level w, BlockPos bp) {
        if (!isBed(w, bp)) {
            return false;
        }
        return w.getBlockState(bp).getValue(BedBlock.PART) == BedPart.FOOT && w.isEmptyBlock(bp.above());
    }

    public boolean isBedFoot(BlockPos bp) {
        return isBedFoot(this.world, bp);
    }

    @Override
    protected void scanSpecialBlock(BlockPos pos, Block block) {
        if (this.isBedFoot(pos)) {
            if (this.getSpecialBlocks(BED_KEY).size() < this.maxBeds) {
                this.addSpecialBlock(BED_KEY, pos);
                boolean claimed = false;
                for (EntityVillagerTek resident : this.residents) {
                    if (pos.equals(resident.getBedPos())) {
                        claimed = true;
                    }
                }
                // original: green = taken, yellow = free, red = too many beds
                this.setBedColor(pos, claimed ? Blocks.GREEN_BED : Blocks.YELLOW_BED);
            } else {
                this.setBedColor(pos, Blocks.RED_BED);
            }
        }
        super.scanSpecialBlock(pos, block);
    }

    /** 1.20 beds are one block per colour: swap foot + head to the colour block, keeping facing/part/occupied. */
    private void setBedColor(BlockPos footPos, Block colour) {
        if (!this.world.hasChunkAt(footPos)) {
            return;
        }
        BlockState foot = this.world.getBlockState(footPos);
        if (!(foot.getBlock() instanceof BedBlock) || foot.getBlock() == colour || foot.getValue(BedBlock.PART) != BedPart.FOOT) {
            return;
        }
        BlockPos headPos = footPos.relative(foot.getValue(BedBlock.FACING));
        BlockState head = this.world.getBlockState(headPos);
        if (!(head.getBlock() instanceof BedBlock)) {
            return;
        }
        // flags 2|16: send to clients, no shape updates (a half-swapped bed would otherwise break itself)
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        this.world.setBlock(footPos, copyBed(colour, foot), flags);
        this.world.setBlock(headPos, copyBed(colour, head), flags);
    }

    private static BlockState copyBed(Block colour, BlockState from) {
        return colour.defaultBlockState()
                .setValue(BedBlock.FACING, from.getValue(BedBlock.FACING))
                .setValue(BedBlock.PART, from.getValue(BedBlock.PART))
                .setValue(BedBlock.OCCUPIED, from.getValue(BedBlock.OCCUPIED));
    }

    public boolean canSleepAt(BlockPos pos) {
        for (EntityVillagerTek resident : this.residents) {
            BlockPos bed = resident.getBedPos();
            if (resident.isSleeping() && bed != null) {
                if (bed.equals(pos)) {
                    return false;
                }
                BlockState state = this.world.getBlockState(bed);
                if (state.getBlock() instanceof BedBlock && bed.relative(state.getValue(BedBlock.FACING)).equals(pos)) {
                    return false;
                }
            }
        }
        return true;
    }

    public boolean canVillagerSleep(EntityVillagerTek villager) {
        return true;
    }

    public void addResident(EntityVillagerTek villager) {
        if (!this.isFull() && !this.residents.contains(villager)) {
            List<BlockPos> beds = new ArrayList<>(this.getSpecialBlocks(BED_KEY));
            for (EntityVillagerTek resident : this.residents) {
                beds.removeIf(b -> b.equals(resident.getBedPos()));
            }
            // Also skip beds held by any villager nearby (this structure may have been rebuilt with an empty resident list).
            for (EntityVillagerTek other : this.world.getEntitiesOfClass(EntityVillagerTek.class, this.getAABB().inflate(48.0, 24.0, 48.0))) {
                if (other != villager && other.getBedPos() != null) {
                    beds.removeIf(b -> b.equals(other.getBedPos()));
                }
            }
            if (!beds.isEmpty()) {
                villager.setHome(beds.get(0), this.framePos);
                this.residents.add(villager);
                this.setBedColor(beds.get(0), Blocks.GREEN_BED);
            }
        }
    }

    /** Re-registers a villager that already holds a bed here (after this structure was rebuilt). */
    public void claimResident(EntityVillagerTek villager) {
        if (villager.getBedPos() != null && !this.residents.contains(villager)) {
            this.residents.add(villager);
            this.setBedColor(villager.getBedPos(), Blocks.GREEN_BED);
        }
    }

    public void removeResident(EntityVillagerTek villager) {
        this.residents.remove(villager);
    }

    public void evictResidents() {
        ListIterator<EntityVillagerTek> itr = this.residents.listIterator();
        while (itr.hasNext()) {
            EntityVillagerTek resident = itr.next();
            if (!resident.isAlive()) {
                itr.remove();
            } else if (resident.getBedPos() == null || !this.isBedFoot(resident.getBedPos())) {
                resident.clearHome();
                itr.remove();
            }
        }
    }

    public int getMaxResidents() {
        return this.getSpecialBlocks(BED_KEY).size();
    }

    public int getCurResidents() {
        return this.residents.size();
    }

    public boolean isFull() {
        return this.getCurResidents() >= this.getMaxResidents();
    }

    @Override
    protected boolean shouldVillagerSit(EntityVillagerTek villager) {
        return this.world.getRandom().nextInt(2) == 0;
    }

    @Override
    public int getSitTime(EntityVillagerTek villager) {
        return 100 + villager.getRandom().nextInt(300);
    }
}
