package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.client.ShipyardHammer;
import com.yab1oko.yblkships.common.entity.vehiclehelper.ConstructionEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;

public class ConstructionRenderer extends EntityRenderer<ConstructionEntity> {
    public ConstructionRenderer(Context context) {
        super(context);
    }

    public void render(ConstructionEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (entity.getVehicle() != null) {
            if (entity.getVehicle().getVehicle() != null) {
                Minecraft mc = Minecraft.getInstance();

                assert mc.player != null;

                if (!(mc.player.distanceTo(entity.getRootVehicle()) > 5.0F)) {
                    poseStack.pushPose();
                    poseStack.mulPose(Axis.YP.rotation(entity.getSpin(partialTicks)));
                    poseStack.scale(0.0625F, 0.0625F, 0.0625F);
                    ShipyardHammer.at(0.0F, 4.0F, 0.0F, entity.tickCount + partialTicks, poseStack, bufferSource, packedLight);
                    poseStack.popPose();
                    super.render(entity, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
                }
            }
        }
    }

    public ResourceLocation getTextureLocation(ConstructionEntity entity) {
        return ShipyardHammer.TEXTURE;
    }
}
