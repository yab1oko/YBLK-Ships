package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BannerItem;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

public final class MastheadBanner {
    private static final ResourceLocation CLOTH = new ResourceLocation("minecraft", "textures/block/white_wool.png");
    private static final ItemStack RAID = net.minecraft.world.entity.raid.Raid.getLeaderBannerInstance();

    static ItemStack raiderFlag() {
        return RAID;
    }

    private MastheadBanner() {
    }

    public static void draw(Entity ship, float yaw, ItemStack banner, PoseStack pose, MultiBufferSource buffers, int light) {
        drawAt(ship, yaw, banner, pose, buffers, light, 11.98, 2.1);
    }

    public static void drawAt(Entity ship, float yaw, ItemStack banner, PoseStack pose, MultiBufferSource buffers, int light, double y, double z) {
        drawAt(ship, yaw, banner, pose, buffers, light, y, z, 0F);
    }

    static void drawAt(Entity ship, float yaw, ItemStack banner, PoseStack pose, MultiBufferSource buffers,
                       int light, double y, double z, float furled) {
        if (!(banner.getItem() instanceof BannerItem item)) return;
        var wind = com.yab1oko.yblkships.physics.DimensionWind.sample(ship.level(), ship.blockPosition());
        float age = ship.tickCount + Minecraft.getInstance().getFrameTime();
        float strength = net.minecraft.util.Mth.clamp(wind.speed(), 0F, 1F);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        // Sloop and launch supply an already rocking mast transform.
        if (ship instanceof net.minecraft.world.entity.vehicle.Boat boat
                && !(boat instanceof com.yab1oko.yblkships.rowboat.YblkRowboat)
                && !(boat instanceof com.yab1oko.yblkships.drakkar.FishingLaunch))
            SeaMotion.apply(boat, Minecraft.getInstance().getFrameTime(), pose);
        pose.translate(0, y + .49 - .88 * furled, z);
        pose.mulPose(Axis.YP.rotationDegrees(ship.getYRot() - wind.yaw() + 5F * (float)Math.sin(age * .065F)));
        var patterns = net.minecraft.world.level.block.entity.BannerBlockEntity.createPatterns(
            item.getColor(), net.minecraft.world.level.block.entity.BannerBlockEntity.getItemPatterns(banner));
        int layer = 0;
        for (var pattern : patterns) {
            var key = pattern.getFirst().unwrapKey();
            if (key.isEmpty()) continue;
            // The base must write depth across the whole cloth, including transparent atlas margins.
            var out = layer == 0 ? buffers.getBuffer(RenderType.entityCutoutNoCull(CLOTH))
                : net.minecraft.client.renderer.Sheets.getBannerMaterial(key.get()).sprite()
                    .wrap(buffers.getBuffer(RenderType.entityCutoutNoCull(net.minecraft.client.renderer.Sheets.BANNER_SHEET)));
            float[] rgb = pattern.getSecond().getTextureDiffuseColors();
            for (int side = layer == 0 ? 1 : -1; side <= 1; side += 2) {
                for (int i = 0; i < 12; i++) {
                    for (int j = 0; j < 4; j++) {
                        float t = (i + (j == 1 || j == 2 ? 1 : 0)) / 12F;
                        float edge = j < 2 ? 0 : 1;
                        float wave = (float)Math.sin(10*t-age*(.12F+.15F*strength));
                        float x = t * (.05F+.14F*strength)*wave + .001F*layer*side;
                        float h = .24F-edge*.78F - t*t*(.32F-.26F*strength) + .045F*t*wave;
                        float depth = .06F + t*1.56F;
                        if (furled > 0) {
                            // Wind the cloth around the spar before lowering it onto the gunwale.
                            float angle = t * 12.2F;
                            float radius = .095F + t*.023F + layer*.001F*side;
                            x += furled * (radius * (float)Math.sin(angle) - x);
                            depth += furled * (radius * (float)Math.cos(angle) - depth);
                            h += furled * (.2F - edge*.55F - h);
                        }
                        out.vertex(pose.last().pose(), x, h, depth)
                            .color(rgb[0],rgb[1],rgb[2],1F);
                        // SpriteCoordinateExpander.vertex returns its delegate. Route UVs through the sprite.
                        out.uv(layer == 0 ? edge : (1.5F+edge*19)/64F, layer == 0 ? t : (1.5F+t*39)/64F)
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                            .normal(pose.last().normal(),1,0,0).endVertex();
                    }
                }
            }
            if (++layer >= 17) break;
        }
        pose.popPose();
    }
}
