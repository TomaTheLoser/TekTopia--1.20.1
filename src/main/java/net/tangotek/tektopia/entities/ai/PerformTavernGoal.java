package net.tangotek.tektopia.entities.ai;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.ModSoundEvents;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.entities.EntityBard;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureTavern;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Bard plays in a tavern with 2+ patrons during off hours (port of EntityAIPerformTavern). */
public class PerformTavernGoal extends VillagerMoveToGoal {
    private final EntityBard bard;
    private VillageStructureTavern tavern;
    private boolean performing = false;
    private int castTime = 0;
    private int happyGiven = 0;
    private BlockPos centerPatrons;

    public PerformTavernGoal(EntityBard bard) {
        super(bard);
        this.bard = bard;
    }

    @Override
    public boolean canUse() {
        if (this.bard.isAITick("perform_tavern") && this.bard.hasVillage() && !this.bard.isWorkTime()
                && !this.bard.isSleepingTime() && this.bard.getRandom().nextInt(4) == 0) {
            this.tavern = this.findTavern(this.bard.blockPosition());
            if (this.tavern != null) {
                List<EntityVillagerTek> patrons = this.tavern.getEntitiesInside(EntityVillagerTek.class);
                patrons.remove(this.bard);
                if (patrons.size() < 2) {
                    return false;
                }
                return super.canUse();
            }
        }
        return false;
    }

    @Override
    protected BlockPos getDestinationBlock() {
        BlockPos noteBlock = this.tavern.getUnoccupiedSpecialBlock(Blocks.NOTE_BLOCK);
        return noteBlock != null ? noteBlock : this.tavern.getRandomFloorTile();
    }

    private VillageStructureTavern findTavern(BlockPos pos) {
        VillageStructureTavern best = null;
        int crowd = -1;
        for (VillageStructure s : this.bard.getVillage().getStructures(VillageStructureType.TAVERN)) {
            VillageStructureTavern t = (VillageStructureTavern) s;
            if (t.getPerformingBard() == null) {
                if (t.isBlockInside(pos)) {
                    return t;
                }
                int n = t.getEntitiesInside(EntityVillagerTek.class).size();
                if (n > crowd) {
                    crowd = n;
                    best = t;
                }
            }
        }
        return best;
    }

    private BlockPos getCenterPatrons() {
        int x = 0, y = 0, z = 0, count = 0;
        for (EntityVillagerTek v : this.tavern.getEntitiesInside(EntityVillagerTek.class)) {
            if (v != this.bard) {
                count++;
                x += v.blockPosition().getX();
                y += v.blockPosition().getY();
                z += v.blockPosition().getZ();
            }
        }
        return count > 0 ? new BlockPos(x / count, y / count, z / count) : null;
    }

    @Override
    public void start() {
        this.tavern.setPerformingBard(this.bard);
        this.bard.setPerformance(ModSoundEvents.Performance.getRandom(true, this.bard.getRandom()));
        super.start();
    }

    @Override
    protected void onArrival() {
        if (!this.performing && this.bard.isAlive() && this.bard.getPerformance() != null) {
            ModSoundEvents.Performance p = this.bard.getPerformance();
            this.performing = true;
            this.castTime = p.duration;
            this.centerPatrons = this.getCenterPatrons();
            this.bard.getNavigation().stop();
            this.bard.playServerAnimation(p.anim);
            this.bard.playSound(p.sound.get(), 2.0F, 1.0F);
            this.bard.modifyHunger(-6);
        }
        super.onArrival();
    }

    public boolean isInterruptable() {
        return !this.performing;
    }

    @Override
    public void tick() {
        if (this.performing) {
            this.castTime--;
            if (this.castTime > 0 && this.bard.getRandom().nextInt(40) == 0) {
                this.distributeHappy(16, 1, 3);
                this.bard.tryAddSkill(ProfessionType.BARD, 35);
            }
            if (this.centerPatrons != null) {
                this.bard.faceLocation(this.centerPatrons.getX(), this.centerPatrons.getZ());
            }
            if (this.castTime == 0) {
                this.distributeHappy(2, 3, 5);
                this.bard.modifyHappy(this.happyGiven > 8 ? this.happyGiven / 2 : -5);
            }
        }
        super.tick();
    }

    private void distributeHappy(int chance, int min, int max) {
        for (EntityVillagerTek v : this.tavern.getEntitiesInside(EntityVillagerTek.class)) {
            if (v != this.bard && this.bard.getRandom().nextInt(chance) == 0) {
                v.cheerBeer(this.bard.getSkillLerp(ProfessionType.BARD, min, max));
                this.happyGiven++;
            }
        }
    }

    @Override
    public boolean canContinueToUse() {
        return this.performing ? this.castTime > 0 : super.canContinueToUse();
    }

    @Override
    protected void updateMovementMode() {
        this.bard.setMovementMode(this.bard.getDefaultMovement());
    }

    @Override
    public void stop() {
        if (this.tavern != null) {
            this.tavern.setPerformingBard(null);
        }
        if (this.bard.getPerformance() != null) {
            this.bard.stopServerAnimation(this.bard.getPerformance().anim);
        }
        this.bard.setPerformance(null);
        this.performing = false;
        this.castTime = 0;
        this.happyGiven = 0;
        this.centerPatrons = null;
        this.tavern = null;
        super.stop();
    }
}
