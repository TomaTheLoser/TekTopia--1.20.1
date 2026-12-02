package net.tangotek.tektopia.entities;

import java.util.List;
import java.util.function.Function;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.MobType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tier;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.entities.ai.CraftItemsGoal;
import net.tangotek.tektopia.entities.ai.EatGoldenAppleGoal;
import net.tangotek.tektopia.entities.ai.GuardSaluteGoal;
import net.tangotek.tektopia.entities.ai.GuardSlamGoal;
import net.tangotek.tektopia.entities.ai.PracticeTargetGoal;
import net.tangotek.tektopia.entities.ai.GenericMoveGoal;
import net.tangotek.tektopia.entities.ai.GuardMeleeGoal;
import net.tangotek.tektopia.entities.ai.PatrolGuardPostGoal;
import net.tangotek.tektopia.entities.ai.PickUpItemGoal;
import net.tangotek.tektopia.entities.ai.ProtectVillageGoal;
import net.tangotek.tektopia.entities.crafting.Recipe;
import net.tangotek.tektopia.storage.ItemDesire;
import net.tangotek.tektopia.storage.UpgradeEquipment;
import net.tangotek.tektopia.tickjob.TickJob;
import net.tangotek.tektopia.structures.VillageStructureBarracks;
import net.tangotek.tektopia.structures.VillageStructureType;

/**
 * Guard: fights hostile mobs the village reports, patrols the village and guard posts, and wears the best
 * armor and sword it can get. The weapon is kept in {@link #weapon} (not the hand) so that work items shown
 * in the hand never replace it. One guard per village can be the captain (courage aura, saluted by the others).
 */
public class EntityGuard extends EntityProfession {
    private static final List<Recipe> CRAFT_SET = buildCraftSet();
    private static final EntityDataAccessor<Boolean> CAPTAIN = SynchedEntityData.defineId(EntityGuard.class, EntityDataSerializers.BOOLEAN);
    private ItemStack weapon = ItemStack.EMPTY;
    private int wantsPractice = 0;
    private int courageChance = 1;

    public EntityGuard(EntityType<? extends EntityProfession> type, Level level) {
        super(type, level, ProfessionType.GUARD);
        this.getDesireSet().addItemDesire(new ItemDesire(Items.GOLDEN_APPLE, 1, 1, 1, null));
        this.getDesireSet().addItemDesire(new UpgradeEquipment("Weapon", getBestWeapon(this), EquipmentSlot.MAINHAND, null));
        this.getDesireSet().addItemDesire(new UpgradeEquipment("ArmorFeet", getBestArmor(this, EquipmentSlot.FEET), EquipmentSlot.FEET, null));
        this.getDesireSet().addItemDesire(new UpgradeEquipment("ArmorHead", getBestArmor(this, EquipmentSlot.HEAD), EquipmentSlot.HEAD, null));
        this.getDesireSet().addItemDesire(new UpgradeEquipment("ArmorChest", getBestArmor(this, EquipmentSlot.CHEST), EquipmentSlot.CHEST, null));
        this.getDesireSet().addItemDesire(new UpgradeEquipment("ArmorLegs", getBestArmor(this, EquipmentSlot.LEGS), EquipmentSlot.LEGS, null));
        CRAFT_SET.forEach(r -> this.getDesireSet().addRecipeDesire(r));
        this.skillUpdated(ProfessionType.GUARD);
        if (!level.isClientSide) {
            this.addJob(new TickJob(320, 160, true, () -> {
                if (this.isAlive()) {
                    this.setHealth(this.getHealth() + 1.0F);
                }
            }));
            this.randomizeGoals();
        }
    }

    public static AttributeSupplier.Builder createGuardAttributes() {
        return EntityVillagerTek.createAttributes().add(Attributes.ATTACK_DAMAGE, 1.0);
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        this.goalSelector.addGoal(49, new EatGoldenAppleGoal(this));
        this.goalSelector.addGoal(49, new GuardSlamGoal(this, 3.0));
        this.goalSelector.addGoal(49, new GuardMeleeGoal(this));
        this.goalSelector.addGoal(50, new GuardSaluteGoal(this));
        this.goalSelector.addGoal(50, new CraftItemsGoal(this, CRAFT_SET, "villager_craft", 80,
                VillageStructureType.STORAGE, Blocks.CRAFTING_TABLE, p -> p.isWorkTime() && !hasWeapon(p)));
        this.goalSelector.addGoal(50, new PickUpItemGoal(this,
                List.of(new PickUpItemGoal.PickUpData(s -> s.is(Items.EMERALD), 60, "pickup_emeralds")), 1));
        this.goalSelector.addGoal(50, new PatrolGuardPostGoal(this,
                p -> p.hasVillage() && p.isWorkTime() && hasWeapon(p), 8));
        // Walk to where villagers were last seen.
        this.goalSelector.addGoal(50, new GenericMoveGoal(this,
                p -> p.isWorkTime() && hasWeapon(p) && p.getRandom().nextInt(10) == 0,
                p -> p.getVillage().getLastVillagerPos()) {
            @Override
            protected void updateMovementMode() {
                this.villager.setMovementMode(this.villager.getDefaultMovement());
            }
        });
        this.targetSelector.addGoal(1, new HurtByTargetGoal(this).setAlertOthers());
        this.targetSelector.addGoal(2, new ProtectVillageGoal(this, p -> !p.isSleeping()));
        this.targetSelector.addGoal(3, new PracticeTargetGoal(this, p -> p.isWorkTime() && p.wantsPractice() > 0));
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(CAPTAIN, false);
    }

    // ---- Captain ----

    public boolean isCaptain() {
        return this.entityData.get(CAPTAIN);
    }

    /** Making a guard captain demotes the village's previous captain. */
    public void setCaptain(boolean captain) {
        this.entityData.set(CAPTAIN, captain);
        if (captain && this.hasVillage()) {
            this.level().getEntitiesOfClass(EntityGuard.class, this.getVillage().getAABB().inflate(50.0),
                    g -> g != this && g.isCaptain() && g.getVillage() == this.getVillage()).forEach(g -> g.setCaptain(false));
        }
    }

    /** Captain token: promotes this guard. False when it already is the captain or has no village. */
    public boolean makeCaptain() {
        if (this.isCaptain() || !this.hasVillage()) {
            return false;
        }
        this.setCaptain(true);
        this.modifyHappy(100);
        this.playSound(SoundEvents.EVOKER_CAST_SPELL, 1.0F, 1.0F);
        return true;
    }

    @Override
    public Component getDisplayName() {
        Component name = super.getDisplayName();
        return this.isCaptain() ? Component.translatable("title.captain").append(" ").append(name) : name;
    }

    // ---- Recipes ----

    private static List<Recipe> buildCraftSet() {
        Recipe sword = new Recipe(ProfessionType.GUARD, "craft_wooden_sword", 3, new ItemStack(Items.WOODEN_SWORD),
                List.of(new Recipe.Need("logs", s -> s.is(ItemTags.LOGS), 1)), 1, 1,
                v -> v.getSkillLerp(ProfessionType.GUARD, 12, 3), 1, v -> !hasWeapon(v)) {
            @Override
            public ItemStack craft(EntityVillagerTek villager) {
                ItemStack result = super.craft(villager);
                if (result != null) {
                    villager.modifyHappy(-5);
                }
                return result;
            }
        };
        return List.of(sword);
    }

    // ---- Practice ----

    @Override
    protected void randomizeGoals() {
        super.randomizeGoals();
        this.wantsPractice = 0;
        if (this.getRandom().nextInt(2) == 0) {
            this.wantsPractice = this.getRandom().nextInt(10) + 15;
        }
    }

    /** Swings left before this guard is done practicing on armor stands (0 once its skill reaches its intelligence). */
    public int wantsPractice() {
        return this.getSkill(ProfessionType.GUARD) < this.getIntelligence() ? this.wantsPractice : 0;
    }

    /** Hostile mobs and armor stands: what a ground slam hits. */
    public Predicate<Entity> isSuitableTarget() {
        return e -> this.isHostile().test(e) || e instanceof ArmorStand;
    }

    /** Called by the melee goal when a swing lands: skill gain and the captain's courage aura. */
    public void onMeleeHit(LivingEntity target) {
        this.tryAddSkill(ProfessionType.GUARD, target instanceof ArmorStand ? 4 : 1);
        if (this.isCaptain() && this.isHostile().test(target)) {
            if (this.courageChance > 0 && this.getRandom().nextInt(this.courageChance) == 0) {
                CaptainAura.start(this);
                this.playSound(ModSoundEvents.courageAura.get(), 1.0F, 1.0F);
                this.courageChance += 6;
            } else {
                this.courageChance = Math.max(this.courageChance - 1, 1);
            }
        }
    }

    // ---- Spawn / stats ----

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        this.getInventory().addItem(VillageItemTags.createTaggedItem(Items.WOODEN_SWORD, ItemTagType.VILLAGER));
        this.equipBestGear();
        this.setHealth(this.getMaxHealth());
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    @Override
    protected void skillUpdated(ProfessionType pt) {
        if (pt == ProfessionType.GUARD) {
            this.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(this.getSkillLerp(ProfessionType.GUARD, 1, 100) / 100.0);
            this.getAttribute(Attributes.MAX_HEALTH).setBaseValue(this.getSkillLerp(ProfessionType.GUARD, 25, 35));
        }
    }

    @Override
    public MovementMode getDefaultMovement() {
        return this.hasVillage() && this.village.enemySeenRecently() ? MovementMode.RUN : super.getDefaultMovement();
    }

    @Override
    public void attachToVillage(Village v) {
        super.attachToVillage(v);
        this.sleepOffset = v.getNextGuardSleepOffset();
    }

    /** Guards prefer a free barracks bed over a house. */
    @Override
    protected void bedCheck() {
        if (this.hasVillage() && this.homeFrame != null) {
            if (!(this.village.getStructureFromFrame(this.homeFrame) instanceof VillageStructureBarracks)) {
                boolean free = this.village.getStructures(VillageStructureType.BARRACKS).stream()
                        .anyMatch(b -> b instanceof VillageStructureBarracks bk && !bk.isFull());
                if (free) {
                    this.clearHome();
                }
            }
        }
        super.bedCheck();
    }

    @Override
    public void onStopSleep() {
        super.onStopSleep();
        this.equipBestGear();
    }

    @Override
    protected boolean canVillagerPickupItem(ItemStack itemIn) {
        return itemIn.is(Items.EMERALD);
    }

    /** An armed guard never runs. */
    @Override
    public boolean isFleeFrom(Entity e) {
        return !this.hasWeapon() && super.isFleeFrom(e);
    }

    // ---- Targets ----

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        super.setTarget(target);
        if (this.hasVillage() && target != null && !(target instanceof ArmorStand)) {
            this.getVillage().addActiveDefender(this);
        }
    }

    /** Switches to a much closer attacker instead of finishing the farther current target. */
    @Override
    public void setLastHurtByMob(@Nullable LivingEntity attacker) {
        super.setLastHurtByMob(attacker);
        LivingEntity current = this.getTarget();
        if (attacker != null && current != null && current != attacker && !(attacker instanceof Player)
                && this.distanceToSqr(current) > this.distanceToSqr(attacker) * 2.0) {
            this.setTarget(attacker);
        }
    }

    // ---- Weapon and armor ----

    public boolean hasWeapon() {
        return !this.weapon.isEmpty();
    }

    public ItemStack getWeapon() {
        return this.weapon;
    }

    public static boolean hasWeapon(EntityVillagerTek villager) {
        return villager instanceof EntityGuard g && g.hasWeapon();
    }

    private void showWeapon() {
        this.setItemSlot(EquipmentSlot.MAINHAND, this.weapon.copy());
    }

    @Override
    protected ItemStack getRestingHandItem() {
        return this.weapon;
    }

    @Override
    public ItemStack getGear(EquipmentSlot slot) {
        return slot == EquipmentSlot.MAINHAND ? this.weapon : super.getGear(slot);
    }

    @Override
    protected void setGear(EquipmentSlot slot, ItemStack stack) {
        if (slot == EquipmentSlot.MAINHAND) {
            this.weapon = stack;
            this.showWeapon();
        } else {
            super.setGear(slot, stack);
        }
    }

    @Override
    public void equipBestGear() {
        this.equipBestGear(EquipmentSlot.CHEST, getBestArmor(this, EquipmentSlot.CHEST));
        this.equipBestGear(EquipmentSlot.LEGS, getBestArmor(this, EquipmentSlot.LEGS));
        this.equipBestGear(EquipmentSlot.FEET, getBestArmor(this, EquipmentSlot.FEET));
        this.equipBestGear(EquipmentSlot.HEAD, getBestArmor(this, EquipmentSlot.HEAD));
        this.equipBestGear(EquipmentSlot.MAINHAND, getBestWeapon(this));
    }

    /** Called after the weapon took damage: swaps in another sword if it broke. */
    public void onWeaponUsed() {
        if (this.weapon.isEmpty()) {
            this.weapon = ItemStack.EMPTY;
            this.equipBestGear(EquipmentSlot.MAINHAND, getBestWeapon(this));
            this.showWeapon();
        }
    }

    public static Function<ItemStack, Integer> getBestWeapon(EntityGuard guard) {
        return p -> {
            if (!(p.getItem() instanceof SwordItem sword)) {
                return -1;
            }
            if (p.isEnchanted() && !guard.isAIFilterEnabled("equip_enchanted_sword")) {
                return -1;
            }
            Tier tier = sword.getTier();
            if ((tier == Tiers.DIAMOND || tier == Tiers.NETHERITE) && !guard.isAIFilterEnabled("equip_diamond_sword")) {
                return -1;
            }
            if (tier == Tiers.IRON && !guard.isAIFilterEnabled("equip_iron_sword")) {
                return -1;
            }
            int score = (int) sword.getDamage();
            score += (int) EnchantmentHelper.getDamageBonus(p, MobType.UNDEFINED);
            score = (score + 1) * 10;
            if (VillageItemTags.isTaggedItem(p, ItemTagType.VILLAGER)) {
                score++;
            }
            return score;
        };
    }

    public static Function<ItemStack, Integer> getBestArmor(EntityGuard guard, EquipmentSlot slot) {
        return p -> {
            if (!(p.getItem() instanceof ArmorItem armor) || armor.getEquipmentSlot() != slot) {
                return -1;
            }
            if (p.isEnchanted() && !guard.isAIFilterEnabled("equip_enchanted_armor")) {
                return -1;
            }
            ArmorMaterial mat = armor.getMaterial();
            if ((mat == ArmorMaterials.DIAMOND || mat == ArmorMaterials.NETHERITE) && !guard.isAIFilterEnabled("equip_diamond_armor")) {
                return -1;
            }
            if (mat == ArmorMaterials.IRON && !guard.isAIFilterEnabled("equip_iron_armor")) {
                return -1;
            }
            if (mat == ArmorMaterials.LEATHER && !guard.isAIFilterEnabled("equip_leather_armor")) {
                return -1;
            }
            // Real attribute values, so modded armor, toughness and knockback resistance all count.
            var mods = p.getAttributeModifiers(slot);
            double def = 0.0;
            double tough = 0.0;
            double kb = 0.0;
            for (var m : mods.get(Attributes.ARMOR)) {
                def += m.getAmount();
            }
            for (var m : mods.get(Attributes.ARMOR_TOUGHNESS)) {
                tough += m.getAmount();
            }
            for (var m : mods.get(Attributes.KNOCKBACK_RESISTANCE)) {
                kb += m.getAmount();
            }
            int prot = EnchantmentHelper.getDamageProtection(List.of(p), guard.damageSources().generic());
            return (int) (def * 10.0 + tough * 5.0 + kb * 100.0) + prot * 10;
        };
    }

    // ---- Combat ----

    @Override
    public boolean doHurtTarget(Entity target) {
        return this.doHurtTarget(target, 1.0);
    }

    public boolean doHurtTarget(Entity target, double knockbackModifier) {
        this.wantsPractice--;
        float damage = (float) this.getAttributeValue(Attributes.ATTACK_DAMAGE);
        damage *= this.getSkillLerp(ProfessionType.GUARD, 100, 200) / 100.0F;
        double knockback = 0.0;
        if (target instanceof LivingEntity living) {
            damage += EnchantmentHelper.getDamageBonus(this.getMainHandItem(), living.getMobType());
            knockback += EnchantmentHelper.getKnockbackBonus(this);
            knockback += this.getSkillLerp(ProfessionType.GUARD, 1, 5) / 10.0;
            knockback *= knockbackModifier;
        }
        boolean hit = target.hurt(this.damageSources().mobAttack(this), damage);
        if (hit) {
            if (knockback > 0.0 && target instanceof LivingEntity living) {
                living.knockback(knockback, Mth.sin(this.getYRot() * ((float) Math.PI / 180F)), -Mth.cos(this.getYRot() * ((float) Math.PI / 180F)));
                this.setDeltaMovement(this.getDeltaMovement().multiply(0.6, 1.0, 0.6));
            }
            int fire = EnchantmentHelper.getFireAspect(this);
            if (fire > 0) {
                target.setSecondsOnFire(fire * 4);
            }
            this.doEnchantDamageEffects(this, target);
            this.setLastHurtMob(target);
        }
        return hit;
    }

    @Override
    public void die(DamageSource cause) {
        ItemStack dropped = this.weapon;
        this.weapon = ItemStack.EMPTY;
        this.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        super.die(cause);
        if (!this.level().isClientSide && !dropped.isEmpty()) {
            this.spawnAtLocation(dropped, 0.5F);
        }
    }

    // ---- NBT ----

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.put("guardWeapon", this.weapon.save(new CompoundTag()));
        tag.putBoolean("captain", this.isCaptain());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.weapon = tag.contains("guardWeapon") ? ItemStack.of(tag.getCompound("guardWeapon")) : ItemStack.EMPTY;
        this.showWeapon();
        this.setCaptain(tag.getBoolean("captain"));
        this.skillUpdated(ProfessionType.GUARD);
    }
}
