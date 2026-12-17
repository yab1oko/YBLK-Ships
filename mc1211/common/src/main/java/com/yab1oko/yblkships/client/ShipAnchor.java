package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import com.yab1oko.yblkships.physics.AnchorLine;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec3;

public final class ShipAnchor {
    private static final ItemStack MODEL = new ItemStack((ItemLike)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor")));
    static {
        // Use the full model on the ship, independently of the inventory sprite.
        MODEL.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(1));
    }
    private static final java.util.Map<WoodenShip, AnchorLine> LINES = new java.util.WeakHashMap<>();
    private static final double EYE = 15.3;
    private static final double CROWN = 1.0;

    static void working(
        WoodenShip ship, float tick, Vec3 lead, double raisedEye, double height, float modelUnit, PoseStack pose, MultiBufferSource buffers, int light
    ) {
        float drop = ship.anchorTravel(tick);
        Vec3 drift = ship.getDeltaMovement().yRot(ship.getYRot() * (float)Math.PI / 180);
        double slack = ship.anchorHolding() ? 0 : Math.min(drop * .18, .52);
        double age = ship.tickCount + tick;
        double sway = slack * (.18 * Math.sin(age * .086) - Math.tanh(drift.x * 5));
        double trail = slack * (.12 * Math.cos(age * .068) - Math.tanh(drift.z * 5));
        Vec3 eye = new Vec3(lead.x + sway / modelUnit, raisedEye - drop / modelUnit, lead.z + trail / modelUnit);
        int anchorLight = LevelRenderer.getLightColor(ship.level(), BlockPos.containing(ship.anchorOrigin().add(0.0, 0.1 - drop, 0.0)));
        if (drop < .2F) {
            drawRig(ship.wood(),lead, eye, height, modelUnit, pose, buffers, light, anchorLight);
            return;
        }
        pose.pushPose();
        pose.scale(1 / modelUnit, 1 / modelUnit, 1 / modelUnit);
        Vec3 a = lead.scale(modelUnit), b = eye.scale(modelUnit);
        Vec3 flow = new Vec3(.02 * Math.sin(age*.067) - drift.x, 0, .018 * Math.cos(age*.043) - drift.z);
        AnchorLine chain = LINES.computeIfAbsent(ship, ignored -> new AnchorLine());
        HempLine.drawCurve(pose, buffers, a, b, height * modelUnit * .022, 0, light, anchorLight,
            chain.sample(ship.tickCount, tick, a, b, flow),ship.wood());
        pose.popPose();
        draw(eye, height, pose, buffers, anchorLight);
    }

    static void sloop(com.yab1oko.yblkships.util.VanillaWood wood, Vec3 lead, float drop, PoseStack pose, MultiBufferSource buffers, int light) {
        Vec3 rail = new Vec3(20,26.5,lead.z);
        pose.pushPose();
        pose.scale(16,16,16);
        HempLine.drawCurve(pose,buffers,lead.scale(.0625),rail.scale(.0625),.016,0,light,light,null,wood);
        pose.popPose();
        drawRig(wood, rail, new Vec3(20.5,21-drop*16,lead.z), 10.5, .0625F, pose, buffers, light, light);
    }

    private static void drawRig(com.yab1oko.yblkships.util.VanillaWood wood,Vec3 lead, Vec3 eye, double height, float unit, PoseStack pose, MultiBufferSource buffers, int light, int anchorLight) {
        pose.pushPose();
        pose.scale(1.0F / unit, 1.0F / unit, 1.0F / unit);
        HempLine.drawCurve(pose, buffers, lead.scale(unit), eye.scale(unit), height * unit * 0.022, 0.0, light, anchorLight,null,wood);
        pose.popPose();
        draw(eye, height, pose, buffers, anchorLight);
    }

    public static void draw(Vec3 eye, double height, PoseStack pose, MultiBufferSource buffers, int light) {
        float scale = (float)(height / 14.3);
        pose.pushPose();
        pose.translate(eye.x, eye.y - 7.300000000000001 * scale, eye.z);
        pose.mulPose(Axis.YP.rotationDegrees(90.0F));
        pose.scale(16.0F * scale, 16.0F * scale, 16.0F * scale);
        Minecraft.getInstance()
            .getItemRenderer()
            .renderStatic(MODEL, ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, Minecraft.getInstance().level, 0);
        pose.popPose();
    }
}
