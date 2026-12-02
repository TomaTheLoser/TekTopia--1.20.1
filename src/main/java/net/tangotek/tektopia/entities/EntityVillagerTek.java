package net.tangotek.tektopia.entities;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkHooks;
import net.tangotek.tektopia.AIFilters;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.ModAttributes;
import net.tangotek.tektopia.gui.ContainerVillager;
import net.tangotek.tektopia.ModItems;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.entities.ai.GenericMoveGoal;
import net.tangotek.tektopia.entities.ai.IdleCheckGoal;
import net.tangotek.tektopia.entities.ai.OpenGateGoal;
import net.tangotek.tektopia.entities.ai.SleepGoal;
import net.tangotek.tektopia.entities.ai.TavernVisitGoal;
import net.tangotek.tektopia.entities.ai.WanderStructureGoal;
import net.tangotek.tektopia.entities.ai.UseDoorGoal;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.VillageManager;
import net.tangotek.tektopia.VillagerRole;
import net.tangotek.tektopia.pathing.VillagerNavigation;
import net.tangotek.tektopia.storage.ItemDesireSet;
import net.tangotek.tektopia.storage.VillagerInventory;
import net.tangotek.tektopia.entities.ai.DeliverToStorageGoal;
import net.tangotek.tektopia.entities.ai.EatFoodGoal;
import net.tangotek.tektopia.entities.ai.FleeGoal;
import net.tangotek.tektopia.storage.UpgradeItemDesire;
import net.tangotek.tektopia.entities.ai.RetrieveFromStorageGoal;
import net.minecraft.world.entity.EquipmentSlot;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureHome;
import net.tangotek.tektopia.structures.VillageStructureType;
import net.tangotek.tektopia.tickjob.TickJob;
import net.tangotek.tektopia.tickjob.TickJobQueue;

/** Lean base villager. Real features are added back step by step. */
public class EntityVillagerTek extends PathfinderMob {
    private static final int MALE_NAMES = 186;
    private static final int FEMALE_NAMES = 110;
    private static final int LAST_NAMES = 123;

    /** Original game rule "villagerSkillRate" default (rule not ported yet). */
    private static final int SKILL_RATE = 100;

    private static final EntityDataAccessor<Integer> HUNGER = SynchedEntityData.defineId(EntityVillagerTek.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> HAPPY = SynchedEntityData.defineId(EntityVillagerTek.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> INTELLIGENCE = SynchedEntityData.defineId(EntityVillagerTek.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SITTING = SynchedEntityData.defineId(EntityVillagerTek.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> BLESSED = SynchedEntityData.defineId(EntityVillagerTek.class, EntityDataSerializers.INT);
    /** Comma-separated names of AI filters the player has switched off (empty = everything enabled). */
    private static final EntityDataAccessor<String> DISABLED_FILTERS = SynchedEntityData.defineId(EntityVillagerTek.class, EntityDataSerializers.STRING);
    /** Name of the CraftStudio work animation the client should play (empty = none), e.g. "villager_pickup". */
    private static final EntityDataAccessor<String> ACTION_ANIM = SynchedEntityData.defineId(EntityVillagerTek.class, EntityDataSerializers.STRING);
    private static final Map<ProfessionType, EntityDataAccessor<Integer>> SKILLS = new EnumMap<>(ProfessionType.class);

    static {
        for (ProfessionType pt : ProfessionType.values()) {
            SKILLS.put(pt, SynchedEntityData.defineId(EntityVillagerTek.class, EntityDataSerializers.INT));
        }
    }

    private final ProfessionType professionType;
    private final int roles;
    protected final VillagerInventory villagerInventory;
    protected Village village;
    public static final int WORK_START_TIME = 500;
    public static final int WORK_END_TIME = 11500;
    public static final int SLEEP_DURATION = 8000;
    public static final int SLEEP_START_TIME = 16000;
    public static final int SLEEP_END_TIME = SLEEP_START_TIME + SLEEP_DURATION;
    public static final int EAT_PRIORITY = 20;
    public static final int EAT_BELOW = 50;
    /** One in N movement updates (~every 40 ticks of walking) costs 1 hunger. Was 50. */
    public static final int HUNGER_DRAIN_ODDS = 4;
    /** Height of the lying body's axis above the bed block's base. Bed top = 0.5625, head box is 8px deep (half 0.25). */
    private static final double SLEEP_Y = 0.8125;
    protected BlockPos bedPos = null;
    protected BlockPos homeFrame = null;
    protected int sleepOffset = 0;
    private int blessTicks = 0;
    private BlockPos lastSafePos = null;
    private int lastFallLog = -1000;
    private BlockPos sitChair = null;
    private int idle = 0;
    private VillageStructure lastCrowdCheck = null;
    protected int lastSadTick = 0;
    protected int lastSadThrottle = 200;
    protected boolean wantsTavern = false;
    private int aiTick = 0;
    private boolean aiReset = false;
    private MovementMode movementMode = MovementMode.WALK;
    private final TickJobQueue jobs = new TickJobQueue();

    protected EntityVillagerTek(EntityType<? extends EntityVillagerTek> type, Level level, ProfessionType profession, int roles) {
        super(type, level);
        this.professionType = profession;
        this.roles = roles;
        this.villagerInventory = new VillagerInventory(this, 27);
        this.setCanPickUpLoot(true);
        this.getDesireSet().addItemDesire(new UpgradeItemDesire("Food", p -> EatFoodGoal.getFoodScore(p.getItem(), this),
                1, 3, 4, p -> p.wantsToEat() || p.isStoragePriority()));
        this.setHunger(this.getMaxHunger());
        this.setHappy(this.getMaxHappy());
        this.setIntelligence(0);
        if (!level.isClientSide) {
            this.addJob(new TickJob(50, 100, true, this::checkVillage));
            this.addJob(new TickJob(40, 100, true, this::bedCheck));
            this.addJob(new TickJob(200, 100, true, this::crowdingCheck));
            this.addJob(new TickJob(23900, 200, true, this::randomizeGoals));
            this.addJob(new TickJob(30, 30, true, this::scanForEnemies));
        }
    }

    /** A villager belongs to the village whose bubble it stands in, and to none outside it. */
    private void checkVillage() {
        if (!(this.level() instanceof ServerLevel sl)) {
            return;
        }
        Village in = VillageManager.get(sl).getVillageAt(this.blockPosition());
        if (in != this.getVillage()) {
            this.detachVillage();
        }
        if (in != null && !this.hasVillage()) {
            this.attachToVillage(in);
        }
    }

    public void addVillagerPosition() {
        if (this.hasVillage()) {
            this.getVillage().addVillagerPosition(this);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.4)
                .add(Attributes.FOLLOW_RANGE, 64.0)
                .add(ModAttributes.MAX_HUNGER.get(), 100.0)
                .add(ModAttributes.MAX_HAPPY.get(), 100.0)
                .add(ModAttributes.MAX_INTELLIGENCE.get(), 100.0);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(HUNGER, 0);
        this.entityData.define(HAPPY, 0);
        this.entityData.define(INTELLIGENCE, 1);
        this.entityData.define(BLESSED, 0);
        this.entityData.define(SITTING, false);
        this.entityData.define(DISABLED_FILTERS, "");
        this.entityData.define(ACTION_ANIM, "");
        for (EntityDataAccessor<Integer> skill : SKILLS.values()) {
            this.entityData.define(skill, 0);
        }
    }

    @Override
    protected PathNavigation createNavigation(Level level) {
        return new VillagerNavigation(this, level);
    }

    @Override
    protected void registerGoals() {
        // Priorities and order are the 1.12.2 ones (initEntityAI / initEntityAIBase): equal priority means first added wins.
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new FleeGoal(this, 16.0F));
        this.goalSelector.addGoal(15, new UseDoorGoal(this, true));
        this.goalSelector.addGoal(15, new OpenGateGoal(this));
        // Lower number than work/wander goals (50) so eating can interrupt them instead of being locked out.
        this.goalSelector.addGoal(EAT_PRIORITY, new EatFoodGoal(this));
        this.goalSelector.addGoal(50, new RetrieveFromStorageGoal(this));
        this.goalSelector.addGoal(50, new SleepGoal(this));
        this.goalSelector.addGoal(50, new DeliverToStorageGoal(this));
        // Priority 45 so a very unhappy villager (wantsTavern is true during work time only below 10 happy) drops work for the tavern.
        this.goalSelector.addGoal(45, new TavernVisitGoal(this, p -> p.wantsTavern() && !p.shouldSleep() && p.getTarget() == null));
        this.goalSelector.addGoal(50, new WanderStructureGoal(this, p -> p.getHome(), p -> !p.isWorkTime() && !p.wantsTavern(), 12));
        this.goalSelector.addGoal(60, new GenericMoveGoal(this, p -> p.isWorkTime() && p.hasVillage() && p.getIdle() > 100,
                p -> p.getVillage().getLastVillagerPos()));
        this.goalSelector.addGoal(150, new IdleCheckGoal(this));
        // Looks at nearby players, but stops the instant a work animation starts.
        this.goalSelector.addGoal(60, new net.minecraft.world.entity.ai.goal.LookAtPlayerGoal(this, Player.class, 8.0F) {
            @Override
            public boolean canUse() {
                return EntityVillagerTek.this.getActionAnim().isEmpty() && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return EntityVillagerTek.this.getActionAnim().isEmpty() && super.canContinueToUse();
            }
        });
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        this.setCustomName(this.generateName());
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!this.level().isClientSide) {
            this.jobs.tick();
            this.tickBless();
            this.fallGuard();
            this.lastSadTick++;
            if (this.storagePriority && this.isAITick() && this.hasVillage()) {
                VillageStructure storageRoom = this.getVillage().getNearestStructure(VillageStructureType.STORAGE, this.blockPosition());
                if (storageRoom == null || !storageRoom.isBlockNear(this.blockPosition(), 3.0)) {
                    this.storagePriority = false;
                }
            }
            if (this.isLeashed() && this.getRandom().nextInt(this.getHappy() < 50 ? 30 : 50) == 0) {
                this.modifyHappy(-1);
                if (this.getHappy() <= 0) {
                    this.dropLeash(true, true);
                }
            }
            this.aiTick--;
            if (this.aiReset) {
                this.aiTick = this.getRandom().nextInt(10) + 15;
                this.aiReset = false;
            }
            if (this.isSleeping() && !this.shouldSleep()) {
                this.onStopSleep();
            }
            if (this.hasVillage() && !this.getNavigation().isDone() && this.random.nextInt(20) == 0) {
                this.addVillagerPosition();
            }
        }
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 13 || id == 14) {
            ParticleOptions p = id == 14 ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.ANGRY_VILLAGER;
            for (int i = 0; i < 5; i++) {
                this.level().addParticle(p, this.getRandomX(1.0), this.getRandomY() + 0.5, this.getRandomZ(1.0),
                        this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02);
            }
        } else {
            super.handleEntityEvent(id);
        }
    }

    public MutableComponent generateName() {
        boolean male = this.isMale();
        String type = male ? "malename" : "femalename";
        int first = this.getRandom().nextInt(male ? MALE_NAMES : FEMALE_NAMES);
        int last = this.getRandom().nextInt(LAST_NAMES);
        return Component.translatable("villager." + type + "." + first)
                .append(" ")
                .append(Component.translatable("villager.lastname." + last));
    }

    public boolean isMale() {
        return this.getUUID().getLeastSignificantBits() % 2L == 0L;
    }

    public ProfessionType getProfessionType() {
        return this.professionType;
    }

    public boolean hasRole(int role) {
        return (this.roles & role) != 0;
    }

    public boolean isRole(VillagerRole role) {
        return (this.roles & role.value) > 0;
    }

    // ---- Village ----

    public boolean hasVillage() {
        return this.village != null && this.village.isLoaded();
    }

    public Village getVillage() {
        return this.hasVillage() ? this.village : null;
    }

    public void attachToVillage(Village v) {
        this.village = v;
        this.sleepOffset = this.genOffset(400);
        if (this.isRole(VillagerRole.VILLAGER)) {
            v.addResident(this);
        }
        if (this.getIntelligence() < 1) {
            this.setIntelligence(1);
        }
    }

    protected void detachVillage() {
        if (this.hasVillage()) {
            VillageStructureHome home = this.getHome();
            if (home != null) {
                home.removeResident(this);
            }
            this.village.removeResident(this);
        }
        this.village = null;
    }

    public void addJob(TickJob job) {
        this.jobs.addJob(job);
    }

    // ---- Work animation (played by the client model) ----

    /** Starts a work animation on every client (server side only). */
    public void playServerAnimation(String name) {
        if (!this.level().isClientSide) {
            this.entityData.set(ACTION_ANIM, name);
        }
    }

    /** Stops the animation, but only if it is still the one that was started. */
    public void stopServerAnimation(String name) {
        if (!this.level().isClientSide && name.equals(this.entityData.get(ACTION_ANIM))) {
            this.entityData.set(ACTION_ANIM, "");
        }
    }

    public String getActionAnim() {
        return this.entityData.get(ACTION_ANIM);
    }

    /** Client only: tick count at which the current action animation started. */
    private float actionAnimStart = 0.0F;
    private float actionAnimEnd = -1000.0F;

    public float getActionAnimEnd() {
        return this.actionAnimEnd;
    }

    public float getActionAnimStart() {
        return this.actionAnimStart;
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACTION_ANIM.equals(key) && this.level().isClientSide) {
            if (this.getActionAnim().isEmpty()) {
                this.actionAnimEnd = (float) this.tickCount;
            }
            this.actionAnimStart = (float) this.tickCount;
        }
    }

    // ---- Inventory ----

    public VillagerInventory getInventory() {
        return this.villagerInventory;
    }

    public void onInventoryUpdated(ItemStack updatedItem) {
        this.getDesireSet().onInventoryUpdated(this, updatedItem);
    }

    // ---- Storage desires ----

    // No initializer: registerGoals() runs inside the super constructor, before field initializers.
    protected ItemDesireSet desireSet;
    private boolean storagePriority;

    public ItemDesireSet getDesireSet() {
        if (this.desireSet == null) {
            this.desireSet = new ItemDesireSet();
        }
        return this.desireSet;
    }

    private static final int[] RECENT_EAT_PENALTIES = {2, 0, -3, -7, -12, -18};
    private final java.util.LinkedList<net.minecraft.world.item.Item> recentEats = new java.util.LinkedList<>();

    public void addRecentEat(net.minecraft.world.item.Item item) {
        this.recentEats.add(item);
        while (this.recentEats.size() > 5) {
            this.recentEats.remove();
        }
    }

    public int getRecentEatModifier(net.minecraft.world.item.Item item) {
        int count = Mth.clamp((int) this.recentEats.stream().filter(i -> i == item).count(), 0, 5);
        return RECENT_EAT_PENALTIES[count];
    }

    public void onStorageChange(ItemStack storageItem) {
        this.getDesireSet().onStorageUpdated(this, storageItem);
    }

    public boolean isStoragePriority() {
        return this.storagePriority;
    }

    public void setStoragePriority() {
        this.storagePriority = true;
    }

    public boolean isDeliveryTime() {
        return this.isWorkTime();
    }

    /** Shows an item in the hand while working at a chest. */
    public void equipActionItem(ItemStack toolItem) {
        this.setItemSlot(EquipmentSlot.MAINHAND, toolItem.copy());
    }

    public void unequipActionItem() {
        this.setItemSlot(EquipmentSlot.MAINHAND, this.getRestingHandItem().copy());
    }

    /** What the hand shows when no action item is in use (a guard's weapon). */
    protected ItemStack getRestingHandItem() {
        return ItemStack.EMPTY;
    }

    // ---- Equipment (port of equipBestGear) ----

    public ItemStack getGear(EquipmentSlot slot) {
        return this.getItemBySlot(slot);
    }

    protected void setGear(EquipmentSlot slot, ItemStack stack) {
        this.setItemSlot(slot, stack);
    }

    public void equipBestGear() {
    }

    /** Swaps the best-scoring inventory item into the slot (score -1 = unusable). */
    public void equipBestGear(EquipmentSlot slot, java.util.function.Function<ItemStack, Integer> bestFunc) {
        ItemStack bestItem = this.getGear(slot);
        int bestScore = bestFunc.apply(bestItem);
        int swapSlot = -1;
        for (int i = 0; i < this.getInventory().getContainerSize(); i++) {
            ItemStack itemStack = this.getInventory().getItem(i);
            int thisScore = bestFunc.apply(itemStack);
            if (thisScore > bestScore) {
                bestScore = thisScore;
                bestItem = itemStack;
                swapSlot = i;
            }
        }
        if (swapSlot >= 0) {
            ItemStack oldGear = this.getGear(slot);
            this.setGear(slot, bestItem);
            this.getInventory().setItem(swapSlot, oldGear);
        } else if (bestScore == -1) {
            ItemStack oldGear = this.getGear(slot);
            if (!oldGear.isEmpty()) {
                this.setGear(slot, ItemStack.EMPTY);
                this.getInventory().addItem(oldGear);
            }
        }
    }

    // ---- Enemies ----

    public java.util.function.Predicate<net.minecraft.world.entity.Entity> isHostile() {
        return e -> e instanceof net.minecraft.world.entity.monster.Zombie && !(e instanceof net.minecraft.world.entity.monster.ZombifiedPiglin)
                || e instanceof net.minecraft.world.entity.monster.WitherSkeleton
                || e instanceof net.minecraft.world.entity.monster.Evoker
                || e instanceof net.minecraft.world.entity.monster.Vex
                || e instanceof net.minecraft.world.entity.monster.Vindicator;
    }

    public java.util.function.Predicate<net.minecraft.world.entity.Entity> isEnemy() {
        return this.isHostile();
    }

    /** Villagers panic and run from hostile mobs. */
    public boolean isFleeFrom(net.minecraft.world.entity.Entity e) {
        return this.isHostile().test(e);
    }

    /** Reports hostile mobs in sight to the village; defenders also draw their aggro. */
    protected void scanForEnemies() {
        if (this.level().isClientSide || this.isRole(VillagerRole.VENDOR) || this.isRole(VillagerRole.VISITOR)) {
            return;
        }
        for (Mob enemy : this.level().getEntitiesOfClass(Mob.class, this.getBoundingBox().inflate(30.0, 6.0, 30.0),
                e -> e.isAlive() && this.isEnemy().test(e))) {
            if (this.hasVillage() && this.hasLineOfSight(enemy)) {
                this.getVillage().addOrRenewEnemy(enemy, 1);
            }
            if (!this.isRole(VillagerRole.DEFENDER)) {
                continue;
            }
            net.minecraft.world.entity.ai.attributes.AttributeInstance range = enemy.getAttribute(Attributes.FOLLOW_RANGE);
            if (range == null) {
                continue;
            }
            double distMe = enemy.distanceToSqr(this);
            if (distMe < range.getValue() * range.getValue()) {
                net.minecraft.world.entity.LivingEntity current = enemy.getTarget();
                if (current == null) {
                    enemy.setTarget(this);
                } else if (distMe < enemy.distanceToSqr(current)) {
                    enemy.setTarget(this);
                } else if (this.hasVillage() && !this.getVillage().isInStructure(this.blockPosition())
                        && this.getVillage().isInStructure(current.blockPosition())) {
                    enemy.setTarget(this);
                }
            }
        }
    }

    @Override
    public void setLastHurtByMob(@Nullable net.minecraft.world.entity.LivingEntity target) {
        if (target instanceof Player) {
            return;
        }
        super.setLastHurtByMob(target);
        if (this.hasVillage() && target != null) {
            this.getVillage().addOrRenewEnemy(target, 5);
        }
    }

    public void unequipActionItem(ItemStack actionItem) {
        if (actionItem != null && actionItem.getItem() == this.getItemBySlot(EquipmentSlot.MAINHAND).getItem()) {
            this.unequipActionItem();
        }
    }

    protected boolean canVillagerPickupItem(ItemStack itemIn) {
        return false;
    }

    protected ItemStack modifyPickUpStack(ItemStack itemStack) {
        return itemStack;
    }

    /** Picks up every wanted item lying within `grow` blocks (port of pickupItems). */
    /** Turns body and head toward a point (port of faceLocation); used by work animations. */
    public void faceLocation(double x, double z) {
        float yaw = (float) (Mth.atan2(z - this.getZ(), x - this.getX()) * (180.0 / Math.PI)) - 90.0F;
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setYBodyRot(yaw);
        this.yBodyRotO = yaw;
        this.setYHeadRot(yaw);
        this.yHeadRotO = yaw;
    }

    public void pickupItems(int grow) {
        this.pickupItems(grow, 3);
    }

    public void pickupItems(int grow, int vertical) {
        for (ItemEntity itemEntity : this.level().getEntitiesOfClass(ItemEntity.class, this.getBoundingBox().inflate((double) grow, (double) vertical, (double) grow))) {
            if (!itemEntity.isRemoved() && !itemEntity.getItem().isEmpty() && !itemEntity.hasPickUpDelay()) {
                this.pickUpItem(itemEntity);
            }
        }
    }

    /** Damages a tool; tools that did not come from the village wear out five times faster (as in the original). */
    public void damageItem(ItemStack itemStack, int amount) {
        int itemDamage = VillageItemTags.isTaggedItem(itemStack, ItemTagType.VILLAGER) ? amount : amount * 5;
        ItemStack oldItem = null;
        if (itemStack.getDamageValue() + itemDamage >= itemStack.getMaxDamage()) {
            oldItem = itemStack.copy();
        }
        itemStack.hurtAndBreak(itemDamage, this, e -> { });
        if (itemStack.isEmpty() && oldItem != null) {
            this.onInventoryUpdated(oldItem);
        }
    }

    @Override
    public boolean wantsToPickUp(ItemStack stack) {
        return this.canVillagerPickupItem(stack) && VillagerInventory.canVillagerSee(stack);
    }

    @Override
    protected void pickUpItem(ItemEntity itemEntity) {
        ItemStack itemStack = itemEntity.getItem();
        if (this.canVillagerPickupItem(itemStack) && VillagerInventory.canVillagerSee(itemStack)) {
            ItemStack modStack = this.modifyPickUpStack(itemStack.copy());
            if (!modStack.isEmpty()) {
                ItemStack leftOver = this.villagerInventory.addItem(modStack);
                if (leftOver.isEmpty()) {
                    itemEntity.discard();
                } else {
                    int taken = modStack.getCount() - leftOver.getCount();
                    int newCount = itemStack.getCount() - taken;
                    if (newCount <= 0) {
                        itemEntity.discard();
                    } else {
                        itemStack.setCount(newCount);
                    }
                }
            }
        }
    }

    @Override
    public void die(DamageSource cause) {
        if (!this.level().isClientSide && this.hasVillage() && this.getBedPos() != null) {
            int happyMod = -25;
            if (this.getProfessionType() == ProfessionType.CHILD) {
                happyMod *= 2;
            }
            for (EntityVillagerTek v : this.level().getEntitiesOfClass(EntityVillagerTek.class, this.getBoundingBox().inflate(200.0), p -> p != this)) {
                if (v.getVillage() == this.getVillage() && v.getBedPos() != null && !v.isSleeping()) {
                    v.modifyHappy(happyMod - this.getRandom().nextInt(15));
                }
            }
        }
        if (this.hasVillage() && this.isRole(VillagerRole.VILLAGER)) {
            this.getVillage().reportVillagerDeath(this, cause);
        }
        super.die(cause);
        if (!this.level().isClientSide) {
            this.dropAllItems();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        this.freeChair();
        this.detachVillage();
        super.remove(reason);
    }

    private void dropAllItems() {
        for (int i = 0; i < this.villagerInventory.getContainerSize(); i++) {
            ItemStack itemStack = this.villagerInventory.getItem(i);
            if (!itemStack.isEmpty()) {
                this.spawnAtLocation(itemStack, 0.5F);
            }
        }
        this.villagerInventory.clearContent();
    }

    // ---- Home / sleep / movement ----

    public enum MovementMode {
        WALK(1.0F), SKIP(1.1F), RUN(1.4F), SULK(0.7F);

        public final float speedMult;

        MovementMode(float speedMult) {
            this.speedMult = speedMult;
        }
    }

    protected int genOffset(int range) {
        return this.getRandom().nextInt(range) - range / 2;
    }

    /** True once every 15-24 ticks; spreads the cost of goal checks. */
    public boolean isAITick() {
        if (this.aiTick < 0) {
            this.aiReset = true;
            return true;
        }
        return false;
    }

    public MovementMode getMovementMode() {
        return this.movementMode;
    }

    public void setMovementMode(MovementMode mode) {
        this.movementMode = mode;
    }

    public MovementMode getDefaultMovement() {
        return this.getHappy() < this.getMaxHappy() / 5 ? MovementMode.SULK : MovementMode.WALK;
    }

    public float getAIMoveSpeed() {
        // Navigation multiplies this by the MOVEMENT_SPEED attribute (0.4): 0.75 -> 0.30 blocks/tick-factor for WALK.
        float baseSpeed = 0.75F * this.movementMode.speedMult;
        int blessed = this.getBlessed();
        return blessed > 0 ? (float) (baseSpeed * (1.05 + blessed * 0.002)) : baseSpeed;
    }

    /** Called by move-to goals about every 40 ticks while walking. */
    public void updateMovement(boolean arrived) {
        if (this.random.nextInt(HUNGER_DRAIN_ODDS) == 0) {
            this.modifyHunger(-1);
        }
        if (!arrived && this.hasVillage() && this.getRandom().nextInt(20) == 0) {
            this.addVillagerPosition();
        }
    }

    public void resetMovement() {
        this.getNavigation().stop();
    }

    public BlockPos getBedPos() {
        return this.bedPos;
    }

    public void setHome(BlockPos bedPos, BlockPos homeFrame) {
        this.bedPos = bedPos;
        this.homeFrame = homeFrame;
    }

    public void clearHome() {
        this.bedPos = null;
        this.homeFrame = null;
    }

    /** Keeps only the home building; the bed is claimed again by bedCheck. */
    public void copyHomeFrom(EntityVillagerTek source) {
        this.bedPos = null;
        this.homeFrame = source.homeFrame != null ? source.homeFrame : (source.getHome() != null ? source.getHome().getFramePos() : null);
    }

    public boolean hasHome() {
        return this.hasVillage() && this.homeFrame != null;
    }

    public VillageStructureHome getHome() {
        if (!this.hasHome()) {
            return null;
        }
        VillageStructure struct = this.village.getStructureFromFrame(this.homeFrame);
        return struct instanceof VillageStructureHome home ? home : null;
    }

    protected void bedCheck() {
        if (!this.hasVillage()) {
            return;
        }
        if (this.bedPos != null && this.bedHeldByOther()) {
            this.clearHome();
        }
        if (this.bedPos != null && this.homeFrame != null) {
            VillageStructureHome home = this.getHome();
            if (home != null && !home.canVillagerSleep(this)) {
                this.clearHome();
            } else if (home != null) {
                home.claimResident(this);
            }
        }
        if (this.bedPos == null) {
            if (this.homeFrame != null) {
                VillageStructureHome home = this.getHome();
                if (home != null) {
                    if (home.canVillagerSleep(this) && !home.isFull()) {
                        this.homeFrame = null;
                        home.addResident(this);
                    } else {
                        this.clearHome();
                    }
                } else if (this.tickCount > 200) {
                    this.clearHome();
                }
            } else {
                VillageStructureHome home = this.village.getAvailableHome(this);
                if (home != null) {
                    home.addResident(this);
                }
            }
        }
    }

    /**
     * Another villager holds the same bed (two in one bed). One keeps it: a sleeper beats a non-sleeper,
     * otherwise the lower entity id. The loser drops its bed and bedCheck gives it another.
     */
    private boolean bedHeldByOther() {
        int mine = this.isSleeping() ? 0 : 1;
        for (EntityVillagerTek o : this.level().getEntitiesOfClass(EntityVillagerTek.class, this.getBoundingBox().inflate(64.0, 32.0, 64.0))) {
            if (o != this && o.isAlive() && this.bedPos.equals(o.bedPos)) {
                int theirs = o.isSleeping() ? 0 : 1;
                if (theirs < mine || (theirs == mine && o.getId() < this.getId())) {
                    return true;
                }
            }
        }
        return false;
    }

    public boolean shouldSleep() {
        return this.isSleepingTime() || !this.isRole(VillagerRole.DEFENDER) && this.getHealth() < this.getMaxHealth() * 0.5F;
    }

    public boolean isSleepingTime() {
        return Village.isTimeOfDay(this.level(), SLEEP_START_TIME + this.sleepOffset + (this.wantsTavern() ? 4000 : 0), SLEEP_END_TIME + this.sleepOffset);
    }

    /** The bed (foot block) still exists with its head part. */
    public boolean isBedValid() {
        if (this.bedPos == null || !this.level().hasChunkAt(this.bedPos)) {
            return false;
        }
        BlockState state = this.level().getBlockState(this.bedPos);
        return state.getBlock() instanceof BedBlock && state.getValue(BedBlock.PART) == BedPart.FOOT
                && this.level().getBlockState(this.bedPos.relative(state.getValue(BedBlock.FACING))).getBlock() instanceof BedBlock;
    }

    /** Lies down on the bed. Safe to call repeatedly (re-centres on the bed). */
    public void onStartSleep() {
        BlockState state = this.level().getBlockState(this.bedPos);
        Direction dir = state.getValue(BedBlock.FACING);
        BlockPos head = this.bedPos.relative(dir);
        if (!this.isSleeping()) {
            this.getNavigation().stop();
            this.startSleeping(head);
        }
        // The renderer shifts a sleeper back from the pillow by its eye height, so stand just inside the head block.
        Vec3 sleepPos = new Vec3(head.getX() + 0.5 + dir.getStepX() * 0.25, head.getY() + SLEEP_Y,
                head.getZ() + 0.5 + dir.getStepZ() * 0.25);
        if (this.position().distanceToSqr(sleepPos) > 0.05) {
            this.setPos(sleepPos);
            this.setDeltaMovement(Vec3.ZERO);
        }
    }

    @Nullable
    @Override
    protected net.minecraft.sounds.SoundEvent getAmbientSound() {
        return this.isSleeping() && this.getRandom().nextInt(2) == 0 ? ModSoundEvents.villagerSleep.get() : null;
    }

    public void onStopSleep() {
        if (this.isSleeping()) {
            if (!this.isSleepingTime()) {
                // TODO: checkSpawnHeart (children)
                this.modifyHappy(this.getRandom().nextInt(20) + 10);
            }
            this.stopSleeping();
        }
    }

    // ---- Work time / sitting ----

    public int getIdle() {
        return this.idle;
    }

    public void setIdle(int idle) {
        this.idle = idle;
    }

    public boolean isWorkTime() {
        return Village.isTimeOfDay(this.level(), WORK_START_TIME, WORK_END_TIME, this.sleepOffset) && !this.level().isRaining();
    }

    public VillageStructure getCurrentStructure() {
        return this.hasVillage() ? this.getVillage().getStructure(this.blockPosition()) : null;
    }

    public boolean isSitting() {
        return this.entityData.get(SITTING);
    }

    public double getSitOffset() {
        return 0.0;
    }

    /** Sits on the chair at `chair`, looking along `dir`. */
    public void onStartSit(BlockPos chair, Direction dir) {
        this.sitChair = chair;
        this.getNavigation().stop();
        this.entityData.set(SITTING, true);
        float yaw = dir.toYRot();
        this.setYRot(yaw);
        this.yRotO = yaw;
        this.setYBodyRot(yaw);
        this.yBodyRotO = yaw;
        this.setYHeadRot(yaw);
        this.yHeadRotO = yaw;
    }

    private void endBeerCheer() {
        if (this.getItemBySlot(EquipmentSlot.MAINHAND).is(ModItems.BEER.get())) {
            this.unequipActionItem();
        }
    }

    public void onStopSit() {
        this.stopServerAnimation("villager_sit_cheer");
        this.endBeerCheer();
        this.entityData.set(SITTING, false);
        this.sitChair = null;
    }

    /** Releases the chair claim when the villager disappears while sitting. */
    private void freeChair() {
        if (this.sitChair != null && this.hasVillage()) {
            VillageStructure struct = this.village.getStructure(this.sitChair);
            if (struct != null) {
                struct.vacateSpecialBlock(this.sitChair);
            }
        }
        this.sitChair = null;
    }

    @Override
    public boolean isNoGravity() {
        return this.isSitting() || super.isNoGravity();
    }

    @Override
    public boolean isPushable() {
        return !this.isSitting() && !this.isSleeping() && super.isPushable();
    }

    // ---- Hunger ----

    public final int getMaxHunger() {
        return (int) this.getAttributeValue(ModAttributes.MAX_HUNGER.get());
    }

    public int getHunger() {
        return this.entityData.get(HUNGER);
    }

    public void setHunger(int hunger) {
        if (this.isRole(VillagerRole.VILLAGER)) {
            this.entityData.set(HUNGER, Mth.clamp(hunger, 0, this.getMaxHunger()));
            // TODO: hungry thought bubble
        }
    }

    public void modifyHunger(int delta) {
        if (delta >= 0 || !this.hasVillage() || this.getVillage().hasStructure(VillageStructureType.STORAGE)) {
            this.setHunger(this.getHunger() + delta);
        }
    }

    public void modifyHungerDelay(int delta, int ticks) {
        this.addJob(new TickJob(ticks, 0, false, () -> this.modifyHunger(delta)));
    }

    public boolean isHungry() {
        return this.getHunger() < 30;
    }

    /** Villagers start looking for food at this hunger level (earlier than isHungry so they eat regularly). */
    public boolean wantsToEat() {
        return this.getHunger() < EAT_BELOW;
    }

    public boolean isStarving() {
        return this.getHunger() <= 0;
    }

    // ---- Happy ----

    public final int getMaxHappy() {
        return (int) this.getAttributeValue(ModAttributes.MAX_HAPPY.get());
    }

    public int getHappy() {
        return this.entityData.get(HAPPY);
    }

    /** Returns the real change applied. */
    public int setHappy(int happy) {
        int prev = this.getHappy();
        this.entityData.set(HAPPY, Mth.clamp(happy, 0, this.getMaxHappy()));
        return this.getHappy() - prev;
    }

    public void modifyHappy(int delta) {
        if (delta > 0) {
            this.level().broadcastEntityEvent(this, (byte) 14);
            if (this.getRandom().nextInt(6) == 0 && !this.isSleeping()) {
                this.playSound(ModSoundEvents.villagerHappy.get(), this.getSoundVolume(), this.getVoicePitch());
            }
        } else if (delta < 0) {
            this.level().broadcastEntityEvent(this, (byte) 13);
            if (this.getRandom().nextInt(2) == 0 && !this.isSleeping()) {
                this.playSound(ModSoundEvents.villagerAngry.get(), this.getSoundVolume(), this.getVoicePitch());
            }
        }
        int realChange = this.setHappy(this.getHappy() + delta);
        if (this.hasVillage() && realChange != 0) {
            this.getVillage().trackHappy(realChange);
        }
    }

    /** At most one sadness hit every 50-150 ticks, with a short random delay. */
    public void throttledSadness(int delta) {
        if (this.lastSadTick > this.lastSadThrottle && this.getRandom().nextBoolean()) {
            this.addJob(new TickJob(20, 60, false, () -> this.modifyHappy(delta)));
            this.lastSadTick = 0;
            this.lastSadThrottle = 50 + this.getRandom().nextInt(100);
        }
    }

    /** Penalty when entering a structure that is over its villager density. */
    protected void crowdingCheck() {
        if (this.isSleeping()) {
            return;
        }
        VillageStructure struct = this.getCurrentStructure();
        if (struct != this.lastCrowdCheck) {
            this.lastCrowdCheck = struct;
            if (struct != null) {
                float crowdFactor = struct.getCrowdedFactor();
                if (crowdFactor > 0.0F) {
                    // TODO: CROWDED thought bubble
                    this.modifyHappy((int) (-5.0F * crowdFactor));
                }
            }
        }
    }

    protected boolean hasTavern() {
        return this.hasVillage() && this.getVillage().hasStructure(VillageStructureType.TAVERN);
    }

    public boolean wantsTavern() {
        if (this.getHappy() < 100 && this.hasTavern()) {
            return this.isWorkTime() || this.getHappy() >= 70 && !this.wantsTavern ? this.getHappy() < 10 : true;
        }
        return false;
    }

    protected void randomizeGoals() {
        // TODO: wantsLearning (needs the library/book goals)
        this.wantsTavern = this.getRandom().nextInt(10) < 3;
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        float before = this.getHealth();
        if (!super.hurt(source, amount)) {
            return false;
        }
        if (!this.level().isClientSide && before - this.getHealth() > 0.0F) {
            if (!this.isRole(VillagerRole.DEFENDER)) {
                this.modifyHappy(-8);
            }
            // TODO: village.reportVillagerDamage (not ported yet)
            if (this.isSleeping()) {
                this.onStopSleep();
            }
        }
        return true;
    }

    /** Raises a beer in a sit-cheer animation, then gains happiness (port of cheerBeer). */
    public void cheerBeer(int happy) {
        int offset = this.getRandom().nextInt(25);
        if (!"villager_sit_cheer".equals(this.getActionAnim())) {
            if (this.isSitting()) {
                this.addJob(new TickJob(offset, 0, false, () -> {
                    if (this.isSitting()) {
                        this.playServerAnimation("villager_sit_cheer");
                    }
                }));
                this.addJob(new TickJob(8 + offset, 0, false, () -> {
                    if (this.isSitting()) {
                        this.equipActionItem(new ItemStack(ModItems.BEER.get()));
                    }
                }));
                this.addJob(new TickJob(52 + offset, 0, false, () -> this.endBeerCheer()));
                this.addJob(new TickJob(58 + offset, 0, false, () -> this.stopServerAnimation("villager_sit_cheer")));
            }
            this.addJob(new TickJob(10 + offset * 2, 0, false,
                    () -> this.playSound(ModSoundEvents.villagerHappy.get(), 1.2F, this.getRandom().nextFloat() * 0.4F + 0.8F)));
            this.addJob(new TickJob(40, 0, false, () -> this.modifyHappy(happy)));
        }
    }

    public static java.util.function.Function<EntityVillagerTek, VillageStructure> findLocalTavern() {
        return p -> p.hasVillage() ? p.getVillage().getNearestStructure(VillageStructureType.TAVERN, p.blockPosition()) : null;
    }

    public void modifyHappyDelay(int delta, int ticks) {
        this.addJob(new TickJob(ticks, 0, false, () -> this.modifyHappy(delta)));
    }

    // ---- Intelligence ----

    public final int getMaxIntelligence() {
        return (int) this.getAttributeValue(ModAttributes.MAX_INTELLIGENCE.get());
    }

    public int getIntelligence() {
        return Math.max(this.entityData.get(INTELLIGENCE), 1);
    }

    public void setIntelligence(int intel) {
        this.entityData.set(INTELLIGENCE, Mth.clamp(intel, 1, this.getMaxIntelligence()));
    }

    public void addIntelligence(int delta) {
        if (delta > 0 && this.getIntelligence() < 100 && this.getRandom().nextInt(100) * 2 > this.getIntelligence()) {
            this.setIntelligence(this.getIntelligence() + delta);
            // TODO: book thought, wantsLearning--
        }
    }

    public void addIntelligenceDelay(int delta, int ticks) {
        this.addJob(new TickJob(ticks, 0, false, () -> this.addIntelligence(delta)));
    }

    // ---- Skills ----

    public int getBlessed() {
        return this.entityData.get(BLESSED);
    }

    /** Cleric's bless (the 1.12.2 potion): adds `strength` to this villager's skill and a little speed for `ticks`. */
    public void bless(int strength, int ticks) {
        if (!this.level().isClientSide) {
            this.entityData.set(BLESSED, Math.max(0, strength));
            this.blessTicks = ticks;
        }
    }

    private boolean hasFloor(BlockPos pos) {
        BlockPos below = pos.below();
        return !this.level().getBlockState(below).getCollisionShape(this.level(), below).isEmpty();
    }

    /**
     * Safety net for villagers that fall out of the world: remembers the last solid spot they stood on and, if they sink
     * below the world, logs what they were doing and puts them back instead of letting them die in the void.
     */
    private void fallGuard() {
        double dy = this.getY() - this.yo;
        if ((dy < -4.5 || this.getDeltaMovement().y < -1.0) && this.tickCount - this.lastFallLog > 20) {
            this.lastFallLog = this.tickCount;
            net.tangotek.tektopia.Tektopia.LOGGER.warn(
                    "[FALL-DEBUG] {} {} {} dy={} y={} (prev {}) vel={} onGround={} noPhysics={} noGravity={} sitting={} sleeping={} passenger={} pose={} anim='{}' feet={} below={} lastSafe={} goals={}",
                    dy < -4.5 ? "SUDDEN-DROP" : "FREE-FALL", this.getProfessionType().name, this.getId(), dy, this.getY(), this.yo,
                    this.getDeltaMovement(), this.onGround(), this.noPhysics, this.isNoGravity(), this.isSitting(), this.isSleeping(),
                    this.isPassenger(), this.getPose(), this.getActionAnim(),
                    this.level().getBlockState(this.blockPosition()), this.level().getBlockState(this.blockPosition().below()),
                    this.lastSafePos, this.goalSelector.getRunningGoals().map(w -> w.getGoal().getClass().getSimpleName()).toList());
        }
        if (this.onGround() && this.tickCount % 10 == 0 && this.hasFloor(this.blockPosition())) {
            this.lastSafePos = this.blockPosition();
        }
        if (this.getY() < this.level().getMinBuildHeight() - 4) {
            BlockPos target = null;
            for (BlockPos c : new BlockPos[]{this.lastSafePos, this.hasVillage() ? this.getVillage().getLastVillagerPos() : null}) {
                if (c != null && this.hasFloor(c)) {
                    target = c;
                    break;
                }
            }
            net.tangotek.tektopia.Tektopia.LOGGER.warn("[FALL-DEBUG] {} {} fell out of the world at {} lastSafe={} (floor now: {} / {}) goals={} rescue={}",
                    this.getProfessionType().name, this.getId(), this.blockPosition(), this.lastSafePos,
                    this.lastSafePos == null ? "-" : this.level().getBlockState(this.lastSafePos.below()),
                    this.lastSafePos == null ? "-" : this.level().getBlockState(this.lastSafePos),
                    this.goalSelector.getRunningGoals().map(w -> w.getGoal().getClass().getSimpleName()).toList(), target);
            if (target != null) {
                this.getNavigation().stop();
                this.setDeltaMovement(Vec3.ZERO);
                this.fallDistance = 0.0F;
                this.teleportTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5);
            }
        }
    }

    private void tickBless() {
        if (this.blessTicks > 0 && --this.blessTicks == 0) {
            this.entityData.set(BLESSED, 0);
        }
    }

    public int getSkill(ProfessionType pt) {
        int skill = this.getBaseSkill(pt);
        if (pt == this.getProfessionType()) {
            skill += this.getBlessed();
        }
        return Math.min(skill, 100);
    }

    public int getBaseSkill(ProfessionType pt) {
        return Math.min(this.entityData.get(SKILLS.get(pt)), 100);
    }

    public int getSkillLerp(ProfessionType pt, int min, int max) {
        return min < max
                ? (int) Mth.clampedLerp((double) min, (double) max, (double) this.getSkill(pt) / 100.0)
                : (int) Mth.clampedLerp((double) max, (double) min, (100.0 - (double) this.getSkill(pt)) / 100.0);
    }

    public void setSkill(ProfessionType pt, int val) {
        this.entityData.set(SKILLS.get(pt), Mth.clamp(val, 0, 100));
    }

    public void incrementSkill(ProfessionType pt) {
        this.setSkill(pt, this.getBaseSkill(pt) + 1);
        this.skillUpdated(pt);
        // TODO: profession token thought, nearby children learn
    }

    protected void skillUpdated(ProfessionType pt) {
    }

    public void tryAddSkill(ProfessionType pt, int chance) {
        if (this.level().isClientSide) {
            return;
        }
        double skill = (double) this.getBaseSkill(pt);
        if (skill < 100.0) {
            double intel = Math.max((double) this.getIntelligence(), 5.0);
            double gapMod = 1.0 / Math.pow(skill / intel, 2.0);
            double intCheck = Math.min(gapMod * 0.2, 1.0);
            double rollModded = this.getRandom().nextDouble() * (double) SKILL_RATE / 100.0;
            if (rollModded <= intCheck && this.getRandom().nextInt(chance) == 0) {
                this.incrementSkill(pt);
            }
        }
    }

    // ---- AI filters (per-villager toggles shown in the AI screen) ----

    public List<String> getAIFilters() {
        return AIFilters.forProfession(this.professionType);
    }

    public boolean isAIFilterEnabled(String filterName) {
        return !(",".concat(this.entityData.get(DISABLED_FILTERS)).concat(",")).contains("," + filterName + ",");
    }

    public void setAIFilter(String filterName, boolean enabled) {
        if (!this.getAIFilters().contains(filterName)) {
            return;
        }
        List<String> disabled = new ArrayList<>();
        for (String f : this.getAIFilters()) {
            if (f.equals(filterName) ? !enabled : !this.isAIFilterEnabled(f)) {
                disabled.add(f);
            }
        }
        this.entityData.set(DISABLED_FILTERS, String.join(",", disabled));
    }

    public boolean isAITick(String aiFilter) {
        return this.isAITick() && this.isAIFilterEnabled(aiFilter);
    }

    // ---- Interaction ----

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).is(Items.NAME_TAG)) {
            return InteractionResult.PASS;
        }
        // TODO: profession token conversion (needs ItemProfessionToken.createVillager)
        if (!this.level().isClientSide && player instanceof ServerPlayer sp) {
            NetworkHooks.openScreen(sp,
                    new SimpleMenuProvider((id, inv, p) -> new ContainerVillager(id, inv, this), this.getDisplayName()),
                    buf -> buf.writeVarInt(this.getId()));
            this.getNavigation().stop();
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    // ---- NBT ----

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("happy", this.getHappy());
        tag.putInt("hunger", this.getHunger());
        tag.putInt("intelligence", this.getIntelligence());
        for (ProfessionType pt : SKILLS.keySet()) {
            if (pt.canCopy) {
                tag.putInt(pt.name, this.getBaseSkill(pt));
            }
        }
        tag.putString("aiDisabled", this.entityData.get(DISABLED_FILTERS));
        tag.putInt("blessTicks", this.blessTicks);
        tag.putInt("blessed", this.getBlessed());
        tag.putBoolean("hasHome", this.homeFrame != null);
        if (this.homeFrame != null) {
            tag.put("homeFrame", NbtUtils.writeBlockPos(this.homeFrame));
        }
        this.villagerInventory.writeNBT(tag);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // A sitting villager is saved with NoGravity=true (isNoGravity() is overridden); without this reset it floats forever after a reload.
        this.setNoGravity(false);
        this.setHappy(tag.getInt("happy"));
        this.setHunger(tag.getInt("hunger"));
        this.setIntelligence(tag.getInt("intelligence"));
        for (ProfessionType pt : SKILLS.keySet()) {
            if (pt.canCopy) {
                this.setSkill(pt, tag.getInt(pt.name));
            }
        }
        this.entityData.set(DISABLED_FILTERS, tag.getString("aiDisabled"));
        this.blessTicks = tag.getInt("blessTicks");
        this.entityData.set(BLESSED, this.blessTicks > 0 ? tag.getInt("blessed") : 0);
        if (tag.getBoolean("hasHome") && tag.contains("homeFrame")) {
            this.homeFrame = NbtUtils.readBlockPos(tag.getCompound("homeFrame"));
        }
        this.villagerInventory.readNBT(tag);
    }

    @Override
    public boolean removeWhenFarAway(double distanceSq) {
        return false;
    }
}
