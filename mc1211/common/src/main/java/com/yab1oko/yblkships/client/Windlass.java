package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.io.IOException;
import java.util.Arrays;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

final class Windlass {
    // Local +X is the rope tangent, Z is the axle. Dimensions are in model pixels.
    private static final float RADIUS = 3.025F;
    private final DrakkarRenderer.Batch[] parts;

    Windlass(Context context) {
        var model = ResourceLocation.fromNamespaceAndPath("yblk_ships", "geometry/windlass.json");
        try (var reader = context.getResourceManager().openAsReader(model)) {
            parts = Arrays.stream(new Gson().fromJson(reader, DrakkarRenderer.Mesh[].class))
                .map(DrakkarRenderer::bake).toArray(DrakkarRenderer.Batch[]::new);
        } catch (IOException e) {
            throw new IllegalStateException("Loading windlass", e);
        }
    }

    void draw(com.yab1oko.yblkships.util.VanillaWood wood,Vec3 lead, float yaw, float scale, float travel, PoseStack pose, MultiBufferSource buffers, int light) {
        draw(wood,lead,yaw,scale,travel,pose,buffers,light,false);
    }

    void sloop(com.yab1oko.yblkships.util.VanillaWood wood, float drop, PoseStack pose, MultiBufferSource buffers, int light) {
        Vec3 lead = new Vec3(14, 26.1, -40);
        draw(wood, lead, 0, .64F, drop*16, pose, buffers, light, true);
        ShipAnchor.sloop(wood, lead, drop, pose, buffers, light);
    }

    void drawDrakkar(com.yab1oko.yblkships.util.VanillaWood wood,Vec3 lead, float yaw,float scale,float travel,PoseStack pose,MultiBufferSource buffers,int light) {
        draw(wood,lead,yaw,scale,travel,pose,buffers,light,true);
    }

    private static final ResourceLocation IRON = ResourceLocation.fromNamespaceAndPath("minecraft","textures/block/anvil.png");
    private static final ResourceLocation TIMBER = ResourceLocation.fromNamespaceAndPath("minecraft","textures/block/stripped_dark_oak_log.png");

    private void draw(com.yab1oko.yblkships.util.VanillaWood wood,Vec3 lead,float yaw,float scale,float travel,PoseStack pose,MultiBufferSource buffers,int light,boolean compact) {
        pose.pushPose();
        pose.translate(lead.x, lead.y, lead.z);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.scale(scale, scale, compact ? scale*.82F : scale);
        pose.translate(-RADIUS, 0, 0);
        for (var part : parts) {
            pose.pushPose();
            if (part.mesh().part().equals("anchor_drum")) {
                pose.mulPose(Axis.ZP.rotation(-travel / (scale * RADIUS)));
            }
            ResourceLocation texture=part.texture();
            if(compact && texture.getPath().endsWith("/gold_block.png")) texture=IRON;
            if(compact && texture.getPath().endsWith("/stripped_oak_log.png")) texture=TIMBER;
            VertexConsumer out = HempLine.material(buffers,texture,wood);
            ShipVertices.rigid(out,pose.last(),part,0F,1F,light);
            pose.popPose();
        }
        pose.popPose();
    }
}
