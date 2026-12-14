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
    public abstract Entity method_19331();

    @Shadow
    protected abstract void method_19327(double x, double y, double z);

    @Shadow
    protected abstract void method_19325(float yaw, float pitch);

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
            this.method_19327(eye.x+shift.x,eye.y+shift.y,eye.z+shift.z);
        }
        if (detached) {
            return;
        }

        Gunnery.Eye eye = Gunnery.view(partial);
        if (eye != null) {
            this.method_19327(eye.x, eye.y, eye.z);
            this.method_19325(eye.yaw, eye.pitch);
        }
    }

    @ModifyArg(
        method = {"setup"},
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;getMaxZoom(D)D"
        ),
        index = 0
    )
    private double distanceForHull(double normal) {
        Entity rider = this.method_19331();
        if (rider == null) {
            return normal;
        } else {
            Entity hull = rider.getRootVehicle();
            if (hull instanceof HullCollision.Vessel vessel && hull != rider) {
                return Math.max(normal, vessel.hull().halfLength() * 2.6);
            } else {
                return hull instanceof WoodenShip ? 11.0 : normal;
            }
        }
    }
}
