package net.tangotek.tektopia.client;

import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Placeholder renderer: the mod textures use the vanilla villager layout. */
public class RenderVillagerTek extends MobRenderer<EntityVillagerTek, VillagerModel<EntityVillagerTek>> {
    public RenderVillagerTek(EntityRendererProvider.Context ctx) {
        super(ctx, new VillagerModel<>(ctx.bakeLayer(ModelLayers.VILLAGER)), 0.5F);
    }

    @Override
    public ResourceLocation getTextureLocation(EntityVillagerTek entity) {
        String gender = entity.isMale() ? "m" : "f";
        return new ResourceLocation(Tektopia.MODID, "textures/entity/" + entity.getProfessionType().name + "_" + gender + ".png");
    }
}
