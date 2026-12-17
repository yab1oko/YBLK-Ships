package com.yab1oko.yblkships.mixins.deck;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.client.CrewTools;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemInHandLayer.class)
abstract class CrewHands {
    @Inject(method="render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/entity/LivingEntity;FFFFFF)V",
            at=@At("HEAD"),cancellable=true)
    private void stowEquipment(PoseStack pose,MultiBufferSource buffers,int light,LivingEntity entity,
            float stride,float speed,float partial,float age,float yaw,float pitch,CallbackInfo ci) {
        if(CrewTools.active(entity))ci.cancel();
    }
}
