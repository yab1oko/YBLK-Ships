package com.yab1oko.yblkships.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.PartDefinition;

final class DeckHardwareGeometry {
    static void cleat(PartDefinition parent, String name, float x, float y, float z, float yaw, int u, int v) {
        PartDefinition mount = parent.addOrReplaceChild(
            name,
            CubeListBuilder.create()
                .texOffs(u, v)
                .addBox(-0.52F, -1.04F, -1.8F, 1.04F, 1.04F, 0.93F)
                .addBox(-0.52F, -1.04F, 0.87F, 1.04F, 1.04F, 0.93F)
                .addBox(-0.675F, -2.1F, -2.175F, 1.35F, 1.06F, 4.35F),
            PartPose.offsetAndRotation(x, y, z, 0.0F, yaw, 0.0F)
        );

        for (int side : new int[]{-1, 1}) {
            mount.addOrReplaceChild(
                "horn" + side,
                CubeListBuilder.create().texOffs(u, v).addBox(-0.675F, -1.06F, side < 0 ? -1.5F : 0.0F, 1.35F, 1.06F, 1.5F),
                PartPose.offsetAndRotation(0.0F, -1.04F, side * 2.15F, side * 0.4F, 0.0F, 0.0F)
            );
        }
    }

    static void lock(PartDefinition parent, float x, float y, float z) {
        PartDefinition mount = parent.addOrReplaceChild(
            x < 0.0F ? "starboard" : "port",
            CubeListBuilder.create()
                .texOffs(129, 169)
                .addBox(-0.96F, -0.62F, -1.9F, 1.92F, 0.62F, 3.8F)
                .texOffs(119, 165)
                .addBox(-0.785F, -1.16F, -1.525F, 1.57F, 0.6F, 3.05F),
            PartPose.offset(x, y, z)
        );

        for (int side : new int[]{-1, 1}) {
            mount.addOrReplaceChild(
                "prong" + side,
                CubeListBuilder.create().texOffs(119, 165).addBox(-0.6F, -1.8F, -0.48F, 1.2F, 1.8F, 0.96F),
                PartPose.offsetAndRotation(0.0F, -1.1F, side * 1.03F, -side * 0.38F, 0.0F, 0.0F)
            );
        }
    }
}
