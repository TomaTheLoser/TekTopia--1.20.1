package net.tangotek.tektopia.entities.ai;

import java.util.EnumSet;
import java.util.function.Predicate;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Eats a village golden apple when below half health (port of EntityAIEatGoldenApple). */
public class EatGoldenAppleGoal extends Goal {
    private static final String ANIM = "villager_eat";
    private static final int EAT_TICKS = 80;
    private final EntityVillagerTek villager;
    private ItemStack foodItem = ItemStack.EMPTY;
    private int eatTime = -1;

    public EatGoldenAppleGoal(EntityVillagerTek villager) {
        this.villager = villager;
        this.setFlags(EnumSet.of(Goal.Flag.MOVE));
    }

    @Override
    public boolean isInterruptable() {
        return false;
    }

    @Override
    public boolean canUse() {
        if (this.villager.isAITick() && this.villager.getHealth() < this.villager.getMaxHealth() / 2.0F
                && this.villager.isAIFilterEnabled("eat_golden_apple")) {
            this.foodItem = this.villager.getInventory()
                    .getItem(p -> p.is(Items.GOLDEN_APPLE) && VillageItemTags.isTaggedItem(p, ItemTagType.VILLAGER) ? 1 : 0);
            return !this.foodItem.isEmpty();
        }
        return false;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void start() {
        this.eatTime = EAT_TICKS;
        this.villager.getNavigation().stop();
        this.villager.equipActionItem(this.foodItem);
        this.villager.playServerAnimation(ANIM);
    }

    @Override
    public boolean canContinueToUse() {
        return this.eatTime >= 0;
    }

    private void chomp() {
        this.villager.playSound(SoundEvents.GENERIC_EAT, 1.0F, this.villager.getRandom().nextFloat() * 0.2F + 0.9F);
    }

    @Override
    public void tick() {
        this.eatTime--;
        if (this.eatTime == 60 || this.eatTime == 40 || this.eatTime == 20) {
            this.chomp();
        }
        if (this.eatTime == 0) {
            ItemStack eaten = this.foodItem;
            if (!this.villager.getInventory().removeItems((Predicate<ItemStack>) (p -> ItemStack.isSameItemSameTags(p, eaten)), 1).isEmpty()) {
                this.villager.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
                this.villager.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 2400, 0));
                this.chomp();
                if (this.villager.getRandom().nextInt(12) == 0) {
                    this.villager.playSound(SoundEvents.PLAYER_BURP, 1.0F, this.villager.getRandom().nextFloat() * 0.2F + 0.9F);
                }
            }
        }
    }

    @Override
    public void stop() {
        this.villager.unequipActionItem(this.foodItem);
        this.villager.stopServerAnimation(ANIM);
        this.foodItem = ItemStack.EMPTY;
        this.eatTime = -1;
    }
}
