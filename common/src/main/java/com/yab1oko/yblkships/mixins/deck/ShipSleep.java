package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.drakkar.WoodenShip;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntity.class})
abstract class ShipSleep {
    @Inject(
        method = {"checkBedExists"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void shipBedExists(CallbackInfoReturnable<Boolean> result) {
        if (WoodenShip.berthOf((LivingEntity)(Object)this) != null) {
            result.setReturnValue(true);
        }
    }

    @Inject(
        method = {"getBedOrientation"},
        at = {@At("HEAD")},
        cancellable = true
    )
    private void shipBedDirection(CallbackInfoReturnable<Direction> result) {
        WoodenShip ship = WoodenShip.berthOf((LivingEntity)(Object)this);
        if (ship != null) {
            result.setReturnValue(Direction.fromYRot(ship.getYRot()));
        }
    }
}
