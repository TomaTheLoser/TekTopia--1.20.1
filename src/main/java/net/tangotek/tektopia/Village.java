package net.tangotek.tektopia;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.tangotek.tektopia.storage.InventoryScanner;
import net.tangotek.tektopia.storage.VillagerInventory;
import java.util.HashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import java.util.UUID;
import net.tangotek.tektopia.caps.VillageData;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.pathing.BasePathingNode;
import net.tangotek.tektopia.pathing.PathingGraph;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureHome;
import net.tangotek.tektopia.structures.VillageStructureType;
import net.tangotek.tektopia.tickjob.TickJob;
import net.tangotek.tektopia.tickjob.TickJobQueue;

/** Stub village. Structures, pathing, finders, schedulers and town data are added step by step. */
public class Village {
    public static final int VILLAGE_SIZE = 120;

    protected final Map<VillageStructureType, List<VillageStructure>> structures = new EnumMap<>(VillageStructureType.class);
    protected final TickJobQueue jobs = new TickJobQueue();
    private final Level level;
    private BlockPos origin;
    private BlockPos center;
    private AABB aabb;
    private boolean townHallSet = false;
    private UUID villageUUID;
    private int cleanTick;
    private final List<EntityVillagerTek> residents = new ArrayList<>();
    private boolean isDestroyed = false;
    private final NomadScheduler nomadScheduler;
    private int clericSleepOffset = 1000 - EntityVillagerTek.SLEEP_START_TIME;
    private String villageName = "";
    private final PathingGraph pathingGraph;
    private final ArrayDeque<BlockPos> villagerPositions = new ArrayDeque<>();
    private long lastVillagerPosTime = 0L;
    private final FarmFinder farmFinder;
    private final net.tangotek.tektopia.blockfinder.TreeScanner treeScanner;
    private final List<ChestBlockEntity> storage = new ArrayList<>();
    private final Map<BlockPos, InventoryScanner> storageScanners = new HashMap<>();

    public Village(Level level, BlockPos origin) {
        this.level = level;
        this.origin = origin;
        this.center = origin;
        this.pathingGraph = new PathingGraph(level, this);
        this.farmFinder = new FarmFinder(level, this);
        this.treeScanner = new net.tangotek.tektopia.blockfinder.TreeScanner(this, 30);
        this.cleanTick = level.random.nextInt(40) + 40;
        this.nomadScheduler = new NomadScheduler(level, this);
        this.addJob(new TickJob(200, 100, true, () -> this.nomadScheduler.update()));
    }

    public void addJob(TickJob job) {
        this.jobs.addJob(job);
    }

    public void debugOut(String text) {
        System.out.println("[" + this.villageName + "] " + text);
    }

    public boolean hasTrees() {
        return this.treeScanner.hasBlocks();
    }

    public BlockPos requestTree() {
        return this.treeScanner.requestTree(this.center);
    }

    /** Closest unclaimed tree to `from`. */
    public BlockPos requestTree(BlockPos from) {
        return this.treeScanner.requestTree(from);
    }

    public void releaseTreeClaim(BlockPos pos) {
        this.treeScanner.releaseClaim(pos);
    }

    public Level getLevel() {
        return this.level;
    }

    public BlockPos getOrigin() {
        return this.origin;
    }

    public BlockPos getCenter() {
        return this.center;
    }

    public String getName() {
        return this.villageName;
    }

    public int getSize() {
        return 120;
    }

    public boolean isLoaded() {
        return this.origin != null && !this.isDestroyed && this.level.isLoaded(this.origin);
    }

    public void destroy() {
        this.debugOut("== Village being destroyed ==");
        this.isDestroyed = true;
        this.jobs.clear();
    }

    public void update() {
        this.jobs.tick();
        this.farmFinder.update();
        try {
            this.treeScanner.update();
        } catch (RuntimeException ex) {
            Tektopia.LOGGER.error("Tree scanner failed", ex);
        }
        this.pathingGraph.update();
        this.tickInventoryScanners();
        for (List<VillageStructure> lst : this.structures.values()) {
            for (VillageStructure struct : lst) {
                struct.update();
            }
        }
        this.cleanTick--;
        if (this.cleanTick <= 0) {
            this.cleanVillage();
        }
        if (!this.level.isDay()) {
            this.nomadScheduler.resetDay();
        }
    }

    public boolean isValid() {
        if (this.isDestroyed) {
            return false;
        } else if (this.getVillageToken().isEmpty()) {
            this.debugOut("Village has no Token");
            return false;
        } else if (!this.getTownData().getUUID().equals(this.villageUUID)) {
            this.debugOut("Village UUID changed.  Token swap?");
            return false;
        } else if (this.getOrigin() != null && !this.level.isLoaded(this.getOrigin())) {
            this.debugOut("Village unloaded");
            return false;
        } else if (this.center == null) {
            System.err.println("Village has no center");
            return false;
        } else if (this.structures.size() <= 0) {
            this.debugOut("Village has no structures");
            return false;
        }
        return true;
    }

    private void cleanVillage() {
        for (List<VillageStructure> lst : this.structures.values()) {
            for (int i = lst.size() - 1; i >= 0; i--) {
                VillageStructure struct = lst.get(i);
                if (!this.isStructureValid(struct)) {
                    this.debugOut("Removing structure " + struct.type + " [" + struct.getDoor() + "]");
                    struct.onDestroy();
                    lst.remove(i);
                    if (struct.adjustsVillageCenter()) {
                        this.updateCenter();
                    }
                }
            }
        }
        if (this.level instanceof net.minecraft.server.level.ServerLevel sl) {
            VillageManager.get(sl).addScanBox(new AABB(this.center).inflate(64.0, 64.0, 64.0));
        }
        this.structures.entrySet().removeIf(entry -> entry.getValue().isEmpty());
        this.cleanTick = this.level.random.nextInt(40) + 40;
    }

    private void updateCenter() {
        this.center = this.getOrigin();
        for (List<VillageStructure> lst : this.structures.values()) {
            for (VillageStructure struct : lst) {
                if (struct.adjustsVillageCenter()) {
                    if (struct.type == VillageStructureType.STORAGE) {
                        this.center = struct.getDoorOutside();
                    }
                    if (this.aabb == null) {
                        this.aabb = struct.getAABB();
                    } else {
                        this.aabb = this.aabb.minmax(struct.getAABB());
                    }
                }
            }
        }
    }

    public ItemStack getVillageToken() {
        VillageStructure townHall = this.getNearestStructure(VillageStructureType.TOWNHALL, this.getOrigin());
        if (townHall != null) {
            ItemFrame frame = townHall.getItemFrame();
            if (frame != null) {
                return frame.getItem();
            }
        }
        return ItemStack.EMPTY;
    }

    /** Town data lives on the Town Hall frame item; created and stored there on first access. */
    public VillageData getTownData() {
        ItemStack token = this.getVillageToken();
        if (token.isEmpty()) {
            return new VillageData();
        }
        VillageData data = VillageData.read(token);
        if (!VillageData.existsOn(token)) {
            data.write(token);
        }
        return data;
    }

    public void saveTownData(VillageData data) {
        ItemStack token = this.getVillageToken();
        if (!token.isEmpty()) {
            data.write(token);
        }
    }

    public static String randomAlphaNumeric(int count) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        StringBuilder builder = new StringBuilder();
        while (count-- != 0) {
            builder.append(chars.charAt((int) (Math.random() * (double) chars.length())));
        }
        return builder.toString();
    }

    public boolean isInVillage(BlockPos pos) {
        return Math.max(Math.abs(this.origin.getZ() - pos.getZ()), Math.abs(this.origin.getX() - pos.getX())) < 120;
    }

    public AABB getAABB() {
        return this.aabb != null ? this.aabb : new AABB(this.origin).inflate(VILLAGE_SIZE);
    }

    // ---- Structures ----

    public List<VillageStructure> getStructures(VillageStructureType type) {
        List<VillageStructure> list = this.structures.get(type);
        return list != null ? new ArrayList<>(list) : new ArrayList<>();
    }

    public List<VillageStructure> getStructures(VillageStructureType... types) {
        List<VillageStructure> out = new ArrayList<>();
        for (VillageStructureType t : types) {
            out.addAll(this.getStructures(t));
        }
        return out;
    }

    public List<VillageStructure> getHomes() {
        return this.getStructures(VillageStructureType.BARRACKS, VillageStructureType.HOME2,
                VillageStructureType.HOME4, VillageStructureType.HOME6);
    }

    public VillageStructureHome getAvailableHome(EntityVillagerTek villager) {
        for (VillageStructure struct : this.getHomes()) {
            if (struct instanceof VillageStructureHome home && !home.isFull() && home.canVillagerSleep(villager)) {
                return home;
            }
        }
        return null;
    }

    /** Staggers cleric bedtimes so the village always has one awake. */
    public int getNextClericSleepOffset() {
        int result = this.clericSleepOffset;
        this.clericSleepOffset += 7777;
        if (this.clericSleepOffset > 24000) {
            this.clericSleepOffset -= 24000;
        }
        return result;
    }

    // ---- Enemies ----

    private static final long ENEMY_MEMORY_TICKS = 400L;

    private static class VillageEnemy {
        final net.minecraft.world.entity.LivingEntity enemy;
        int threat;
        long seen;

        VillageEnemy(net.minecraft.world.entity.LivingEntity enemy, long seen) {
            this.enemy = enemy;
            this.seen = seen;
        }
    }

    private final List<VillageEnemy> enemies = new ArrayList<>();
    private BlockPos enemySighting = null;
    private int guardSleepOffset = 1000 - EntityVillagerTek.SLEEP_START_TIME;

    /** Staggers guard bedtimes so the village always has one awake. */
    public int getNextGuardSleepOffset() {
        int result = this.guardSleepOffset;
        this.guardSleepOffset += 7677;
        if (this.guardSleepOffset > 24000) {
            this.guardSleepOffset -= 24000;
        }
        return result;
    }

    // ---- Active defenders (villagers that have a target right now; clerics follow the weakest) ----

    private final java.util.Set<EntityVillagerTek> activeDefenders = new java.util.HashSet<>();

    public void addActiveDefender(EntityVillagerTek villager) {
        this.activeDefenders.add(villager);
    }

    /** The weakest villager that is fighting right now, or null. */
    public EntityVillagerTek getActiveDefender() {
        this.activeDefenders.removeIf(d -> d.getTarget() == null || !d.getTarget().isAlive() || !d.isAlive());
        return this.activeDefenders.stream().min(java.util.Comparator.comparing((EntityVillagerTek e) -> e.getHealth())).orElse(null);
    }

    private void clearDeadEnemies() {
        long now = this.level.getGameTime();
        this.enemies.removeIf(e -> !e.enemy.isAlive() || now - e.seen > ENEMY_MEMORY_TICKS);
    }

    public boolean enemySeenRecently() {
        this.clearDeadEnemies();
        return !this.enemies.isEmpty();
    }

    public BlockPos getEnemySighting() {
        return this.enemySighting;
    }

    public void addOrRenewEnemy(net.minecraft.world.entity.LivingEntity enemy, int threat) {
        if (enemy instanceof Player || enemy instanceof EntityVillagerTek) {
            return;
        }
        this.enemySighting = enemy.blockPosition();
        long now = this.level.getGameTime();
        for (VillageEnemy existing : this.enemies) {
            if (existing.enemy == enemy) {
                existing.threat += threat;
                existing.seen = now;
                return;
            }
        }
        this.enemies.add(new VillageEnemy(enemy, now));
    }

    /** The known enemy closest to the villager. */
    public net.minecraft.world.entity.LivingEntity getEnemyTarget(EntityVillagerTek villager) {
        this.clearDeadEnemies();
        double closest = Double.MAX_VALUE;
        net.minecraft.world.entity.LivingEntity target = null;
        for (VillageEnemy e : this.enemies) {
            double dist = e.enemy.distanceToSqr(villager);
            if (dist < closest) {
                closest = dist;
                target = e.enemy;
            }
        }
        return target;
    }

    private static long fixTime(long time) {
        while (time > 24000L) {
            time -= 24000L;
        }
        while (time < 0L) {
            time += 24000L;
        }
        return time;
    }

    public static long getTimeOfDay(Level level) {
        return level.getDayTime() % 24000L;
    }

    /** Night, or rain: villagers stop working and visitors leave. */
    public static boolean isNightTime(Level level) {
        long time = getTimeOfDay(level);
        return time > 11500L || time < 500L || level.isRaining();
    }

    public static boolean isTimeOfDay(Level level, long startTime, long endTime, long offset) {
        startTime = fixTime(startTime + offset);
        endTime = fixTime(endTime + offset);
        long time = getTimeOfDay(level);
        return endTime > startTime ? time >= startTime && time <= endTime : time >= startTime || time <= endTime;
    }

    public static boolean isTimeOfDay(Level level, long startTime, long endTime) {
        return isTimeOfDay(level, startTime, endTime, 0L);
    }

    public boolean isStructureValid(VillageStructure struct) {
        if (!struct.isValid()) {
            return false;
        }
        for (List<VillageStructure> lst : this.structures.values()) {
            for (VillageStructure vs : lst) {
                if (vs != struct && vs.isStructureOverlapped(struct)) {
                    this.debugOut("Structures overlap | " + struct.type + "  " + vs.getAABB());
                    return false;
                }
            }
        }
        return true;
    }

    private boolean canAddStructure(VillageStructure struct) {
        if (this.isStructureValid(struct)) {
            List<VillageStructure> structs = this.structures.get(struct.type);
            return structs == null || struct.getMaxAllowed() == 0 || structs.size() < struct.getMaxAllowed();
        }
        return false;
    }

    public boolean addStructure(VillageStructure struct) {
        if (!this.canAddStructure(struct)) {
            return false;
        }
        List<VillageStructure> structList = this.structures.computeIfAbsent(struct.type, k -> new ArrayList<>());
        if (structList.contains(struct)) {
            this.debugOut("Tried adding structure that already existed - " + struct.type.name());
            return false;
        }
        structList.add(struct);
        if (struct.type == VillageStructureType.TOWNHALL && !this.townHallSet) {
            this.townHallSet = true;
            this.pathingGraph.seedVillage(struct.getDoorOutside());
            this.origin = struct.getDoorOutside();
            this.addVillagerPosition(struct.getDoorOutside());
            ItemStack token = this.getVillageToken();
            if (!token.isEmpty() && token.hasCustomHoverName() && !token.getHoverName().getString().equals(VillageStructureType.TOWN_HALL_NAME)) {
                this.villageName = token.getHoverName().getString();
            } else {
                this.villageName = randomAlphaNumeric(3);
            }
            this.villageUUID = this.getTownData().getUUID();
            this.debugOut("Village ADDED - [" + this.getName() + "]   " + this.villageUUID);
        }
        this.debugOut("Adding structure " + struct.type + " [" + struct.getDoor() + "]");
        if (struct.adjustsVillageCenter()) {
            this.updateCenter();
        }
        return true;
    }

    public VillageStructure getStructure(BlockPos bp) {
        for (List<VillageStructure> lst : this.structures.values()) {
            for (VillageStructure vs : lst) {
                if (vs.isBlockInside(bp)) {
                    return vs;
                }
            }
        }
        return null;
    }

    public boolean isInStructure(BlockPos bp) {
        return this.getStructure(bp) != null;
    }

    public VillageStructure getStructureFromFrame(BlockPos bp) {
        for (List<VillageStructure> lst : this.structures.values()) {
            for (VillageStructure vs : lst) {
                if (vs.getFramePos().equals(bp)) {
                    return vs;
                }
            }
        }
        return null;
    }

    public boolean hasStructure(VillageStructureType type) {
        List<VillageStructure> list = this.structures.get(type);
        return list != null && !list.isEmpty();
    }

    public VillageStructure getNearestStructure(VillageStructureType type, BlockPos pos) {
        double min = Double.MAX_VALUE;
        VillageStructure closest = null;
        for (VillageStructure struct : this.getStructures(type)) {
            double dist = pos.distSqr(struct.getDoor());
            if (dist < min) {
                min = dist;
                closest = struct;
            }
        }
        return closest;
    }

    // ---- Residents ----


    // ---- Storage ----

    public void resetStorage() {
        this.storage.clear();
        this.storageScanners.clear();
    }

    public void addStorageChest(ChestBlockEntity chest) {
        this.storage.add(chest);
        this.storageScanners.put(chest.getBlockPos(), new InventoryScanner(chest));
        this.debugOut("Storage Chest [" + chest.getBlockPos() + "] Added (" + this.storage.size() + " total)");
    }

    public void removeStorageChest(ChestBlockEntity chest) {
        this.storage.remove(chest);
        this.storageScanners.remove(chest.getBlockPos());
        this.debugOut("Storage Chest [" + chest.getBlockPos() + "] Removed (" + this.storage.size() + " total)");
    }

    public int getStorageCount(Predicate<ItemStack> predicate) {
        int count = 0;
        for (ChestBlockEntity chest : this.storage) {
            if (!chest.isRemoved() && !chest.isEmpty()) {
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    ItemStack itemStack = chest.getItem(i);
                    if (predicate.test(itemStack)) {
                        count += itemStack.getCount();
                    }
                }
            }
        }
        return count;
    }

    /** The chest holding the best-scoring item (score > 0), or null. */
    public ChestBlockEntity getStorageChestWithItem(Function<ItemStack, Integer> function) {
        int bestResult = 0;
        ChestBlockEntity bestChest = null;
        for (ChestBlockEntity chest : this.storage) {
            if (!chest.isRemoved() && !chest.isEmpty()) {
                for (int i = 0; i < chest.getContainerSize(); i++) {
                    ItemStack itemStack = chest.getItem(i);
                    if (!itemStack.isEmpty()) {
                        int result = function.apply(itemStack);
                        if (result > bestResult) {
                            bestResult = result;
                            bestChest = chest;
                        }
                    }
                }
            }
        }
        return bestChest;
    }

    /** Nearest chest that can take the stack: prefers one already holding the item, else any with a free slot. */
    public ChestBlockEntity getAvailableStorageChest(ItemStack testStack, BlockPos origin) {
        ChestBlockEntity bestChest = null;
        this.storage.sort((c1, c2) -> Double.compare(c1.getBlockPos().distSqr(origin), c2.getBlockPos().distSqr(origin)));
        for (ChestBlockEntity chest : this.storage) {
            if (chest.isRemoved()) {
                continue;
            }
            int openSlot = -1;
            boolean matchedThisChest = false;
            for (int i = 0; i < chest.getContainerSize(); i++) {
                ItemStack itemStack = chest.getItem(i);
                if (itemStack.isEmpty() && openSlot < 0) {
                    openSlot = i;
                    if (matchedThisChest) {
                        return chest;
                    }
                } else if (VillagerInventory.areItemsStackable(itemStack, testStack)) {
                    matchedThisChest = true;
                    if (itemStack.getCount() < itemStack.getMaxStackSize()) {
                        return chest;
                    }
                }
            }
            if (openSlot >= 0) {
                if (matchedThisChest) {
                    return chest;
                }
                if (bestChest == null) {
                    bestChest = chest;
                }
            }
        }
        return bestChest;
    }

    private void tickInventoryScanners() {
        for (InventoryScanner scanner : this.storageScanners.values()) {
            int changedSlot = scanner.tickSlot();
            if (changedSlot >= 0) {
                this.notifyResidentsStorageUpdate(scanner.getChangedItem());
            }
        }
    }

    private void notifyResidentsStorageUpdate(ItemStack updatedItem) {
        if (!updatedItem.isEmpty()) {
            this.residents.forEach(v -> v.onStorageChange(updatedItem));
        }
    }

    public void onStorageChange(ChestBlockEntity chest, int slot, ItemStack updatedItem) {
        InventoryScanner scanner = this.storageScanners.get(chest.getBlockPos());
        if (scanner != null) {
            scanner.updateSlotSilent(slot);
        }
        this.notifyResidentsStorageUpdate(updatedItem);
    }

    public void addResident(EntityVillagerTek v) {
        this.residents.add(v);
    }

    public void removeResident(EntityVillagerTek v) {
        this.residents.remove(v);
    }

    public int getResidentCount() {
        return this.residents.size();
    }

    public void trackHappy(int delta) {
    }

    // ---- Pathing ----

    public PathingGraph getPathingGraph() {
        return this.pathingGraph;
    }

    public void onBlockUpdate(Level level, BlockPos bp) {
        this.pathingGraph.onBlockUpdate(level, bp);
    }

    public void addVillagerPosition(EntityVillagerTek villager) {
        this.addVillagerPosition(villager.blockPosition());
    }

    public void addVillagerPosition(BlockPos pos) {
        if (this.level.getGameTime() - this.lastVillagerPosTime > 20L && this.getStructure(pos) == null) {
            this.villagerPositions.addLast(pos);
            this.lastVillagerPosTime = this.level.getGameTime();
            while (this.villagerPositions.size() > 20) {
                this.villagerPositions.removeFirst();
            }
        }
    }

    public BlockPos getLastVillagerPos() {
        if (this.villagerPositions.isEmpty()) {
            return this.getOrigin();
        }
        BlockPos pos = this.villagerPositions.removeFirst();
        this.villagerPositions.addLast(pos);
        return pos;
    }

    public BlockPos getEdgeNode() {
        BasePathingNode node = this.pathingGraph.getEdgeNode(this.getOrigin(), (double) this.getSize() * 0.9);
        if (node != null) {
            BlockPos pos = node.getBlockPos();
            if (this.getStructure(pos) == null) {
                return pos;
            }
        }
        return null;
    }

    // ---- Farms ----

    /** A random tile of a village farm that passes the test (and is near water), or null. */
    public BlockPos requestFarmland(java.util.function.Predicate<BlockPos> pred) {
        return this.farmFinder.getFarmland(pred);
    }

    /** A fully grown crop (or melon/pumpkin) to harvest; each one is handed out once. */
    public BlockPos requestMaxAgeCrop() {
        return this.farmFinder.getMaxAgeCrop();
    }

    public void onCropGrow(BlockPos pos) {
        if (this.isInVillage(pos)) {
            this.farmFinder.onCropGrow(pos);
        }
    }

    public void rememberCrop(BlockPos cropPos, net.minecraft.world.level.block.Block block) {
        this.farmFinder.rememberCrop(cropPos, block);
    }

    public void forgetCrop(BlockPos cropPos) {
        this.farmFinder.forgetCrop(cropPos);
    }

    public net.minecraft.world.level.block.Block getRememberedCrop(BlockPos cropPos) {
        return this.farmFinder.getRememberedCrop(cropPos);
    }

    // ---- Messages ----

    public void sendChatMessage(String msg) {
        this.sendChatMessage(Component.literal(msg));
    }

    public void sendChatMessage(Component text) {
        for (Player p : this.level.players()) {
            if (p instanceof ServerPlayer && p.blockPosition().distSqr(this.origin) < 40000.0) {
                p.sendSystemMessage(text);
            }
        }
        this.debugOut(text.getString());
    }

    public void playEvent(SoundEvent soundEvent, Component text) {
        for (ServerPlayer p : this.level.getEntitiesOfClass(ServerPlayer.class, this.getAABB().inflate(50.0))) {
            p.level().playSound(null, p.getX(), p.getY(), p.getZ(), soundEvent, SoundSource.MASTER, 1.2F, 1.0F);
            p.sendSystemMessage(text);
        }
    }

    public void reportVillagerDeath(EntityVillagerTek villager, DamageSource damageSrc) {
        BlockPos pos = villager.blockPosition();
        String msg = villager.getDisplayName().getString() + " [" + villager.getProfessionType().name
                + "] has been killed by " + damageSrc.getMsgId() + " damage. ["
                + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]";
        this.playEvent(SoundEvents.VILLAGER_DEATH, Component.literal(msg));
        // TODO: notify necromancers
    }
}
