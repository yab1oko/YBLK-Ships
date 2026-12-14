package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.client.model.entity.CleatKnotEntityModel;
import com.yab1oko.yblkships.client.render.util.YblkShipsRenderHelper;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehicle.RowboatEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

public class VehicleCleatRenderer extends EntityRenderer<CleatEntity> {
    private static final ResourceLocation CLEAT_KNOT = new ResourceLocation("yblk_ships", "textures/entity/cleat_knot.png");
    private final CleatKnotEntityModel<CleatEntity> model = new CleatKnotEntityModel<>();

    public VehicleCleatRenderer(Context context) {
        super(context);
    }

    public void render(CleatEntity cleat, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        AbstractVehicle vehicle = cleat.getTrueVehicle();
        if (vehicle != null && LightTexture.block(packedLight) < vehicle.getCompartmentBlockLight()) {
            packedLight = LightTexture.pack(Math.max(0, vehicle.getCompartmentBlockLight() - 1), this.getSkyLightLevel(cleat, cleat.blockPosition()));
        }

        Entity entity = cleat.getLeashHolder();
        if (entity != null) {
            super.render(cleat, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
            float rotation;
            if (cleat.getRootVehicle() instanceof AbstractVehicle trueVehicle) {
                rotation = trueVehicle.getYRot();
            } else {
                rotation = entityYaw;
            }

            if (vehicle != null) {
                poseStack.pushPose();
                poseStack.translate(0.0F, 1.5F, 0.0F);
                poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
                if (vehicle instanceof RowboatEntity) {
                    poseStack.mulPose(Axis.YP.rotationDegrees(rotation));
                } else {
                    poseStack.mulPose(Axis.YP.rotationDegrees(rotation + 90.0F));
                }

                this.model.setupAnim(cleat, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
                VertexConsumer vertexconsumer = bufferSource.getBuffer(this.model.renderType(this.getTextureLocation(cleat)));
                this.model.renderToBuffer(poseStack, vertexconsumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
                if (vehicle.renderCleatKnotSides()) {
                    this.model.getSides().render(poseStack, vertexconsumer, packedLight, OverlayTexture.NO_OVERLAY);
                }

                poseStack.popPose();
                YblkShipsRenderHelper.renderRope(
                    cleat,
                    partialTicks,
                    poseStack,
                    bufferSource,
                    entity,
                    this.getBlockLightLevel(cleat, BlockPos.containing(cleat.getEyePosition(partialTicks)))
                );
            }
        }
    }

    public ResourceLocation getTextureLocation(CleatEntity cleat) {
        return CLEAT_KNOT;
    }
}
