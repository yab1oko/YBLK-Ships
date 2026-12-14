package com.yab1oko.yblkships.client.render.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.client.model.entity.CannonEntityModel;
import com.yab1oko.yblkships.common.entity.CannonEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;

public class CannonRenderer extends EntityRenderer<CannonEntity> {
    private static final ResourceLocation CANNON = new ResourceLocation("yblk_ships", "textures/entity/deck_rim.png");
    private final CannonEntityModel<CannonEntity> model = new CannonEntityModel<>();

    public CannonRenderer(Context context) {
        super(context);
    }

    public void render(CannonEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        float yaw = entity.getYRot();
        float pitch = entity.getXRot();
        if (entity.getFirstPassenger() instanceof Player gunner && gunner == Minecraft.getInstance().player) {
            yaw = gunner.getViewYRot(partialTicks);
            pitch = Mth.clamp(gunner.getViewXRot(partialTicks), -40.0F, 18.0F);
        }

        poseStack.pushPose();
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
        poseStack.translate(0.0F, -1.5F, 0.0F);
        this.model.setupAnim(entity, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
        this.model.aim(pitch);
        VertexConsumer vertexconsumer = bufferSource.getBuffer(this.model.renderType(this.getTextureLocation(entity)));
        this.model.renderToBuffer(poseStack, vertexconsumer, packedLight, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
        poseStack.popPose();
        if (entity.getFuseTime() > 0) {
            com.yab1oko.yblkships.client.CannonGeometry.drawWick(poseStack, bufferSource,
                new net.minecraft.world.phys.Vec3(0, .48, 0), net.minecraft.world.phys.Vec3.directionFromRotation(pitch, yaw),
                (entity.getFuseTime() - partialTicks) / com.yab1oko.yblkships.drakkar.ShipHardware.FUSE_TICKS, packedLight);
        }
        super.render(entity, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
    }

    public ResourceLocation getTextureLocation(CannonEntity entity) {
        return CANNON;
    }
}
