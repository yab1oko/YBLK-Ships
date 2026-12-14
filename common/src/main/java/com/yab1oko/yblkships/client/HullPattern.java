package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Optional resource-pack layer. Rebuilt with the renderer on resource reload. */
record HullPattern(RenderType layer, Layout layout) {
    // Signed, one-based quad numbers. Each half of the atlas covers one entire side.
    record Layout(String name, int width, int height, int left, int top, int[] faces) {}

    static HullPattern bake(DrakkarRenderer.Mesh mesh) {
        Layout map = mesh.pattern();
        if (map == null || map.width <= 0 || map.height <= 0 || map.faces == null) return null;
        ResourceLocation file = ResourceLocation.tryBuild("yblk_ships", "textures/entity/hull_patterns/" + map.name + ".png");
        if (file == null || Minecraft.getInstance().getResourceManager().getResource(file).isEmpty()) return null;
        return new HullPattern(RenderType.entityCutoutNoCull(file), map);
    }

    void draw(DrakkarRenderer.Batch batch, PoseStack pose, MultiBufferSource buffers, int light) {
        float[] v = batch.mesh().vertices();
        float[] normals = batch.normals();
        VertexConsumer out = buffers.getBuffer(layer);
        PoseStack.Pose matrix = pose.last();
        for (int face : layout.faces) {
            if (face == 0 || face < -v.length / 20 || face > v.length / 20) continue;
            int quad = Math.abs(face) - 1;
            int n = quad * 3;
            for (int i = quad * 20; i < quad * 20 + 20; i += 5) {
                float u = (v[i + 2] - layout.left) / layout.width;
                float t = (layout.top - v[i + 1]) / layout.height;
                // A constant lateral offset keeps adjacent planks joined, below the damage mask.
                float x = v[i] + (face > 0 ? 0.025F : -0.025F);
                out.vertex(matrix.pose(), x, v[i + 1], v[i + 2])
                    .color(255, 255, 255, 255)
                    .uv(face > 0 ? u : 1 - u, (face > 0 ? t : t + 1) * 0.5F)
                    .overlayCoords(OverlayTexture.NO_OVERLAY)
                    .uv2(light)
                    .normal(matrix.normal(), normals[n], normals[n + 1], normals[n + 2])
                    .endVertex();
            }
        }
    }
}
