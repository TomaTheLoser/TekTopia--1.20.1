package net.tangotek.tektopia.structures;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.tangotek.tektopia.ModBlocks;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.pathing.BasePathingNode;
import net.tangotek.tektopia.tickjob.TickJob;
import net.tangotek.tektopia.tickjob.TickJobQueue;

public abstract class VillageStructure {
    protected BlockPos door;
    protected BlockPos framePos;
    protected Direction signFacing;
    protected Village village;
    protected final int signEntityId;
    public final VillageStructureType type;
    protected final Level world;
    protected List<BlockPos> floorTiles = new ArrayList<>();
    protected int ceilingHeightSum = 0;
    protected boolean isValid = true;
    protected AABB aabb;
    protected Map<Block, List<BlockPos>> specialBlocks = new HashMap<>();
    protected static int MAX_FLOOR = 500;
    private static int MIN_FLOOR = 4;
    protected boolean specialAdded = false;
    protected TickJobQueue jobs = new TickJobQueue();
    protected BlockPos safeSpot = null;
    private final Set<BlockPos> occupiedSpecials = new HashSet<>();

    protected VillageStructure(Level world, Village v, ItemFrame itemFrame, VillageStructureType t, String name) {
        this.type = t;
        this.world = world;
        this.village = v;
        this.framePos = itemFrame.getPos();
        this.signFacing = itemFrame.getDirection();
        this.signEntityId = itemFrame.getId();
    }

    public void setup() {
        this.door = this.findDoor();
        if (this.door != null) {
            this.doFloorScan();
        }
        this.setupServerJobs();
        this.validate();
    }

    public Village getVillage() {
        return this.village;
    }

    public int getMaxAllowed() {
        return 0;
    }

    public void addJob(TickJob job) {
        if (this.world.isClientSide) {
            throw new IllegalStateException("Cannot add tick jobs on client");
        }
        this.jobs.addJob(job);
    }

    protected void setupServerJobs() {
        this.addJob(new TickJob(50, 100, true, () -> this.validate()));
        this.addJob(new TickJob(180, 120, true, () -> {
            if (this.isValid) {
                this.doFloorScan();
            }
        }));
    }

    public void update() {
        this.jobs.tick();
    }

    protected void onFloorScanStart() {
    }

    protected void onFloorScanEnd() {
    }

    public BlockPos getDoorOutside() {
        return this.getDoorOutside(1);
    }

    public BlockPos getDoorOutside(int dist) {
        return this.door.relative(this.signFacing, dist);
    }

    public BlockPos getDoorInside() {
        return this.door.relative(this.signFacing, -1);
    }

    protected void doFloorScan() {
        this.specialBlocks.clear();
        this.safeSpot = null;
        this.aabb = new AABB(this.door, this.door.above(2));
        this.floorTiles.clear();
        this.ceilingHeightSum = 0;
        this.onFloorScanStart();
        this.scanFloor(this.getDoorInside());
        if (this.safeSpot == null) {
            this.safeSpot = this.getDoorInside();
        }
        this.onFloorScanEnd();
    }

    protected void scanFloor(BlockPos pos) {
        if (this.floorTiles.size() <= MAX_FLOOR && !this.floorTiles.contains(pos)) {
            int height = this.scanRoomHeight(pos);
            if (height >= 2 && !BasePathingNode.isPassable(this.world, pos.below())) {
                this.ceilingHeightSum += height;
                this.floorTiles.add(pos);
                this.aabb = this.aabb.minmax(new AABB(pos));
                this.scanFloor(pos.west());
                this.scanFloor(pos.north());
                this.scanFloor(pos.east());
                this.scanFloor(pos.south());
                if (this.safeSpot == null
                        && !this.world.getBlockCollisions(null, new AABB(
                                (double) (pos.getX() - 1), (double) pos.getY(), (double) (pos.getZ() - 1),
                                (double) (pos.getX() + 1), (double) (pos.getY() + 1), (double) (pos.getZ() + 1))).iterator().hasNext()) {
                    this.safeSpot = pos;
                }
            }
        }
    }

    protected int scanRoomHeight(BlockPos pos) {
        for (int i = 0; i < 30; i++) {
            BlockPos p = pos.above(i);
            Block b = this.world.getBlockState(p).getBlock();
            this.specialAdded = false;
            if (i == 0) {
                this.scanSpecialBlock(p, b);
            }
            if (!this.specialAdded && (!BasePathingNode.isPassable(this.world, p) || isWoodDoor(this.world, pos) || isGate(this.world, pos))) {
                return i;
            }
        }
        return 0;
    }

    public BlockPos getSafeSpot() {
        return this.safeSpot;
    }

    protected void scanSpecialBlock(BlockPos pos, Block block) {
        if (block == ModBlocks.CHAIR.get()) {
            this.addSpecialBlock(block, pos);
        }
    }

    protected void addSpecialBlock(Block block, BlockPos bp) {
        List<BlockPos> list = this.specialBlocks.get(block);
        if (list == null) {
            list = new ArrayList<>();
            this.specialBlocks.put(block, list);
        }
        this.specialAdded = true;
        if (!list.contains(bp)) {
            list.add(bp);
        }
    }

    public BlockPos getUnoccupiedSpecialBlock(Block block) {
        List<BlockPos> list = this.specialBlocks.get(block);
        if (list != null) {
            Collections.shuffle(list);
            return list.stream().filter(b -> !this.isSpecialBlockOccupied(b)).findAny().orElse(null);
        }
        return null;
    }

    public List<BlockPos> getSpecialBlocks(Block block) {
        List<BlockPos> list = this.specialBlocks.get(block);
        return list != null && !list.isEmpty() ? list : new ArrayList<>();
    }

    public boolean vacateSpecialBlock(BlockPos bp) {
        return this.occupiedSpecials.remove(bp);
    }

    public boolean occupySpecialBlock(BlockPos bp) {
        return this.occupiedSpecials.add(bp);
    }

    public boolean isSpecialBlockOccupied(BlockPos bp) {
        return this.occupiedSpecials.contains(bp);
    }

    protected boolean shouldVillagerSit(EntityVillagerTek villager) {
        return false;
    }

    public BlockPos tryVillagerSit(EntityVillagerTek villager) {
        BlockPos result = null;
        if (this.shouldVillagerSit(villager)) {
            List<BlockPos> chairs = this.getSpecialBlocks(ModBlocks.CHAIR.get());
            if (!chairs.isEmpty()) {
                Collections.shuffle(chairs);
                List<BlockPos> available = chairs.stream().filter(c -> !this.isSpecialBlockOccupied(c)).toList();
                if (villager.getRandom().nextInt(3) == 0) {
                    result = available.stream().findAny().orElse(null);
                } else {
                    BlockPos takenChair = chairs.stream().filter(c -> this.isSpecialBlockOccupied(c)).findAny().orElse(null);
                    if (takenChair == null) {
                        result = available.stream().findAny().orElse(null);
                    } else {
                        result = available.stream().min(Comparator.comparing(bp -> bp.distSqr(takenChair))).orElse(null);
                    }
                }
            }
        }
        if (result != null) {
            this.occupySpecialBlock(result);
        }
        return result;
    }

    public boolean isStructureOverlapped(VillageStructure other) {
        return this.getAABB().intersects(other.getAABB()) && this.floorTiles.stream().anyMatch(f -> other.floorTiles.contains(f));
    }

    public int getSitTime(EntityVillagerTek villager) {
        return 0;
    }

    protected BlockPos findDoor() {
        BlockPos dp = this.framePos.relative(this.signFacing, -1).relative(this.signFacing.getClockWise(), 1);
        if (!isWoodDoor(this.world, dp)) {
            dp = this.framePos.relative(this.signFacing, -1).relative(this.signFacing.getClockWise(), -1);
            if (!isWoodDoor(this.world, dp)) {
                dp = this.framePos.relative(this.signFacing, -1).below(2);
                if (!isWoodDoor(this.world, dp)) {
                    dp = null;
                }
            }
        }
        if (dp != null && isWoodDoor(this.world, dp.below())) {
            dp = dp.below();
        }
        return dp;
    }

    public static boolean isWoodDoor(Level world, BlockPos pos) {
        if (pos == null) {
            return false;
        }
        BlockState state = world.getBlockState(pos);
        return state.getBlock() instanceof DoorBlock && state.is(BlockTags.WOODEN_DOORS);
    }

    public static boolean isGate(Level world, BlockPos pos) {
        if (pos == null) {
            return false;
        }
        return world.getBlockState(pos).getBlock() instanceof FenceGateBlock;
    }

    public boolean isBlockInside(BlockPos pos) {
        if (this.aabb.contains(new Vec3((double) pos.getX() + 0.5, (double) pos.getY() + 0.5, (double) pos.getZ() + 0.5))) {
            for (BlockPos p : this.floorTiles) {
                if (p.equals(pos)) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean isBlockNear(BlockPos pos, double dist) {
        if (this.aabb.inflate(dist, dist, dist).contains(new Vec3((double) pos.getX() + 0.5, (double) pos.getY() + 0.5, (double) pos.getZ() + 0.5))) {
            double distSq = dist * dist;
            for (BlockPos p : this.floorTiles) {
                if (p.distSqr(pos) < distSq) {
                    return true;
                }
            }
        }
        return false;
    }

    public List<Player> getPlayersInside() {
        return this.world.players().stream().filter(p -> this.aabb.contains(p.position())).map(p -> (Player) p).toList();
    }

    public BlockPos getRandomFloorTile() {
        if (this.floorTiles.isEmpty()) {
            return null;
        }
        int index = this.world.random.nextInt(this.floorTiles.size());
        BlockPos bp = this.floorTiles.get(index);
        return BasePathingNode.isPassable(this.world, bp) ? bp : null;
    }

    public AABB getAABB() {
        return this.aabb;
    }

    public BlockPos getDoor() {
        return this.door;
    }

    public BlockPos getFramePos() {
        return this.framePos;
    }

    public void onDestroy() {
    }

    public float getCrowdedFactor() {
        int floorCount = this.floorTiles.size();
        float avgCeiling = (float) this.ceilingHeightSum / (float) floorCount;
        float modifier = 1.0F;
        if (this.type.tilesPerVillager > 0) {
            int villagersInside = this.getEntitiesInside(EntityVillagerTek.class).size();
            int densityRatio = floorCount / villagersInside;
            if (densityRatio < this.type.tilesPerVillager) {
                float compare = (float) densityRatio / (float) this.type.tilesPerVillager;
                modifier *= (compare - 0.5F) * 2.0F;
            }
        }
        if ((double) avgCeiling < 2.5) {
            modifier *= 0.5F;
        }
        return 1.0F - modifier;
    }

    public ItemFrame getItemFrame() {
        Entity e = this.world.getEntity(this.signEntityId);
        return e instanceof ItemFrame ? (ItemFrame) e : null;
    }

    // TODO: getData() (village data capability on the frame item) comes with the town data step.

    public <T extends Entity> List<T> getEntitiesInside(Class<T> clazz) {
        List<T> entList = new ArrayList<>(this.world.getEntitiesOfClass(clazz, this.getAABB().inflate(0.5, 3.0, 0.5)));
        ListIterator<T> itr = entList.listIterator();
        while (itr.hasNext()) {
            T ent = itr.next();
            if (!this.isBlockNear(ent.blockPosition(), 2.0)) {
                itr.remove();
            }
        }
        return entList;
    }

    public void debugOut(String text) {
        if (this.village != null) {
            this.village.debugOut("[" + this.type.name() + "] " + text);
        } else {
            System.out.println("[No Village] " + text);
        }
    }

    public boolean isValid() {
        return this.isValid;
    }

    public boolean validate() {
        this.isValid = true;
        if (this.door == null) {
            this.isValid = false;
        } else if (this.world.isLoaded(this.door)) {
            if (!isWoodDoor(this.world, this.door) && !isGate(this.world, this.door)) {
                this.debugOut("Village struct is missing its door " + this.getFramePos());
                this.isValid = false;
            }
            if (this.isValid && this.floorTiles.size() > MAX_FLOOR) {
                this.debugOut("Village struct has too many floor tiles " + this.getFramePos());
                this.isValid = false;
            }
            Entity e = this.world.getEntity(this.signEntityId);
            if (this.isValid && !(e instanceof ItemFrame)) {
                this.debugOut("Village struct frame is missing or wrong type | " + this.getFramePos());
                this.isValid = false;
            }
            if (this.isValid) {
                ItemFrame itemFrame = (ItemFrame) e;
                if (!itemFrame.getPos().equals(this.framePos)) {
                    this.debugOut("Village struct center has moved " + this.getFramePos());
                    this.isValid = false;
                } else if (!this.type.isItemEqual(itemFrame.getItem())) {
                    this.debugOut("Village struct frame item has changed " + this.getFramePos());
                    this.isValid = false;
                }
            }
            if (this.isValid && this.floorTiles.size() < MIN_FLOOR) {
                this.isValid = false;
            }
        }
        return this.isValid;
    }

    public void checkOccupiedBlocks() {
        Iterator<BlockPos> itr = this.occupiedSpecials.iterator();
        while (itr.hasNext()) {
            BlockPos bp = itr.next();
            List<EntityVillagerTek> villagers = this.world.getEntitiesOfClass(EntityVillagerTek.class, new AABB(bp).inflate(1.0));
            if (villagers.isEmpty()) {
                System.out.println("UnOccupying block " + bp + ". No villagers nearby");
                itr.remove();
            }
        }
    }

    public boolean adjustsVillageCenter() {
        return true;
    }
}
