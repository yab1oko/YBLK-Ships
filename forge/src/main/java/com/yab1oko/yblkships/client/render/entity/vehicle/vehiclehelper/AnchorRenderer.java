package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.client.ShipAnchor;
import com.yab1oko.yblkships.client.render.util.YblkShipsRenderHelper;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractYblkBoatEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.AnchorEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.phys.Vec3;

public class AnchorRenderer extends EntityRenderer<AnchorEntity> {
    public AnchorRenderer(Context context) {
        super(context);
    }

    public void render(AnchorEntity anchor, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        if (anchor.getVehicle() != null) {
            if (anchor.getVehicle().getVehicle() != null) {
                if (anchor.getVehicle().getVehicle().getVehicle() != null) {
                    float rotation = anchor.getVehicle().getVehicle().getVehicle() instanceof AbstractYblkBoatEntity trueVehicle
                        ? trueVehicle.getYRot()
                        : entityYaw;
                    Vec3 relative = anchor.getLeashOffset(partialTicks);
                    Vec3 eye = relative.yRot((float)(-Math.toRadians(anchor.getYRot())));
                    poseStack.pushPose();
                    poseStack.translate(eye.x, eye.y, eye.z);
                    poseStack.mulPose(Axis.YP.rotationDegrees(-rotation));
                    ShipAnchor.draw(Vec3.ZERO, 0.85, poseStack, bufferSource, packedLight);
                    poseStack.popPose();
                    Entity vehicle = anchor.getVehicle();

                    assert vehicle != null;

                    YblkShipsRenderHelper.renderRope(
                        anchor,
                        partialTicks,
                        poseStack,
                        bufferSource,
                        vehicle,
                        this.getBlockLightLevel(anchor, BlockPos.containing(anchor.getEyePosition(partialTicks)))
                    );
                    super.render(anchor, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
                }
            }
        }
    }

    public ResourceLocation getTextureLocation(AnchorEntity pEntity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
