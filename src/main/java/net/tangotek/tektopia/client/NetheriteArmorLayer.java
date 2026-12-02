package net.tangotek.tektopia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.resources.ResourceLocation;
import net.tangotek.tektopia.Tektopia;
import net.tangotek.tektopia.client.cs.CsModel;
import net.tangotek.tektopia.entities.EntityGuard;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Draws the guard's netherite armor nodes with the recolored netherite texture. */
public class NetheriteArmorLayer extends RenderLayer<EntityVillagerTek, CsModel> {
    public NetheriteArmorLayer(RenderLayerParent<EntityVillagerTek, CsModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, EntityVillagerTek e, float limb, float limbAmt,
                       float partial, float age, float yaw, float pitch) {
        if (!(e instanceof EntityGuard guard) || e.isInvisible() || guard.isSleeping() || !GuardArmor.hasNetherite(guard)) {
            return;
        }
        CsModel model = this.getParentModel();
        GuardArmor.showNetherite(model, guard);
        ResourceLocation tex = new ResourceLocation(Tektopia.MODID, "textures/entity/guard" + (e.isMale() ? "_m" : "_f") + "_netherite.png");
        VertexConsumer vc = buffer.getBuffer(RenderType.entityCutoutNoCull(tex));
        model.renderToBuffer(pose, vc, light, LivingEntityRenderer.getOverlayCoords(e, 0.0F), 1.0F, 1.0F, 1.0F, 1.0F);
        GuardArmor.endNetherite(model);
    }
}
