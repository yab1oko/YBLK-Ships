package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.drakkar.WoodenShip;
import net.minecraft.world.entity.vehicle.Boat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Boat.class})
abstract class ShipInterpolation {
    @Shadow
    private int field_7708;

    @Inject(
        method = {"lerpTo"},
        at = {@At("RETURN")}
    )
    private void followTrackedShip(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport, CallbackInfo info) {
        if ((Object)this instanceof WoodenShip || (Object)this instanceof com.yab1oko.yblkships.rowboat.YblkRowboat) {
            this.field_7708 = Math.min(this.field_7708,
                (Object)this instanceof com.yab1oko.yblkships.rowboat.YblkRowboat ? Math.max(3,steps) : 2);
        }
    }
}
