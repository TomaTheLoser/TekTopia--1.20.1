package net.tangotek.tektopia.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.tangotek.tektopia.client.cs.CsModel;
import net.tangotek.tektopia.entities.EntityVillagerTek;

/** Draws the villager's action item at the ArmRightWrist node (port of LayerVillagerHeldItem). */
public class HeldItemLayer extends RenderLayer<EntityVillagerTek, CsModel> {
    public HeldItemLayer(RenderLayerParent<EntityVillagerTek, CsModel> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, EntityVillagerTek e, float limb, float limbAmt,
                       float partial, float age, float yaw, float pitch) {
        ItemStack stack = e.getItemBySlot(EquipmentSlot.MAINHAND);
        if (stack.isEmpty() || e.isSleeping()) {
            return;
        }
        pose.pushPose();
        if (this.getParentModel().translateToPart("ArmRightWrist", pose)) {
            pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
            pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            Minecraft.getInstance().getEntityRenderDispatcher().getItemInHandRenderer()
                    .renderItem(e, stack, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, pose, buffer, light);
        }
        pose.popPose();
    }
}
