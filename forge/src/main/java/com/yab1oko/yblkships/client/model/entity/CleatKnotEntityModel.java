package com.yab1oko.yblkships.client.model.entity;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.resources.ResourceLocation;

public class CleatKnotEntityModel<T extends CleatEntity> extends EntityModel<T> {
    public static final ModelLayerLocation LAYER_LOCATION = new ModelLayerLocation(new ResourceLocation("yblk_ships", "cleat_knot_model"), "main");
    private final ModelPart sides;
    private final ModelPart middle;

    public CleatKnotEntityModel() {
        ModelPart root = createBodyLayer().bakeRoot();
        this.sides = root.getChild("sides");
        this.middle = root.getChild("middle");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition meshdefinition = new MeshDefinition();
        PartDefinition partdefinition = meshdefinition.getRoot();
        PartDefinition sides = partdefinition.addOrReplaceChild("sides", CubeListBuilder.create(), PartPose.offset(0.0F, 21.5F, 0.0F));
        PartDefinition cube_r1 = sides.addOrReplaceChild(
            "cube_r1",
            CubeListBuilder.create()
                .texOffs(0, 5)
                .addBox(-2.5F, 1.5F, -2.5F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F))
                .texOffs(4, 0)
                .addBox(0.5F, 1.5F, 0.5F, 2.0F, 1.0F, 2.0F, new CubeDeformation(0.0F)),
            PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, 0.7854F, 0.0F)
        );
        PartDefinition middle = partdefinition.addOrReplaceChild("middle", CubeListBuilder.create(), PartPose.offset(0.0F, 21.25F, 0.0F));
        PartDefinition cube_r2 = middle.addOrReplaceChild(
            "cube_r2",
            CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -0.25F, -0.5F, 5.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
            PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, -0.7854F, 0.0F)
        );
        PartDefinition cube_r3 = middle.addOrReplaceChild(
            "cube_r3",
            CubeListBuilder.create().texOffs(0, 4).addBox(-2.5F, 0.0F, -0.5F, 5.0F, 3.0F, 1.0F, new CubeDeformation(0.0F)),
            PartPose.offsetAndRotation(0.0F, 0.25F, 0.0F, 0.0F, 0.7854F, 0.0F)
        );
        return LayerDefinition.create(meshdefinition, 16, 16);
    }

    public void setupAnim(T entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch) {
    }

    public ModelPart getSides() {
        return this.sides;
    }

    public void renderToBuffer(
        PoseStack poseStack, VertexConsumer vertexConsumer, int packedLight, int packedOverlay, float red, float green, float blue, float alpha
    ) {
        this.middle.render(poseStack, vertexConsumer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
