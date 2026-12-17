package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.shipyard.SloopBuild;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

public final class SloopBuildRenderer extends EntityRenderer<SloopBuild> {

    private final Windlass windlass;
    private final DrakkarRenderer.Batch[] parts;

    public SloopBuildRenderer(Context ctx) {
        super(ctx);
        windlass = new Windlass(ctx);

        try {
            try (BufferedReader reader = ctx.getResourceManager().openAsReader(ResourceLocation.fromNamespaceAndPath("yblk_ships", "geometry/sailing_sloop_construction.json"))) {
                this.parts = Arrays.<DrakkarRenderer.Mesh>stream((DrakkarRenderer.Mesh[])new Gson().fromJson(reader, DrakkarRenderer.Mesh[].class))
                    .map(DrakkarRenderer::bake)
                    .toArray(DrakkarRenderer.Batch[]::new);
            }
        } catch (IOException var7) {
            throw new IllegalStateException("Cannot load shipyard sloop", var7);
        }
    }

    public boolean shouldRender(SloopBuild ship, Frustum camera, double x, double y, double z) {
        return ship.shouldRender(x, y, z) && camera.isVisible(ship.getBoundingBox().inflate(6.0, 1.0, 6.0).expandTowards(0.0, 8.0, 0.0));
    }

    public ResourceLocation getTextureLocation(SloopBuild ship) {
        return ShipWood.select(this.parts[0].texture(), ship.wood);
    }

    public void render(SloopBuild ship, float yaw, float tick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        if (ship.step() == 0) ShipyardScaffold.SLOOP.draw(pose, buffers, light);
        pose.scale(0.0625F, 0.0625F, 0.0625F);
        if (ship.step() >= 10) {
            windlass.sloop(ship.wood,0, pose, buffers, light);
        }

        for (DrakkarRenderer.Batch batch : this.parts) {
            DrakkarRenderer.Mesh mesh = batch.mesh();
            if (mesh.buildStep() <= ship.step() && !mesh.part().equals("yard_frame")) {
                ResourceLocation texture = ShipWood.select(batch.texture(), ship.wood);
                VertexConsumer buffer = HempLine.material(buffers, texture, ship.wood);
                DyeColor color = ship.sailColor(mesh.part().equals("jib"));
                boolean dyed = texture.getPath().endsWith("/4.png") && color != DyeColor.WHITE;
                float[] tint = com.yab1oko.yblkships.client.ShipColors.tint(color);
                float[] v = mesh.vertices();
                float[] normals = batch.normals();

                for (int i = 0; i < v.length; i += 5) {
                    int n = i / 20 * 3;
                    buffer.addVertex(pose.last().pose(), v[i], v[i + 1], v[i + 2])
                        .setColor(dyed ? tint[0] : 1.0F, dyed ? tint[1] : 1.0F, dyed ? tint[2] : 1.0F, 1.0F)
                        .setUv(v[i + 3], v[i + 4])
                        .setOverlay(OverlayTexture.NO_OVERLAY)
                        .setLight(light)
                        .setNormal(pose.last(), normals[n], normals[n + 1], normals[n + 2])
                        ;
                }
            }
        }

        float[] point = com.yab1oko.yblkships.shipyard.WorkPoint.WORK[ship.step()];
        ShipyardHammer.at(point[0], point[1], point[2], ship.tickCount + tick, pose, buffers, light);
        pose.popPose();
        super.render(ship, yaw, tick, pose, buffers, light);
    }
}
