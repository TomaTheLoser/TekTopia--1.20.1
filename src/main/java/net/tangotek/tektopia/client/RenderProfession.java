package net.tangotek.tektopia.client;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.tangotek.tektopia.ProfessionType;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Same renderer, but child and nomad textures carry a number in their file name. */
public class RenderProfession extends RenderVillagerTek {
    public RenderProfession(EntityRendererProvider.Context ctx) {
        super(ctx);
    }

    @Override
    public ResourceLocation getTextureLocation(EntityVillagerTek entity) {
        ProfessionType pt = entity.getProfessionType();
        String name = pt == ProfessionType.CHILD || pt == ProfessionType.NOMAD ? pt.name + "0" : pt.name;
        return new ResourceLocation(Tektopia.MODID, "textures/entity/" + name + (entity.isMale() ? "_m" : "_f") + ".png");
    }
}
