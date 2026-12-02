package net.tangotek.tektopia.gui;

import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.ModMenus;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Read-only view of a villager's 27-slot inventory (same layout as the original). */
public class ContainerVillager extends AbstractContainerMenu {
    @Nullable
    private final EntityVillagerTek villager;

    public ContainerVillager(int id, Inventory playerInv, @Nullable EntityVillagerTek villager) {
        super(ModMenus.VILLAGER.get(), id);
        this.villager = villager;
        Container inv = villager != null ? villager.getInventory() : new SimpleContainer(27);
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 9; j++) {
                this.addSlot(new ReadOnlySlot(inv, i * 9 + j, 9 + j * 18, 97 + i * 18));
            }
        }
    }

    /** Client side: the entity id comes from the open-screen buffer. */
    public static ContainerVillager fromNetwork(int id, Inventory playerInv, FriendlyByteBuf buf) {
        Entity ent = playerInv.player.level().getEntity(buf.readVarInt());
        return new ContainerVillager(id, playerInv, ent instanceof EntityVillagerTek v ? v : null);
    }

    @Nullable
    public EntityVillagerTek getVillager() {
        return this.villager;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return this.villager != null && this.villager.isAlive() && player.distanceToSqr(this.villager) <= 100.0;
    }
}
