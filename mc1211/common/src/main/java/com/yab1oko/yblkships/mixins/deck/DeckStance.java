package com.yab1oko.yblkships.mixins.deck;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.client.CrewAnimation;
import com.yab1oko.yblkships.client.CrewTools;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
abstract class DeckStance {
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void deckPose(LivingEntity entity, float yaw, float partial, PoseStack stack,
                          MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (entity instanceof Mob mob && !com.yab1oko.yblkships.client.SwimPose.apply(mob,
                ((LivingEntityRenderer<?,?>)(Object)this).getModel(),partial,stack)) {
            var model=((LivingEntityRenderer<?,?>)(Object)this).getModel();
            CrewAnimation.apply(mob,model,partial);
            CrewTools.pose(mob,model,partial,stack,buffers,light);
        }
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At("RETURN"))
    private void restorePose(LivingEntity entity, float yaw, float partial, PoseStack stack,
                             MultiBufferSource buffers, int light, CallbackInfo ci) {
        CrewTools.restore(entity);
    }
}