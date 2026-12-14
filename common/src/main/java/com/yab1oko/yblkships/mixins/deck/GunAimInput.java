package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.client.Gunnery;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Minecraft.class})
abstract class GunAimInput {
    @Inject(method = {"startUseItem"}, at = {@At("HEAD")}, cancellable = true)
    private void yblk$use(CallbackInfo ci) {
        if (Gunnery.blockUse()) {
            ci.cancel();
        }
    }

    @Inject(method = {"startAttack"}, at = {@At("HEAD")}, cancellable = true)
    private void yblk$attack(CallbackInfoReturnable<Boolean> cir) {
        if (Gunnery.blockAttack()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = {"continueAttack"}, at = {@At("HEAD")}, cancellable = true)
    private void yblk$hold(boolean leftClick, CallbackInfo ci) {
        if (leftClick && Gunnery.active()) {
            ci.cancel();
        }
    }
}
