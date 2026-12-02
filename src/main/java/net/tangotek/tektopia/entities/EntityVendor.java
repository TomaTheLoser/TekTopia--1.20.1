package net.tangotek.tektopia.entities;

import javax.annotation.Nullable;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.tangotek.tektopia.ItemTagType;
import net.tangotek.tektopia.ModItems;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.VillageItemTags;
import net.tangotek.tektopia.entities.ai.WanderStructureGoal;
import net.tangotek.tektopia.items.ItemProfessionToken;
import net.tangotek.tektopia.items.ItemStructureToken;
import net.tangotek.tektopia.tickjob.TickJob;

/** Architect (sells structure tokens) and Tradesman (sells profession tokens). Port of EntityVendor. */
public class EntityVendor extends EntityProfession implements Merchant {
    @Nullable
    private Player customer;
    @Nullable
    private MerchantOffers offers;

    public EntityVendor(EntityType<? extends EntityProfession> type, Level level, ProfessionType profession) {
        super(type, level, profession);
        if (!level.isClientSide) {
            this.addJob(new TickJob(200, 200, true, () -> {
                if (this.getCurrentStructure() == null) {
                    this.discard();
                }
            }));
        }
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(4, new WanderStructureGoal(this, p -> p.getCurrentStructure(), p -> this.customer == null && p.getRandom().nextInt(5) == 0, 0));
        this.goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(7, new RandomLookAroundGoal(this));
    }

    @Override
    public boolean isMale() {
        return true;
    }

    @Override
    public MutableComponent generateName() {
        return Component.translatable("entity.tektopia." + this.getProfessionType().name);
    }

    @Override
    public int getHunger() {
        return this.getMaxHunger();
    }

    @Override
    public boolean isSleepingTime() {
        return false;
    }

    @Override
    public boolean shouldSleep() {
        return false;
    }

    @Override
    protected void bedCheck() {
    }

    @Override
    public void addVillagerPosition() {
    }

    // ---- Trading ----

    private ItemStack emeralds(int qty) {
        return new ItemStack(Items.EMERALD, qty);
    }

    private MerchantOffer offer(ItemStack item, int cost) {
        if (cost <= 64) {
            return new MerchantOffer(this.emeralds(cost), item, 99999, 0, 0.0F);
        }
        ItemStack blocks = new ItemStack(Blocks.EMERALD_BLOCK, cost / 9);
        return cost % 9 == 0 ? new MerchantOffer(blocks, item, 99999, 0, 0.0F)
                : new MerchantOffer(blocks, this.emeralds(cost % 9), item, 99999, 0, 0.0F);
    }

    private void addToken(MerchantOffers list, net.minecraft.world.item.Item item, int cost) {
        if (cost > 0 && this.getVillage() != null) {
            ItemStack stack = VillageItemTags.createTaggedItem(item, ItemTagType.VILLAGER);
            VillageItemTags.bindItemToVillage(stack, this.getVillage());
            list.add(this.offer(stack, cost));
        }
    }

    // TODO: Village-based price scaling (getCost(Village)); base cost used.
    private void populateOffers() {
        this.offers = new MerchantOffers();
        if (!this.hasVillage()) {
            return;
        }
        if (this.getProfessionType() == ProfessionType.ARCHITECT) {
            ModItems.STRUCTURE_TOKENS.forEach(ro -> {
                if (ro.get() instanceof ItemStructureToken t) {
                    this.addToken(this.offers, t, t.getBaseCost());
                }
            });
        } else {
            ModItems.PROFESSION_TOKENS.values().forEach(ro -> {
                if (ro.get() instanceof ItemProfessionToken t) {
                    this.addToken(this.offers, t, t.getBaseCost());
                }
            });
        }
    }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (this.isAlive() && this.customer == null && !player.isShiftKeyDown() && player.getItemInHand(hand).getItem() != Items.NAME_TAG) {
            if (this.offers == null || this.offers.isEmpty()) {
                this.populateOffers();
            }
            if (!this.offers.isEmpty()) {
                if (!this.level().isClientSide) {
                    this.setTradingPlayer(player);
                    this.getNavigation().stop();
                    this.openTradingScreen(player, this.getDisplayName(), 1);
                }
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        }
        return super.mobInteract(player, hand);
    }

    public void setTradingPlayer(@Nullable Player player) {
        this.customer = player;
    }

    @Nullable
    public Player getTradingPlayer() {
        return this.customer;
    }

    public MerchantOffers getOffers() {
        if (this.offers == null) {
            this.populateOffers();
        }
        return this.offers;
    }

    public void overrideOffers(@Nullable MerchantOffers offers) {
    }

    public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        this.playSound(SoundEvents.VILLAGER_YES, this.getSoundVolume(), this.getVoicePitch());
        this.setHappy(this.getMaxHappy());
    }

    public void notifyTradeUpdated(ItemStack stack) {
    }

    public int getVillagerXp() {
        return 0;
    }

    public void overrideXp(int xp) {
    }

    public boolean showProgressBar() {
        return false;
    }

    public boolean canRestock() {
        return false;
    }

    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.VILLAGER_YES;
    }

    public boolean isClientSide() {
        return this.level().isClientSide;
    }
}
