package net.tangotek.tektopia;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureFactory;
import net.tangotek.tektopia.structures.VillageStructureType;
import net.tangotek.tektopia.tickjob.TickJob;
import net.tangotek.tektopia.tickjob.TickJobQueue;

/** One per server level. Like the original it is not saved: villages are rebuilt by scanning item frames. */
public class VillageManager {
    private static final Map<Level, VillageManager> MANAGERS = new WeakHashMap<>();

    protected final ServerLevel level;
    protected final Set<Village> villages = new HashSet<>();
    protected final Queue<AABB> scanBoxes = new LinkedList<>();
    protected final TickJobQueue jobs = new TickJobQueue();
    private BlockPos lastStuck = null;
    private boolean debugOn = false;
    private final List<BlockPos> pendingBlocks = new ArrayList<>();

    public VillageManager(ServerLevel level) {
        this.level = level;
        // TODO: sendVillagesToClients (networking step)
        this.jobs.addJob(new TickJob(100, 20, true, () -> this.processPlayerPositions(128, 32, 128)));
        this.jobs.addJob(new TickJob(15, 10, true, () -> this.processPlayerPositions(16, 6, 16)));
    }

    public static VillageManager get(ServerLevel level) {
        return MANAGERS.computeIfAbsent(level, l -> new VillageManager((ServerLevel) l));
    }

    public static void remove(Level level) {
        MANAGERS.remove(level);
    }

    /** Block changes are applied next tick, so the graph sees the finished world. */
    public void onBlockUpdate(BlockPos pos) {
        this.pendingBlocks.add(pos.immutable());
    }

    public void onCropGrow(BlockPos pos) {
        for (Village v : this.villages) {
            v.onCropGrow(pos);
        }
    }

    public void update() {
        if (!this.pendingBlocks.isEmpty()) {
            List<BlockPos> blocks = new ArrayList<>(this.pendingBlocks);
            this.pendingBlocks.clear();
            for (BlockPos bp : blocks) {
                for (Village v : this.villages) {
                    v.onBlockUpdate(this.level, bp);
                }
            }
        }
        this.jobs.tick();
        Iterator<Village> itr = this.villages.iterator();
        while (itr.hasNext()) {
            Village v = itr.next();
            if (v.isLoaded() && v.isValid()) {
                v.update();
            } else {
                v.debugOut("Village REMOVED - [" + v.getName() + "]");
                v.destroy();
                itr.remove();
            }
        }
        this.processScanBoxes();
    }

    private void processPlayerPositions(int x, int y, int z) {
        for (ServerPlayer p : this.level.players()) {
            if (p.isAlive()) {
                this.addScanBox(p.getBoundingBox().inflate(x, y, z));
            }
        }
    }

    private void processScanBoxes() {
        while (!this.scanBoxes.isEmpty()) {
            AABB aabb = this.scanBoxes.poll();
            for (ItemFrame itemFrame : this.level.getEntitiesOfClass(ItemFrame.class, aabb)) {
                ItemStack frameItem = itemFrame.getItem();
                VillageStructureType structType = VillageStructureFactory.getByItem(frameItem);
                if (structType == null) {
                    continue;
                }
                boolean validStructure = false;
                BlockPos framePos = itemFrame.getPos();
                Village village = this.getNearestVillage(framePos, 360);
                if (village == null && structType == VillageStructureType.TOWNHALL) {
                    village = new Village(this.level, framePos);
                    this.villages.add(village);
                } else {
                    village = this.getVillageAt(framePos);
                }

                if (village != null) {
                    VillageStructure struct = village.getStructureFromFrame(framePos);
                    if (struct == null) {
                        struct = VillageStructureFactory.create(structType, this.level, village, itemFrame);
                        if (struct != null && village.addStructure(struct)) {
                            validStructure = true;
                        }
                    } else {
                        validStructure = true;
                    }
                }

                boolean tagged = VillageItemTags.isTaggedItem(frameItem, ItemTagType.STRUCTURE);
                if (validStructure != tagged) {
                    // set a COPY so the frame's synced data changes and the client sees the new tag (glint)
                    ItemStack copy = frameItem.copy();
                    if (validStructure) {
                        VillageItemTags.makeTaggedItem(copy, ItemTagType.STRUCTURE);
                    } else {
                        VillageItemTags.untagItem(copy, ItemTagType.STRUCTURE);
                    }
                    itemFrame.setItem(copy);
                }
            }
        }
    }

    public void addScanBox(AABB aabb) {
        this.scanBoxes.add(aabb);
    }

    public Village getVillageAt(BlockPos blockPos) {
        for (Village v : this.villages) {
            if (v.isLoaded() && v.isInVillage(blockPos)) {
                return v;
            }
        }
        return null;
    }

    public Village getNearestVillage(BlockPos blockPos, int maxDist) {
        Village result = null;
        double closest = Double.MAX_VALUE;
        double maxDistSq = (double) maxDist * maxDist;
        for (Village v : this.villages) {
            if (v.isLoaded()) {
                double distSq = v.getOrigin().distSqr(blockPos);
                if (distSq < closest && distSq < maxDistSq) {
                    closest = distSq;
                    result = v;
                }
            }
        }
        return result;
    }

    public List<Village> getVillagesNear(BlockPos blockPos, int maxDist) {
        List<Village> result = new ArrayList<>();
        double maxDistSq = (double) maxDist * maxDist;
        for (Village v : this.villages) {
            if (v.isLoaded() && v.getOrigin().distSqr(blockPos) < maxDistSq) {
                result.add(v);
            }
        }
        return result;
    }

    public void setDebugOn(boolean debugOn) {
        this.debugOn = debugOn;
    }

    public boolean isDebugOn() {
        return this.debugOn;
    }

    public void submitStuck(BlockPos bp) {
        this.lastStuck = bp;
    }

    public BlockPos getLastStuck() {
        return this.lastStuck;
    }
}
