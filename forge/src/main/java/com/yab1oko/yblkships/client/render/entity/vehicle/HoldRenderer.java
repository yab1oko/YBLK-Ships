package com.yab1oko.yblkships.client.render.entity.vehicle;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class HoldRenderer {
    static void render(AbstractVehicle ship, float yaw, PoseStack pose, MultiBufferSource buffers, int light) {
        CompoundTag models = ship.holdModels();

        for (String key : models.getAllKeys()) {
            int slot = Integer.parseInt(key);
            Vec3 offset = ship.slotWorldPosition(slot).subtract(ship.position()).yRot((float)Math.toRadians(ship.getYRot() - yaw));
            pose.pushPose();
            pose.translate(offset.x, offset.y + 0.36, offset.z);
            CompoundTag model = models.getCompound(key);
            pose.mulPose(Axis.YP.rotationDegrees(-yaw - 90 * model.getInt("Facing")));
            pose.scale(0.8F, 0.8F, 0.8F);
            Minecraft.getInstance()
                .getItemRenderer()
                .renderStatic(
                    new ItemStack(model.getBoolean("Barrel") ? Items.BARREL : Items.CHEST),
                    ItemDisplayContext.NONE,
                    light,
                    OverlayTexture.NO_OVERLAY,
                    pose,
                    buffers,
                    ship.level(),
                    ship.getId()
                );
            pose.popPose();
        }
    }
}
