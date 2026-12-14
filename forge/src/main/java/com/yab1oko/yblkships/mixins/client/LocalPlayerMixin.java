package com.yab1oko.yblkships.mixins.client;

import com.mojang.authlib.GameProfile;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LocalPlayer.class})
public abstract class LocalPlayerMixin extends AbstractClientPlayer {
    @Shadow
    public Input f_108618_;
    @Shadow
    private boolean f_108611_;

    public LocalPlayerMixin(ClientLevel level, GameProfile profile) {
        super(level, profile);
    }

    @Inject(
        method = {"rideTick"},
        at = {@At("TAIL")}
    )
    void injectMovementCapture(CallbackInfo ci) {
        if (this.getVehicle() instanceof EmptyCompartmentEntity compartmentEntity) {
            compartmentEntity.setInput(this.f_108618_.left, this.f_108618_.right, this.f_108618_.up, this.f_108618_.down);
            this.f_108611_ = this.f_108611_ | (this.f_108618_.left || this.f_108618_.right || this.f_108618_.up || this.f_108618_.down);
        }
    }
}
