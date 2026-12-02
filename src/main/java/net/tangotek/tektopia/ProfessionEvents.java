package net.tangotek.tektopia;

import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.tangotek.tektopia.entities.EntityGuard;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.items.ItemProfessionToken;

/** Profession token conversion and village joining, kept outside the entity/item classes. */
@Mod.EventBusSubscriber(modid = Tektopia.MODID)
public class ProfessionEvents {

    /** Right-click a villager with a profession token: it becomes that profession. */
    @SubscribeEvent
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getTarget() instanceof EntityVillagerTek old)) {
            return;
        }
        ItemStack stack = event.getItemStack();
        if (old.isRole(VillagerRole.VENDOR) || !(stack.getItem() instanceof ItemProfessionToken token)) {
            return;
        }
        ProfessionType pt = token.getProfessionType();
        EntityType<? extends EntityVillagerTek> type = ModProfessions.typeFor(pt);
        if (pt == ProfessionType.CAPTAIN) {
            // The captain token promotes a guard in place (no new entity); anything else opens the normal screen.
            if (!(old instanceof EntityGuard g) || g.isCaptain() || !g.hasVillage()) {
                return;
            }
        } else if (type == null || pt == old.getProfessionType()) {
            return;
        }
        Level level = old.level();
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level.isClientSide) {
            return;
        }
        // Token bound to another village cannot be used here.
        if (old.hasVillage() && VillageItemTags.isItemVillageBound(stack) && !VillageItemTags.isItemVillageBound(stack, old.getVillage())) {
            return;
        }
        if (pt == ProfessionType.CAPTAIN) {
            if (((EntityGuard) old).makeCaptain() && !event.getEntity().getAbilities().instabuild) {
                stack.shrink(1);
            }
            return;
        }
        EntityVillagerTek nv = type.create(level);
        if (nv == null) {
            return;
        }
        nv.moveTo(old.getX(), old.getY(), old.getZ(), old.getYRot(), old.getXRot());
        nv.finalizeSpawn((ServerLevel) level, level.getCurrentDifficultyAt(old.blockPosition()), MobSpawnType.CONVERSION, null, null);
        copyData(old, nv);
        level.addFreshEntity(nv);
        old.discard();
        if (!event.getEntity().getAbilities().instabuild) {
            stack.shrink(1);
        }
        level.playSound(null, nv.blockPosition(), SoundEvents.EVOKER_CAST_SPELL, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    private static void copyData(EntityVillagerTek from, EntityVillagerTek to) {
        to.setCustomName(from.getCustomName());
        while (to.isMale() != from.isMale()) {
            to.setUUID(UUID.randomUUID());
        }
        to.setHappy(from.getHappy());
        to.setHunger(from.getHunger());
        to.setIntelligence(from.getIntelligence());
        for (ProfessionType p : ProfessionType.values()) {
            if (p.canCopy && from.getBaseSkill(p) > to.getBaseSkill(p)) {
                to.setSkill(p, from.getBaseSkill(p));
            }
        }
        to.getInventory().cloneFrom(from.getInventory());
        to.copyHomeFrom(from);
    }
}
