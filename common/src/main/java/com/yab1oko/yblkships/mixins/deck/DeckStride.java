package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.client.DeckAvatars;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class DeckStride {
    @Inject(method = "calculateEntityAnimation", at = @At("HEAD"), cancellable = true)
    private void deckStep(boolean flying, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity)(Object)this;
        if (entity.level().isClientSide && DeckAvatars.controlsStride(entity)) ci.cancel();
    }
}