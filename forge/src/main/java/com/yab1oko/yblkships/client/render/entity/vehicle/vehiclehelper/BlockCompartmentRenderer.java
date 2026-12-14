package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartment;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;

public class BlockCompartmentRenderer<Compartment extends AbstractCompartmentEntity & BlockCompartment> extends CompartmentRenderer<Compartment> {
    protected final BlockRenderDispatcher blockRenderer;

    public BlockCompartmentRenderer(Context context) {
        super(context);
        this.blockRenderer = context.getBlockRenderDispatcher();
    }

    @Override
    protected void renderCompartmentContents(
        Compartment compartmentEntity, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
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

        this.blockRenderer.renderSingleBlock(compartmentEntity.getDisplayBlockState(), poseStack, bufferSource, packedLight, OverlayTexture.NO_OVERLAY);
    }
}
