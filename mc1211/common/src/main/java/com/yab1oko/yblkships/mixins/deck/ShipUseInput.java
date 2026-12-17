package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({Minecraft.class})
abstract class ShipUseInput {
    @Redirect(
        method = {"startUseItem"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;isHandsBusy()Z"
        )
    )
    private boolean allowOnboardUseWhileSteering(LocalPlayer player) {
        if (!player.isHandsBusy()) {
            return false;
        } else {
            return player.getVehicle() instanceof WoodenShip ship && Minecraft.getInstance().hitResult instanceof EntityHitResult hit
                ? hit.getEntity() != ship && !(hit.getEntity() instanceof CabinEntrance part && part.belongsTo(ship))
                : true;
        }
    }
}
