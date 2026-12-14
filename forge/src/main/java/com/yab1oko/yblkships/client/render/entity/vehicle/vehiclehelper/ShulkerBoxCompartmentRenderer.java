package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.ShulkerBoxCompartmentEntity;
import net.minecraft.client.model.ShulkerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.Material;
import net.minecraft.world.item.DyeColor;

public class ShulkerBoxCompartmentRenderer extends CompartmentRenderer<ShulkerBoxCompartmentEntity> {
    private final ShulkerModel<?> model;

    public ShulkerBoxCompartmentRenderer(Context context) {
        super(context);
        this.model = new ShulkerModel(context.bakeLayer(ModelLayers.SHULKER));
    }

    protected void renderCompartmentContents(
        ShulkerBoxCompartmentEntity compartmentEntity, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        AbstractVehicle vehicle = compartmentEntity.getTrueVehicle();
        if (LightTexture.block(packedLight) < compartmentEntity.getCompartmentBlockLight()) {
            packedLight = LightTexture.pack(
                compartmentEntity.getCompartmentBlockLight(), this.getSkyLightLevel(compartmentEntity, compartmentEntity.blockPosition())
            );
        }

        if (vehicle != null && LightTexture.block(packedLight) < vehicle.getCompartmentBlockLight()) {
            packedLight = LightTexture.pack(
                Math.max(0, vehicle.getCompartmentBlockLight() - 1), this.getSkyLightLevel(compartmentEntity, compartmentEntity.blockPosition())
            );
        }

        DyeColor dyecolor = compartmentEntity.getColor();
        Material material = dyecolor == null ? Sheets.DEFAULT_SHULKER_TEXTURE_LOCATION : (Material)Sheets.SHULKER_TEXTURE_LOCATION.get(dyecolor.getId());
        poseStack.pushPose();
        poseStack.translate(0.5F, 0.5F, 0.5F);
        poseStack.scale(0.9995F, 0.9995F, 0.9995F);
        poseStack.scale(1.0F, -1.0F, -1.0F);
        poseStack.translate(0.0F, -1.0F, 0.0F);
        ModelPart shulkerLid = this.model.getLid();
        shulkerLid.setPos(0.0F, 24.0F - compartmentEntity.getOpenNess(partialTicks) * 0.5F * 16.0F, 0.0F);
        shulkerLid.yRot = 270.0F * compartmentEntity.getOpenNess(partialTicks) * (float) (Math.PI / 180.0);
        VertexConsumer vertexconsumer = material.buffer(bufferSource, RenderType::entityCutoutNoCull);
        this.model.renderToBuffer(poseStack, vertexconsumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
    }
}
