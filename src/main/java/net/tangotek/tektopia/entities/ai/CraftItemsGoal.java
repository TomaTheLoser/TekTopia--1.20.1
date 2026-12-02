package net.tangotek.tektopia.entities.ai;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.entities.crafting.Recipe;
import net.tangotek.tektopia.structures.VillageStructure;
import net.tangotek.tektopia.structures.VillageStructureType;

/** Walks to a machine block (crafting table) in a structure and crafts a recipe (port of EntityAICraftItems). */
public class CraftItemsGoal extends VillagerMoveToGoal {
    private final List<Recipe> recipes;
    private Recipe activeRecipe = null;
    private final String craftAnimation;
    private final int craftTime;
    private int timeRemaining = -1;
    private int currentIteration = 0;
    private final VillageStructureType structureType;
    private VillageStructure structure;
    private final Block machineBlock;
    private final Predicate<EntityVillagerTek> shouldPred;
    /** Held while crafting instead of the product (null = hold the product). */
    private final ItemStack toolItem;
    /** Played when the work animation lands its hit (null = silent). */
    private final SoundEvent hitSound;
    /** The hammer animation loops every 20 ticks (60 frames at 3/tick) and lands its hit at frame ~51. */
    private static final int HIT_LOOP = 20;
    private static final int HIT_TICK = 17;

    public CraftItemsGoal(EntityVillagerTek v, List<Recipe> recipes, String anim, int craftTime,
                          VillageStructureType structureType, Block machineBlock, Predicate<EntityVillagerTek> shouldPred) {
        this(v, recipes, anim, null, null, craftTime, structureType, machineBlock, shouldPred);
    }

    public CraftItemsGoal(EntityVillagerTek v, List<Recipe> recipes, String anim, ItemStack toolItem, SoundEvent hitSound,
                          int craftTime, VillageStructureType structureType, Block machineBlock,
                          Predicate<EntityVillagerTek> shouldPred) {
        super(v);
        this.toolItem = toolItem;
        this.hitSound = hitSound;
        this.shouldPred = shouldPred;
        this.recipes = recipes;
        this.craftAnimation = anim;
        this.craftTime = craftTime;
        this.structureType = structureType;
        this.machineBlock = machineBlock;
    }

    @Override
    protected BlockPos getDestinationBlock() {
        this.structure = null;
        if (this.villager.hasVillage()) {
            List<VillageStructure> structs = new ArrayList<>(this.villager.getVillage().getStructures(this.structureType));
            Collections.shuffle(structs);
            for (VillageStructure str : structs) {
                BlockPos machinePos = str.getUnoccupiedSpecialBlock(this.machineBlock);
                if (machinePos != null) {
                    this.structure = str;
                    return machinePos;
                }
            }
        }
        return null;
    }

    @Override
    protected void updateMovementMode() {
        this.villager.setMovementMode(this.villager.getDefaultMovement());
    }

    @Override
    public boolean canUse() {
        if (this.villager.isAITick() && this.villager.hasVillage() && this.shouldPred.test(this.villager)
                && this.villager.getInventory().hasSlotFree()) {
            for (Recipe r : this.recipes) {
                if (r.shouldCraft(this.villager) && r.hasItems(this.villager) && super.canUse()) {
                    this.activeRecipe = r;
                    return true;
                }
            }
        }
        return false;
    }

    @Override
    public void start() {
        if (this.structure != null) {
            this.structure.occupySpecialBlock(this.destinationPos);
        }
        this.timeRemaining = -1;
        super.start();
    }

    @Override
    public boolean canContinueToUse() {
        return this.timeRemaining >= 0 || super.canContinueToUse();
    }

    @Override
    public void tick() {
        super.tick();
        if (this.timeRemaining < 0 || this.activeRecipe == null) {
            return;
        }
        this.timeRemaining--;
        if (this.timeRemaining > 0) {
            this.villager.getLookControl().setLookAt(this.destinationPos.getX() + 0.5, this.destinationPos.getY() + 0.5,
                    this.destinationPos.getZ() + 0.5);
        }
        if (this.timeRemaining == this.craftTime) {
            this.startCraft();
        }
        if (this.hitSound != null && this.timeRemaining < this.craftTime
                && (this.craftTime - this.timeRemaining) % HIT_LOOP == HIT_TICK) {
            RandomSource rnd = this.villager.getRandom();
            this.villager.level().playSound(null, this.villager.blockPosition(), this.hitSound, SoundSource.BLOCKS,
                    1.0F + rnd.nextFloat() * 0.5F, rnd.nextFloat() * 0.4F + 0.8F);
        }
        if (this.timeRemaining == 1) {
            this.currentIteration++;
            this.stopCraft();
            if (this.currentIteration >= this.activeRecipe.getAnimationIterations(this.villager)) {
                if (this.villager.getInventory().hasSlotFree()) {
                    this.villager.modifyHunger(-this.activeRecipe.getAnimationIterations(this.villager));
                    this.villager.throttledSadness(-3);
                    ItemStack craftedItem = this.activeRecipe.craft(this.villager);
                    if (craftedItem != null) {
                        this.villager.getInventory().addItem(craftedItem);
                    }
                }
                this.timeRemaining = -1;
            } else {
                this.timeRemaining = this.craftTime + 10;
            }
        }
    }

    @Override
    protected void onArrival() {
        this.currentIteration = 0;
        this.timeRemaining = this.craftTime + 20;
        super.onArrival();
    }

    private void startCraft() {
        this.villager.getNavigation().stop();
        this.villager.equipActionItem(this.heldItem());
        this.villager.playServerAnimation(this.craftAnimation);
    }

    private ItemStack heldItem() {
        return this.toolItem != null ? this.toolItem : this.activeRecipe.getProduct();
    }

    private void stopCraft() {
        if (this.activeRecipe != null) {
            this.villager.unequipActionItem(this.heldItem());
        }
        this.villager.stopServerAnimation(this.craftAnimation);
    }

    @Override
    public void stop() {
        super.stop();
        if (this.structure != null && this.destinationPos != null) {
            this.structure.vacateSpecialBlock(this.destinationPos);
        }
        this.stopCraft();
        this.activeRecipe = null;
        this.timeRemaining = -1;
        this.currentIteration = 0;
    }
}
