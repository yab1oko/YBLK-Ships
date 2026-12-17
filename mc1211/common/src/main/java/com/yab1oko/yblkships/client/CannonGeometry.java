package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

public final class CannonGeometry {
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("yblk_ships", "textures/entity/deck_rim.png");
    private static final DrakkarRenderer.Batch[] PARTS = loadParts();

    private CannonGeometry() {
    }

    static void drawMounted(ShipHardware hardware, boolean preinstalled, PoseStack pose, MultiBufferSource buffers, int light) {
        VertexConsumer vertices = buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE));

        for (int i = 0; i < hardware.size(); i++) {
            if (preinstalled || hardware.installed(i)) {
                Vec3 at = hardware.point(i);
                pose.pushPose();
                pose.translate(at.x, at.y + 1.5, at.z);
                float traverse = Gunnery.aiming(hardware, i) ? Gunnery.smoothTraverse(hardware) : hardware.traverse(i);
                float elevation = Gunnery.aiming(hardware, i) ? Gunnery.smoothElevation() : hardware.elevation(i);
                pose.mulPose(Axis.YP.rotationDegrees((at.x < 0.0 ? 90.0F : -90.0F) - traverse));
                pose.last().pose().scale(1.0F, -1.0F, 1.0F);
                pose.last().normal().scale(1.0F, -1.0F, 1.0F);
                float rotation = -elevation * (float) (Math.PI / 180.0);
                // Sample the block above this deck fitting, not the submerged hull origin.
                var level = net.minecraft.client.Minecraft.getInstance().level;
                int localLight = level == null ? light : net.minecraft.client.renderer.LevelRenderer.getLightColor(
                    level, net.minecraft.core.BlockPos.containing(hardware.worldPoint(i).add(0, 0.5, 0)));
                render(pose, vertices, localLight, OverlayTexture.NO_OVERLAY, rotation);
                pose.popPose();
            }
        }

        // Draw hemp last because switching textures ends the gun buffer.
        float partial = net.minecraft.client.Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        for (int i = 0; i < hardware.size(); i++) {
            double fraction = hardware.wickFraction(i, partial);
            if (fraction > 0) drawWick(pose, buffers, hardware.point(i).add(0, .4375, 0),
                hardware.aimDirection(i, 0, hardware.elevation(i), hardware.traverse(i)), fraction, light);
        }
    }

    public static void drawWick(PoseStack pose, MultiBufferSource buffers, Vec3 base, Vec3 forward, double fraction, int light) {
        Vec3 root = base.add(forward.scale(-.3)).add(0, .11, 0);
        Vec3 tip = com.yab1oko.yblkships.drakkar.ShotEffects.wickTip(base, forward, fraction);
        HempLine.draw(pose, buffers, root, tip, .034, -.19 * fraction, light, 15728880);
    }

    static void drawLevel(PoseStack pose, MultiBufferSource buffers, int light) {
        render(pose, buffers.getBuffer(RenderType.entityCutoutNoCull(TEXTURE)), light, OverlayTexture.NO_OVERLAY, 0);
    }

    private static DrakkarRenderer.Batch[] loadParts() {
        try (InputStream stream = CannonGeometry.class.getResourceAsStream("/assets/yblk_ships/geometry/deck_rim.json");
             var reader = new InputStreamReader(Objects.requireNonNull(stream), StandardCharsets.UTF_8)) {
            return java.util.Arrays.stream(new Gson().fromJson(reader, DrakkarRenderer.Mesh[].class))
                .map(DrakkarRenderer::bake).toArray(DrakkarRenderer.Batch[]::new);
        } catch (IOException ex) {
            throw new IllegalStateException("Loading deck model", ex);
        }
    }

    public static void render(PoseStack pose, VertexConsumer out, int light, int overlay, float rotation) {
        for (var batch : PARTS) {
            pose.pushPose();
            if (batch.mesh().part().equals("barrel")) {
                // Coordinates are relative to the original ModelPart pivot.
                pose.translate(0, 17 / 16F, 0);
                pose.mulPose(Axis.XP.rotation(rotation));
            }
            if (overlay == OverlayTexture.NO_OVERLAY) {
                ShipVertices.rigid(out,pose.last(),batch,0F,1F,light);
                pose.popPose();
                continue;
            }
            float[] v = batch.mesh().vertices();
            float[] normals = batch.normals();
            var matrix = pose.last();
            for (int i = 0; i < v.length; i += 5) {
                int n = i / 20 * 3;
                out.addVertex(matrix.pose(), v[i], v[i+1], v[i+2]).setColor(255, 255, 255, 255)
                    .setUv(v[i+3], v[i+4]).setOverlay(overlay).setLight(light)
                    .setNormal(matrix, normals[n], normals[n+1], normals[n+2]);
            }
            pose.popPose();
        }
    }
}
