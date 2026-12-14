package com.yab1oko.yblkships.fabric.client.mixin;

import com.yab1oko.yblkships.fabric.SailingShip;
import com.yab1oko.yblkships.fabric.client.ShipClientOptions;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin({Camera.class})
abstract class RowingCamera {
    @Shadow
    public abstract Entity method_19331();

    @ModifyArg(
        method = {"setup"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;setRotation(FF)V",
            ordinal = 0
        ),
        index = 0
    )
    private float rowingView(float viewYaw) {
        Entity rider = this.method_19331();
        if (rider != null && rider.getVehicle() instanceof SailingShip ship && ship.isRower(rider)) {
            boolean aftView = Minecraft.getInstance().options.getCameraType().isFirstPerson() && ShipClientOptions.authenticRowerCamera;
            return Mth.wrapDegrees(viewYaw + (aftView ? 0 : 180));
        } else {
            return viewYaw;
        }
    }
}
