package net.tangotek.tektopia.entities;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Village;
import net.tangotek.tektopia.entities.ai.GenericMoveGoal;
import net.tangotek.tektopia.entities.ai.OpenGateGoal;
import net.tangotek.tektopia.entities.ai.UseDoorGoal;
import net.tangotek.tektopia.tickjob.TickJob;

/**
 * Nomad: a visitor with a few skills who wanders the village by day so the player can give it a profession token.
 * It walks back to where it appeared and leaves at night (port of EntityNomad).
 */
public class EntityNomad extends EntityProfession {
    private BlockPos firstCheck = null;
    private BlockPos spawnPos = null;

    public EntityNomad(EntityType<? extends EntityProfession> type, Level level) {
        super(type, level, ProfessionType.NOMAD);
        if (!level.isClientSide) {
            this.addJob(new TickJob(20, 0, false, () -> this.spawnPos = this.blockPosition()));
            this.addJob(new TickJob(100, 0, false, () -> this.firstCheck = this.blockPosition()));
            this.addJob(new TickJob(400, 0, false, this::checkStuck));
            this.addJob(new TickJob(50, 0, true, () -> {
                if (this.isSleepingTime()) {
                    this.discard();
                }
            }));
            this.addJob(new TickJob(300, 100, true, () -> {
                if (!this.hasVillage() || !this.getVillage().isValid()) {
                    this.discard();
                }
            }));
        }
    }

    private void checkStuck() {
        // Close to the town hall is fine (nomads now spawn there): only a nomad that never got moving far out is stuck.
        if (this.hasVillage() && this.firstCheck != null && this.firstCheck.distSqr(this.blockPosition()) < 20.0
                && this.blockPosition().distSqr(this.getVillage().getOrigin()) > 30.0 * 30.0) {
            this.getVillage().sendChatMessage("Nomad failed to find a way to the village.");
            this.discard();
        }
    }

    /** Only movement goals: no eating, sleeping, storage or home wandering. */
    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(15, new UseDoorGoal(this, true));
        this.goalSelector.addGoal(15, new OpenGateGoal(this));
        // At night: walk back to where we appeared and disappear.
        this.goalSelector.addGoal(50, new GenericMoveGoal(this, p -> Village.isNightTime(p.level()) && this.spawnPos != null,
                p -> this.spawnPos) {
            @Override
            protected void onArrival() {
                EntityNomad.this.discard();
            }
        });
        // By day: stroll around the village.
        this.goalSelector.addGoal(50, new GenericMoveGoal(this, p -> !Village.isNightTime(p.level()) && p.hasVillage(),
                p -> p.getVillage().getLastVillagerPos()));
    }

    @Nullable
    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType reason,
                                        @Nullable SpawnGroupData data, @Nullable CompoundTag tag) {
        ProfessionType[] all = ProfessionType.values();
        int skillCount = this.getRandom().nextInt(2) + 1;
        for (int i = 0; i < skillCount; i++) {
            ProfessionType prof = all[this.getRandom().nextInt(all.length)];
            if (prof.canCopy) {
                int newSkill = this.getBaseSkill(prof) + 3 + this.getRandom().nextInt(12);
                while (this.getRandom().nextInt(7) <= 3 && newSkill < 25) {
                    newSkill++;
                }
                this.setSkill(prof, newSkill);
            }
        }
        return super.finalizeSpawn(level, difficulty, reason, data, tag);
    }

    @Override
    public float getAIMoveSpeed() {
        return super.getAIMoveSpeed() * 0.9F;
    }

    /** Visitors do not add to the village's walking-path memory, and have no bed. */
    @Override
    public void addVillagerPosition() {
    }

    @Override
    protected void bedCheck() {
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (this.spawnPos != null) {
            tag.put("spawnPos", NbtUtils.writeBlockPos(this.spawnPos));
        }
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("spawnPos")) {
            this.spawnPos = NbtUtils.readBlockPos(tag.getCompound("spawnPos"));
        }
    }
}
