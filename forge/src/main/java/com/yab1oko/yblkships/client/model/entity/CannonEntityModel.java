package com.yab1oko.yblkships.client.model.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yab1oko.yblkships.client.CannonGeometry;
import net.minecraft.client.model.EntityModel;
import net.minecraft.world.entity.Entity;

public class CannonEntityModel<T extends Entity> extends EntityModel<T> {
    private float rotation;

    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
        this.aim(entity.getXRot());
    }

    public void aim(float pitch) {
        rotation = (float)Math.toRadians(pitch);
    }

    public void renderToBuffer(
        PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha
    ) {
        CannonGeometry.render(poseStack, vertexConsumer, packedLight, packedOverlay, rotation);
    }
}
