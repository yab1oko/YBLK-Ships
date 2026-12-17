package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.client.Gunnery;
import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({MouseHandler.class})
abstract class GunAimScroll {
    @Inject(method = {"onScroll"}, at = {@At("HEAD")}, cancellable = true)
    private void yblk$scroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (Gunnery.blockScroll(vertical)) {
            ci.cancel();
        }
    }
}
