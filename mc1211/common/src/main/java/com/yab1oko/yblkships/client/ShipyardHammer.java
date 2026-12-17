package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import java.util.List;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class ShipyardHammer {
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath("minecraft", "textures/misc/white.png");

    private ShipyardHammer() {
    }

    public static void at(float x, float y, float z, float age, PoseStack pose, MultiBufferSource buffers, int light) {
        float phase = (float)Math.cos(age * .32);
        float swing = 1 - .5F * (1-phase) * (1-phase);
        pose.pushPose();
        pose.translate(x, y + 7.0F + swing, z);
        pose.mulPose(Axis.ZP.rotationDegrees(-35.0F + 32.0F * swing));
        pose.scale(13.0F, 13.0F, 13.0F);
        Minecraft client = Minecraft.getInstance();
        Item hammer = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "shipwright_hammer"));
        // Both layers follow the item model, including resource pack reloads.
        var model = client.getItemRenderer().getModel(new ItemStack(hammer), client.level, null, 0);
        var faces = model.getQuads(null, null, RandomSource.create(42L));
        drawLayer(faces, pose, buffers, RenderType.entityTranslucent(TEXTURE), 185);
        float halo = 1.1F + 0.025F * swing;
        pose.scale(halo, halo, halo);
        drawLayer(faces, pose, buffers, RenderType.entityTranslucentEmissive(TEXTURE), 36 + (int)(10 * Math.sin(age * .14)));
        pose.popPose();
    }

    static void ghost(List<BakedQuad> faces, PoseStack pose, MultiBufferSource buffers) {
        drawLayer(faces, pose, buffers, RenderType.entityTranslucent(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS), 110, true);
    }

    private static void drawLayer(List<BakedQuad> faces, PoseStack pose, MultiBufferSource buffers, RenderType layer, int alpha) {
        drawLayer(faces, pose, buffers, layer, alpha, false);
    }

    private static void drawLayer(List<BakedQuad> faces, PoseStack pose, MultiBufferSource buffers, RenderType layer, int alpha, boolean atlas) {
        VertexConsumer out = buffers.getBuffer(layer);
        Pose matrix = pose.last();
        int stride = (DefaultVertexFormat.BLOCK.getVertexSize() / 4);

        for (BakedQuad quad : faces) {
            int[] vertices = quad.getVertices();
            Vec3i normal = quad.getDirection().getNormal();

            for (int i = 0; i < vertices.length; i += stride) {
                out.addVertex(
                        matrix.pose(),
                        Float.intBitsToFloat(vertices[i]) - 0.5F,
                        Float.intBitsToFloat(vertices[i + 1]) - 0.5F,
                        Float.intBitsToFloat(vertices[i + 2]) - 0.5F
                    )
                    .setColor(255, 255, 255, alpha)
                    .setUv(atlas ? Float.intBitsToFloat(vertices[i+4]) : .5F, atlas ? Float.intBitsToFloat(vertices[i+5]) : .5F)
                    .setOverlay(OverlayTexture.NO_OVERLAY)
                    .setLight(15728880)
                    .setNormal(matrix, normal.getX(), normal.getY(), normal.getZ())
                    ;
            }
        }
    }

}
