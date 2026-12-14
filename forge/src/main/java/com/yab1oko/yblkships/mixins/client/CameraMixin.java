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
    private float f_90557_;
    @Shadow
    private float f_90558_;
    @Shadow
    private float f_90562_;
    @Shadow
    private float f_90563_;

    @Shadow
    public abstract Entity m_90592_();

    @Shadow
    protected abstract void m_90572_(float var1, float var2);

    @Shadow
    protected abstract void m_90584_(double var1, double var3, double var5);

    @Shadow
    protected abstract void m_90568_(double var1, double var3, double var5);

    @Shadow
    protected abstract double m_90566_(double var1);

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
                        this.m_90572_(this.f_90558_ + 180.0F, this.f_90557_);
                    }
                } else {
                    float yaw = rider.getViewYRot(partialTick) + (rowing ? 180 : 0);
                    float pitch = rider.getViewXRot(partialTick);
                    this.m_90572_(reverse ? yaw + 180.0F : yaw, reverse ? -pitch : pitch);
                    this.m_90584_(
                        Mth.lerp(partialTick, ship.xo, ship.getX()),
                        Mth.lerp(partialTick, ship.yo, ship.getY())
                            + (ship instanceof SloopEntity ? 3 : 0)
                            + Mth.lerp(partialTick, this.f_90563_, this.f_90562_),
                        Mth.lerp(partialTick, ship.zo, ship.getZ())
                    );
                    this.m_90568_(-this.m_90566_(4.0F * Math.max(1.0F, ship.getBbWidth())), 0.0, 0.0);
                }
            }
        }
    }
}
