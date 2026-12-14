package com.yab1oko.yblkships.client.render.util;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.client.HempLine;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Font.DisplayMode;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.util.FastColor.ARGB32;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class YblkShipsRenderHelper {
    public static void addVertexPair(
        VertexConsumer pConsumer,
        Matrix4f pMatrix,
        float p_174310_,
        float p_174311_,
        float p_174312_,
        int pEntityBlockLightLevel,
        int pLeashHolderBlockLightLevel,
        int pEntitySkyLightLevel,
        int pLeashHolderSkyLightLevel,
        float p_174317_,
        float p_174318_,
        float p_174319_,
        float p_174320_,
        int pIndex,
        boolean p_174322_
    ) {
        float f = pIndex / 24.0F;
        int i = (int)Mth.lerp(f, pEntityBlockLightLevel, pLeashHolderBlockLightLevel);
        int j = (int)Mth.lerp(f, pEntitySkyLightLevel, pLeashHolderSkyLightLevel);
        int k = LightTexture.pack(i, j);
        float f1 = pIndex % 2 == (p_174322_ ? 1 : 0) ? 0.7F : 1.0F;
        float f2 = 0.5F * f1;
        float f3 = 0.4F * f1;
        float f4 = 0.3F * f1;
        float f5 = p_174310_ * f;
        float f6 = p_174311_ > 0.0F ? p_174311_ * f * f : p_174311_ - p_174311_ * (1.0F - f) * (1.0F - f);
        float f7 = p_174312_ * f;
        pConsumer.vertex(pMatrix, f5 - p_174319_, f6 + p_174318_, f7 + p_174320_).color(f2, f3, f4, 1.0F).uv2(k).endVertex();
        pConsumer.vertex(pMatrix, f5 + p_174319_, f6 + p_174317_ - p_174318_, f7 - p_174320_).color(f2, f3, f4, 1.0F).uv2(k).endVertex();
    }

    public static <E extends Entity> void renderRope(
        Entity pEntity, float pPartialTicks, PoseStack pPoseStack, MultiBufferSource pBuffer, E pLeashHolder, int blockLightLevel
    ) {
        pPoseStack.pushPose();
        Vec3 vec3 = pLeashHolder.getRopeHoldPosition(pPartialTicks);
        double d0 = Mth.lerp(pPartialTicks, pEntity.getYRot(), pEntity.getYRot()) * (float) (Math.PI / 180.0) + (Math.PI / 2);
        Vec3 vec31 = pEntity.getLeashOffset(pPartialTicks);
        double d1 = Math.cos(d0) * vec31.z + Math.sin(d0) * vec31.x;
        double d2 = Math.sin(d0) * vec31.z - Math.cos(d0) * vec31.x;
        double d3 = Mth.lerp(pPartialTicks, pEntity.xo, pEntity.getX()) + d1;
        double d4 = Mth.lerp(pPartialTicks, pEntity.yo, pEntity.getY()) + vec31.y;
        double d5 = Mth.lerp(pPartialTicks, pEntity.zo, pEntity.getZ()) + d2;
        pPoseStack.translate(d1, vec31.y, d2);
        float f = (float)(vec3.x - d3);
        float f1 = (float)(vec3.y - d4);
        float f2 = (float)(vec3.z - d5);
        BlockPos start = BlockPos.containing(pEntity.getEyePosition(pPartialTicks));
        BlockPos end = BlockPos.containing(pLeashHolder.getEyePosition(pPartialTicks));
        int lightA = LightTexture.pack(blockLightLevel, pEntity.level().getBrightness(LightLayer.SKY, start));
        int lightB = LevelRenderer.getLightColor(pEntity.level(), end);
        HempLine.draw(pPoseStack, pBuffer, Vec3.ZERO, new Vec3(f, f1, f2), 0.0125, Math.abs(f1), lightA, lightB);
        pPoseStack.popPose();
    }

    public static double[] getColorFromName(String name) {
        switch (name) {
            case "white":
                return new double[]{1.0, 1.0, 1.0};
            case "orange":
                return new double[]{0.8470588235294118, 0.5372549019607843, 0.1607843137254902};
            case "magenta":
                return new double[]{0.788235294117647, 0.40784313725490196, 0.7647058823529411};
            case "light_blue":
                return new double[]{0.5529411764705883, 0.7176470588235294, 0.9450980392156862};
            case "yellow":
                return new double[]{0.8941176470588236, 0.8941176470588236, 0.1607843137254902};
            case "lime":
                return new double[]{0.5058823529411764, 0.8196078431372549, 0.10980392156862745};
            case "pink":
                return new double[]{0.9568627450980393, 0.6980392156862745, 0.8274509803921568};
            case "gray":
                return new double[]{0.33, 0.33, 0.33};
            case "light_gray":
                return new double[]{0.66, 0.66, 0.66};
            case "cyan":
                return new double[]{0.23137254901960785, 0.5490196078431373, 0.2901960784313726};
            case "purple":
                return new double[]{0.5019607843137255, 0.1843137254901961, 0.6901960784313725};
            case "blue":
                return new double[]{0.2, 0.36470588235294116, 0.7568627450980392};
            case "brown":
                return new double[]{0.4745098039215686, 0.27058823529411763, 0.12941176470588237};
            case "green":
                return new double[]{0.28627450980392155, 0.41568627450980394, 0.09411764705882353};
            case "red":
                return new double[]{0.8117647058823529, 0.2627450980392157, 0.24313725490196078};
            case "black":
                return new double[]{0.0, 0.0, 0.0};
            default:
                return new double[]{0.0, 0.0, 0.0};
        }
    }

    public static void renderTextLine(
        Vec3 position,
        float yaw,
        float scale,
        Font font,
        String pText,
        PoseStack pPoseStack,
        MultiBufferSource pBuffer,
        int pPackedLight,
        int pLineHeight,
        int pMaxWidth
    ) {
        pPoseStack.pushPose();
        pPoseStack.translate(position.x, position.y, position.z);
        pPoseStack.scale(scale, -scale, scale);
        pPoseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        int dyecolor = DyeColor.WHITE.getTextColor();
        int red = (int)(ARGB32.red(dyecolor) * 0.7F);
        int green = (int)(ARGB32.green(dyecolor) * 0.7F);
        int blue = (int)(ARGB32.blue(dyecolor) * 0.7F);
        int color = ARGB32.color(0, red, green, blue);
        int background = ARGB32.color(1, 0, 0, 0);
        FormattedCharSequence formattedcharsequence = FormattedCharSequence.forward(pText, Style.EMPTY.withColor(color));
        float width = -font.width(formattedcharsequence) / 2;
        float height = -pLineHeight / 2.0F;
        font.drawInBatch(formattedcharsequence, width, height, color, false, pPoseStack.last().pose(), pBuffer, DisplayMode.POLYGON_OFFSET, 0, pPackedLight);
        pPoseStack.popPose();
    }
}
