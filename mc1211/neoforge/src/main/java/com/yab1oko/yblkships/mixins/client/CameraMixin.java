package com.yab1oko.yblkships.mixins.client;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehicle.RowboatEntity;
import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.events.config.YblkShipsConfig;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({Camera.class})
public abstract class CameraMixin {
    @Shadow
    private float xRot;
    @Shadow
    private float yRot;
    @Shadow
    private float eyeHeight;
    @Shadow
    private float eyeHeightOld;

    @Shadow
    public abstract Entity getEntity();

    @Shadow
    protected abstract void setRotation(float var1, float var2);

    @Shadow
    protected abstract void setPosition(double var1, double var3, double var5);

    @Shadow
    protected abstract void move(float var1, float var3, float var5);

    @Shadow
    protected abstract float getMaxZoom(float var1);

    @Inject(
        method = {"setup"},
        at = {@At("TAIL")}
    )
    private void positionShipCamera(BlockGetter level, Entity rider, boolean detached, boolean reverse, float partialTick, CallbackInfo ci) {
        if (rider.getVehicle() instanceof EmptyCompartmentEntity seat) {
            AbstractVehicle ship = seat.getTrueVehicle();
            if (ship != null) {
                boolean rowing = ship instanceof RowboatEntity && ship.getPilotCompartment() == seat;
                if (!detached) {
                    if (rowing && !(Boolean)YblkShipsConfig.CLIENT.authenticRowerCamera.get()) {
                        this.setRotation(this.yRot + 180.0F, this.xRot);
                    }
                } else {
                    float yaw = rider.getViewYRot(partialTick) + (rowing ? 180 : 0);
                    float pitch = rider.getViewXRot(partialTick);
                    this.setRotation(reverse ? yaw + 180.0F : yaw, reverse ? -pitch : pitch);
                    this.setPosition(
                        Mth.lerp(partialTick, ship.xo, ship.getX()),
                        Mth.lerp(partialTick, ship.yo, ship.getY())
                            + (ship instanceof SloopEntity ? 3 : 0)
                            + Mth.lerp(partialTick, this.eyeHeightOld, this.eyeHeight),
                        Mth.lerp(partialTick, ship.zo, ship.getZ())
                    );
                    this.move(-this.getMaxZoom(4.0F * Math.max(1.0F, ship.getBbWidth())), 0.0F, 0.0F);
                }
            }
        }
    }
}
