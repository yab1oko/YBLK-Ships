package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.client.Gunnery;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import com.yab1oko.yblkships.physics.HullCollision;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value=Camera.class, priority=800)
abstract class FleetCamera {
    @Shadow
    public abstract Entity getEntity();

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @org.spongepowered.asm.mixin.injection.Inject(method = "setup", at = @At("HEAD"))
    private void alignHelm(net.minecraft.world.level.BlockGetter world, Entity viewer, boolean detached,
                           boolean inverse, float partial, org.spongepowered.asm.mixin.injection.callback.CallbackInfo ci) {
        com.yab1oko.yblkships.client.HelmView.align(viewer);
    }

    @Inject(method = "setup", at = @At("TAIL"))
    private void yblk$gunEye(net.minecraft.world.level.BlockGetter world, Entity viewer, boolean detached, boolean inverse, float partial, CallbackInfo ci) {
        var shift=com.yab1oko.yblkships.client.OceanMotion.cameraShift(viewer,partial);
        if (shift!=net.minecraft.world.phys.Vec3.ZERO) {
            var eye=((Camera)(Object)this).getPosition();
            this.setPosition(eye.x+shift.x,eye.y+shift.y,eye.z+shift.z);
        }
        if (detached) {
            return;
        }

        Gunnery.Eye eye = Gunnery.view(partial);
        if (eye != null) {
            this.setPosition(eye.x, eye.y, eye.z);
            this.setRotation(eye.yaw, eye.pitch);
        }
    }

    @ModifyArg(
        method = {"setup"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;getMaxZoom(F)F"
        ),
        index = 0
    )
    private float distanceForHull(float normal) {
        Entity rider = this.getEntity();
        if (rider == null) {
            return normal;
        } else {
            Entity hull = rider.getRootVehicle();
            if (hull instanceof HullCollision.Vessel vessel && hull != rider) {
                return Math.max(normal, (float) vessel.hull().halfLength() * 2.6F);
            } else {
                return hull instanceof WoodenShip ? 11.0F : normal;
            }
        }
    }
}
