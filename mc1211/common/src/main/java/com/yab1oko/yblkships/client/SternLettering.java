package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.commands.ShipNames;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.vehicle.Boat;

public final class SternLettering {
    private static final ResourceLocation BOARD = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/stripped_dark_oak_log.png");

    private SternLettering() {
    }

    // Width includes both finials. Coordinates are in blocks in the hull's local frame.
    private record Plaque(double x, double y, double z, float width, float turn, float slope) {}
    private static final Plaque BRIG = new Plaque(0, 2.11, -9.282, 2.45F, 180, 0);
    private static final Plaque COASTER = new Plaque(0, 2.90, -5.90, 1.65F, 180, 0);
    private static final Plaque LAUNCH = new Plaque(0, 1.035, -2.226, .91F, 180, 0);
    private static final Plaque SLOOP = new Plaque(.595, 1.41, -4.257, .59F, 180, 0);
    private static final Plaque DINGHY = new Plaque(0, .49, -1.33, 1.08F, 180, 0);
    private static final Plaque STARBOARD = new Plaque(1.151, 1.10, .9375, .60F, 90, 27.11F);
    private static final Plaque PORT = new Plaque(-1.151, 1.10, .9375, .60F, -90, 27.11F);

    public static void draw(Boat ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!ship.hasCustomName() || (ship instanceof Coaster coaster && !coaster.assembly().ready())) return;
        String text = ShipNames.limit(ship.getCustomName().getString());
        Font font = Minecraft.getInstance().font;
        int width = font.width(text);
        if (width == 0) return;
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        SeaMotion.apply(ship,partial,pose);
        if (ship instanceof Drakkar) {
            plaque(STARBOARD,font,text,width,pose,buffers,light);
            plaque(PORT,font,text,width,pose,buffers,light);
        } else {
            Plaque at = ship instanceof Brig ? BRIG : ship instanceof Coaster ? COASTER
                : ship instanceof FishingLaunch ? LAUNCH
                : ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat row && row.sloop() ? SLOOP : DINGHY;
            plaque(at,font,text,width,pose,buffers,light);
        }
        pose.popPose();
    }

    private static void plaque(Plaque at, Font font, String text, int width, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(at.x,at.y,at.z);
        pose.mulPose(Axis.YP.rotationDegrees(at.turn));
        pose.mulPose(Axis.XP.rotationDegrees(at.slope));
        float scale = Math.min(at == BRIG ? .019F : .0135F, at.width/(width+17.4F));
        float half = (width + 6) * scale / 2.0F;
        float height = 6.0F * scale;
        VertexConsumer wood = buffers.getBuffer(RenderType.entityCutoutNoCull(BOARD));
        Pose mat = pose.last();

        for (int i = 0; i < 4; i++) {
            boolean right = i == 1 || i == 2;
            boolean top = i >= 2;
            wood.addVertex(mat.pose(), right ? half : -half, top ? height : -height, 0.0F)
                .setColor(255, 255, 255, 255)
                .setUv(right ? 1.0F : 0.0F, top ? 0.0F : 0.48F)
                .setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light)
                .setNormal(mat, 0.0F, 0.0F, 1.0F)
                ;
        }

        for (int side : new int[]{-1, 1}) {
            float end = side * half;
            float tip = end + side * height * 0.95F;

            for (int i = 0; i < 4; i++) {
                float x = i != 0 && i != 3 ? tip : end;
                float y = i == 0 ? -height : (i == 3 ? height : 0.0F);
                wood.addVertex(mat.pose(), x, y, 0.0F)
                    .setColor(248, 241, 222, 255)
                    .setUv(i != 0 && i != 3 ? 0.35F : 0.12F, i == 0 ? 0.48F : (i == 3 ? 0.0F : 0.24F))
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(mat, 0.0F, 0.0F, 1.0F)
                    ;
            }
        }

        VertexConsumer iron = buffers.getBuffer(RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/iron_block.png")));

        for (int side : new int[]{-1, 1}) {
            float end = side * half;
            float center = end + side * height * 0.24F;
            float radius = 0.95F * scale;

            for (int i = 0; i < 4; i++) {
                boolean right = i == 1 || i == 2;
                boolean top = i >= 2;
                int metal = top ? 169 : 91;
                iron.addVertex(mat.pose(), center + (right ? radius : -radius), top ? radius : -radius, 0.0025F)
                    .setColor(metal, metal, metal, 255)
                    .setUv(0.12F, 0.25F)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(light)
                    .setNormal(mat, 0.0F, 0.0F, 1.0F)
                    ;
            }
        }

        pose.translate(0.0, 0.0, 0.005);
        pose.scale(scale, -scale, scale);
        font.drawInBatch(text, -width / 2.0F, -9 / 2.0F, -3640, false, pose.last().pose(), buffers, DisplayMode.NORMAL, 0, light);
        pose.popPose();
    }
}
