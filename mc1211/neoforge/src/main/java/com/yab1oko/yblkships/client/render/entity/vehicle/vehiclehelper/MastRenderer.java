package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.datafixers.util.Pair;
import com.yab1oko.yblkships.client.MastheadBanner;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractYblkBoatEntity;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.MastEntity;
import java.util.List;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BannerRenderer;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.resources.model.ModelBakery;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BannerPattern;
import net.minecraft.world.phys.Vec3;

public class MastRenderer extends EntityRenderer<MastEntity> {
    private static final int BANNER_WIDTH = 20;
    private static final int BANNER_HEIGHT = 40;
    private static final int MAX_PATTERNS = 16;
    public static final String FLAG = "flag";
    private static final String POLE = "pole";
    private static final String BAR = "bar";
    private final ModelPart flag;
    private final ModelPart pole;
    private final ModelPart bar;

    public MastRenderer(Context context) {
        super(context);
        ModelPart modelpart = context.bakeLayer(ModelLayers.BANNER);
        this.flag = modelpart.getChild("flag");
        this.pole = modelpart.getChild("pole");
        this.bar = modelpart.getChild("bar");
    }

    public boolean shouldRender(MastEntity mast, Frustum frustum, double x, double y, double z) {
        return mast.shouldRender(x, y, z) && frustum.isVisible(mast.getBoundingBox().inflate(4.0, 12.5, 4.0));
    }

    public void render(MastEntity mast, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight) {
        AbstractVehicle vehicle = mast.getTrueVehicle();
        if (vehicle != null && LightTexture.block(packedLight) < vehicle.getCompartmentBlockLight()) {
            packedLight = LightTexture.pack(Math.max(0, vehicle.getCompartmentBlockLight() - 1), this.getSkyLightLevel(mast, mast.blockPosition()));
        }

        if (mast.getTrueVehicle() instanceof AbstractYblkBoatEntity ship) {
            if (mast.getBanner().getItem() instanceof BannerItem) {
                Vec3 offset = ship.getPosition(partialTicks).subtract(mast.getPosition(partialTicks));
                poseStack.pushPose();
                poseStack.translate(offset.x, offset.y, offset.z);
                MastheadBanner.draw(ship, ship.getViewYRot(partialTicks), mast.getBanner(), poseStack, bufferSource, packedLight);
                poseStack.popPose();
                super.render(mast, entityYaw, partialTicks, poseStack, bufferSource, packedLight);
            }
        }
    }

    public void renderBanner(ItemStack bannerItem, float pPartialTick, PoseStack pPoseStack, MultiBufferSource pBuffer, int pPackedLight, int pPackedOverlay) {
        var list=bannerItem.getOrDefault(net.minecraft.core.component.DataComponents.BANNER_PATTERNS,
                net.minecraft.world.level.block.entity.BannerPatternLayers.EMPTY);
        pPoseStack.pushPose();
        pPoseStack.scale(0.6666667F, -0.6666667F, -0.6666667F);
        BannerRenderer.renderPatterns(pPoseStack, pBuffer, pPackedLight, pPackedOverlay, this.flag, ModelBakery.BANNER_BASE, true, ((BannerItem)bannerItem.getItem()).getColor(), list);
        pPoseStack.popPose();
    }

    public ResourceLocation getTextureLocation(MastEntity pEntity) {
        return null;
    }
}
