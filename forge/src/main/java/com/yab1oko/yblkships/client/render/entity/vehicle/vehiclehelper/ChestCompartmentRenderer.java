package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.LidCompartment;
import java.util.Calendar;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.Material;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class ChestCompartmentRenderer<CompartmentEntity extends AbstractCompartmentEntity & LidCompartment> extends CompartmentRenderer<CompartmentEntity> {
    private static final String BOTTOM = "bottom";
    private static final String LID = "lid";
    private static final String LOCK = "lock";
    protected final boolean xmasTextures;
    private final ModelPart lid;
    private final ModelPart bottom;
    private final ModelPart lock;

    public ChestCompartmentRenderer(Context context) {
        super(context);
        Calendar calendar = Calendar.getInstance();
        this.xmasTextures = calendar.get(2) + 1 == 12 && calendar.get(5) >= 24 && calendar.get(5) <= 26;
        ModelPart modelpart = context.bakeLayer(ModelLayers.CHEST);
        this.bottom = modelpart.getChild("bottom");
        this.lid = modelpart.getChild("lid");
        this.lock = modelpart.getChild("lock");
    }

    @Override
    protected void renderCompartmentContents(
        CompartmentEntity compartmentEntity, float partialTicks, PoseStack poseStack, MultiBufferSource bufferSource, int packedLight
    ) {
        AbstractVehicle vehicle = compartmentEntity.getTrueVehicle();
        if (LightTexture.block(packedLight) < compartmentEntity.getCompartmentBlockLight()) {
            packedLight = LightTexture.pack(
                compartmentEntity.getCompartmentBlockLight(), this.getSkyLightLevel(compartmentEntity, compartmentEntity.blockPosition())
            );
        }

        if (vehicle != null && LightTexture.block(packedLight) < vehicle.getCompartmentBlockLight()) {
            packedLight = LightTexture.pack(
                Math.max(0, vehicle.getCompartmentBlockLight() - 1), this.getSkyLightLevel(compartmentEntity, compartmentEntity.blockPosition())
            );
        }

        float openAngle = compartmentEntity.getOpenNess(partialTicks);
        openAngle = 1.0F - openAngle;
        openAngle = 1.0F - openAngle * openAngle * openAngle;
        Material material = this.getMaterial(compartmentEntity);
        VertexConsumer vertexConsumer = material.buffer(bufferSource, RenderType::entityCutout);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        poseStack.translate(-1.0F, 0.0F, -1.0F);
        this.render(poseStack, vertexConsumer, openAngle, packedLight);
    }

    private void render(PoseStack poseStack, VertexConsumer vertexConsumer, float lidAngle, int packedLight) {
        this.lid.xRot = (float)(-lidAngle * Math.PI / 2.0);
        this.lock.xRot = this.lid.xRot;
        this.lid.render(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY);
        this.lock.render(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY);
        this.bottom.render(poseStack, vertexConsumer, packedLight, OverlayTexture.NO_OVERLAY);
    }

    protected Material getMaterial(CompartmentEntity compartmentEntity) {
        return this.xmasTextures ? Sheets.CHEST_XMAS_LOCATION : Sheets.CHEST_LOCATION;
    }
}
