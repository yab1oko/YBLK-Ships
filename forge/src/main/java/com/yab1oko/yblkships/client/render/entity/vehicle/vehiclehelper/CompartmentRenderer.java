package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.VehiclePart;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public abstract class CompartmentRenderer<CompartmentType extends AbstractCompartmentEntity> extends EntityRenderer<CompartmentType> {
    public CompartmentRenderer(Context context) {
        super(context);
        this.shadowRadius = 0.0F;
    }

    public void render(
        CompartmentType compartmentEntity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        AbstractVehicle vehicle = compartmentEntity.getTrueVehicle();
        if (vehicle != null) {
            packedLight = Math.max(
                packedLight,
                LightTexture.pack(compartmentEntity.getCompartmentBlockLight(), this.getSkyLightLevel(compartmentEntity, compartmentEntity.blockPosition()))
            );
        }

        super.render(compartmentEntity, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
        if (compartmentEntity.tickCount >= 2) {
            float rotation;
            if (compartmentEntity.getTrueVehicle() != null
                && compartmentEntity.getVehicle() instanceof VehiclePart vehiclePart
                && compartmentEntity.tickCount < 2) {
                rotation = compartmentEntity.getTrueVehicle().getYRot() + vehiclePart.getCompartmentRotation();
            } else {
                rotation = entityYaw;
            }

            poseStack.pushPose();
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - rotation));
            float renderSize = 0.6875F;
            if (compartmentEntity.isPassenger() && compartmentEntity.getTrueVehicle() != null) {
                renderSize = compartmentEntity.getTrueVehicle().renderSizeForCompartments();
            }

            poseStack.scale(renderSize, renderSize, renderSize);
            poseStack.translate(-0.5F, 0.0F, -0.5F);
            this.renderCompartmentContents(compartmentEntity, partialTicks, poseStack, bufferSource, packedLight);
            poseStack.popPose();
        }
    }

    protected abstract void renderCompartmentContents(CompartmentType var1, float var2, PoseStack var3, MultiBufferSource var4, int var5);

    public ResourceLocation getTextureLocation(CompartmentType compartmentEntity) {
        return MissingTextureAtlasSprite.getLocation();
    }
}
