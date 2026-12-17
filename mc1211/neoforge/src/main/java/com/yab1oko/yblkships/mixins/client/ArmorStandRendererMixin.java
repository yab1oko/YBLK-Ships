package com.yab1oko.yblkships.mixins.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import net.minecraft.client.renderer.entity.ArmorStandRenderer;
import net.minecraft.world.entity.decoration.ArmorStand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ArmorStandRenderer.class})
public abstract class ArmorStandRendererMixin {
    @Inject(
        method = {"setupRotations(Lnet/minecraft/world/entity/decoration/ArmorStand;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V"},
        at = {@At("HEAD")},
        cancellable = true
    )
    public void injectTurnWithVehicle(
        ArmorStand pEntityLiving, PoseStack pPoseStack, float pAgeInTicks, float pRotationYaw, float pPartialTicks, float scale, CallbackInfo ci
    ) {
        if (pEntityLiving.getVehicle() instanceof EmptyCompartmentEntity vehicle) {
            pPoseStack.mulPose(Axis.YP.rotationDegrees(180.0F - vehicle.getYRot()));
            ci.cancel();
        }
    }
}
