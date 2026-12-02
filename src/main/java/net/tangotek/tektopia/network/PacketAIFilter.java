package net.tangotek.tektopia.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.network.NetworkEvent;
import net.tangotek.tektopia.entities.EntityVillagerTek;
import net.tangotek.tektopia.gui.ContainerVillager;

/** Client -> server: toggle one AI filter on the villager whose screen is open. */
public class PacketAIFilter {
    private final int entityId;
    private final String aiFilter;
    private final boolean enabled;

    public PacketAIFilter(EntityVillagerTek villager, String aiFilter, boolean enabled) {
        this(villager.getId(), aiFilter, enabled);
    }

    private PacketAIFilter(int entityId, String aiFilter, boolean enabled) {
        this.entityId = entityId;
        this.aiFilter = aiFilter;
        this.enabled = enabled;
    }

    public static void encode(PacketAIFilter msg, FriendlyByteBuf buf) {
        buf.writeVarInt(msg.entityId);
        buf.writeUtf(msg.aiFilter, 64);
        buf.writeBoolean(msg.enabled);
    }

    public static PacketAIFilter decode(FriendlyByteBuf buf) {
        return new PacketAIFilter(buf.readVarInt(), buf.readUtf(64), buf.readBoolean());
    }

    public static void handle(PacketAIFilter msg, Supplier<NetworkEvent.Context> ctx) {
        NetworkEvent.Context c = ctx.get();
        c.enqueueWork(() -> {
            ServerPlayer player = c.getSender();
            if (player == null) {
                return;
            }
            Entity ent = player.level().getEntity(msg.entityId);
            if (!(ent instanceof EntityVillagerTek villager)) {
                return;
            }
            if (!(player.containerMenu instanceof ContainerVillager menu) || menu.getVillager() != villager) {
                return;
            }
            if (!villager.getAIFilters().contains(msg.aiFilter)) {
                return;
            }
            villager.setAIFilter(msg.aiFilter, msg.enabled);
            villager.equipBestGear();
            villager.getDesireSet().forceUpdate();
        });
        c.setPacketHandled(true);
    }
}
