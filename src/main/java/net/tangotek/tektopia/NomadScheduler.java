package net.tangotek.tektopia;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.tangotek.tektopia.entities.EntityNomad;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.pathing.BasePathingNode;

/**
 * Attracts nomads during the day, several times per day (the original rolled once). They appear on the village
 * pathing graph close to the town hall, so a player with a tiny render distance still sees and can hire them.
 */
public class NomadScheduler {
    /** Ticks between spawn rolls (random between MIN and MIN + RANGE). 1200 ticks = one minute. */
    private static final int INTERVAL_MIN = 1200;
    private static final int INTERVAL_RANGE = 1200;
    private static final int MAX_NOMADS = 4;
    /** Spawn ring around the town hall, in blocks. Beyond the close ring is only tried if that finds nothing. */
    private static final int MIN_RADIUS = 7;
    private static final int CLOSE_RADIUS = 16;
    private static final int FAR_RADIUS = 32;
    private static final int[] DY = {0, 1, -1, 2, -2, 3, -3, 4, -4};

    private final Level level;
    private final Village village;
    private boolean dayReset = false;
    private boolean warnedToday = false;
    private long nextSpawn = -1L;

    public NomadScheduler(Level level, Village village) {
        this.level = level;
        this.village = village;
    }

    /** Small villages always attract someone; bigger ones less often. */
    private boolean spawnCheck(int villagerCount) {
        if (villagerCount <= 5) {
            return true;
        }
        return this.level.random.nextInt(Math.max(1, (int) Math.sqrt(villagerCount / 3.0))) == 0;
    }

    public void update() {
        if (!(this.level instanceof ServerLevel) || !this.village.isValid() || Village.isNightTime(this.level)) {
            return;
        }
        this.dayReset = false;
        long now = this.level.getGameTime();
        if (this.nextSpawn < 0L) {
            this.nextSpawn = now + 400L;
            return;
        }
        if (now < this.nextSpawn) {
            return;
        }
        this.nextSpawn = now + INTERVAL_MIN + this.level.random.nextInt(INTERVAL_RANGE);

        int alive = this.level.getEntitiesOfClass(EntityNomad.class, new AABB(this.village.getOrigin()).inflate(128.0)).size();
        int villagerCount = this.village.getResidentCount();
        if (alive >= MAX_NOMADS || !this.spawnCheck(villagerCount)) {
            return;
        }
        BlockPos pos = this.findSpawnPos();
        if (pos == null) {
            // Pathing may not be ready yet in a brand new town: report once and try again soon.
            if (!this.warnedToday) {
                this.warnedToday = true;
                this.village.sendChatMessage("Could not find a spawn location for Nomad.");
            }
            this.nextSpawn = now + 200L;
            return;
        }
        int count = villagerCount <= 1 ? 2 : (this.level.random.nextBoolean() ? 2 : 1);
        for (int i = 0; i < count && alive + i < MAX_NOMADS; i++) {
            this.spawnNomad(pos);
        }
    }

    public void resetDay() {
        if (!this.dayReset) {
            this.warnedToday = false;
            this.nextSpawn = -1L;
            this.dayReset = true;
        }
    }

    /** A random free graph node in a ring around the town hall; widens the ring, then falls back to a village edge node. */
    private BlockPos findSpawnPos() {
        BlockPos origin = this.village.getOrigin();
        for (int i = 0; i < 40; i++) {
            int maxRadius = i < 24 ? CLOSE_RADIUS : FAR_RADIUS;
            double angle = this.level.random.nextDouble() * Math.PI * 2.0;
            double radius = MIN_RADIUS + this.level.random.nextDouble() * (maxRadius - MIN_RADIUS);
            int x = origin.getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = origin.getZ() + (int) Math.round(Math.sin(angle) * radius);
            for (int dy : DY) {
                BasePathingNode node = this.village.getPathingGraph().getBaseNode(x, origin.getY() + dy, z);
                if (node != null) {
                    BlockPos pos = node.getBlockPos();
                    if (this.village.getStructure(pos) == null && this.level.isLoaded(pos)) {
                        return pos;
                    }
                    break;
                }
            }
        }
        return this.village.getEdgeNode();
    }

    private void spawnNomad(BlockPos pos) {
        EntityType<? extends EntityVillagerTek> type = ModProfessions.typeFor(ProfessionType.NOMAD);
        EntityVillagerTek nomad = type == null ? null : type.create(this.level);
        if (nomad == null) {
            return;
        }
        nomad.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        nomad.finalizeSpawn((ServerLevel) this.level, this.level.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null, null);
        this.level.addFreshEntity(nomad);
        this.village.debugOut("Spawning Nomad at " + pos);
    }
}
