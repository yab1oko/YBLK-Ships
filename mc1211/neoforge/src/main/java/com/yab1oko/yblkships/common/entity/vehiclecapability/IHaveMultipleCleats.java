package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import java.util.ArrayList;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public interface IHaveMultipleCleats extends IHaveCleats {
    @Override
    default void tickCleatInput() {
        AbstractVehicle vehicle = (AbstractVehicle)this;
        int count = 0;
        ArrayList<CleatEntity> cleats = this.getCleats();
        ArrayList<CleatEntity> leashedCleats = new ArrayList<>();

        for (CleatEntity cleat : cleats) {
            if (cleat.isLeashed() && !vehicle.collectEntitesToTakeWith().contains(cleat.getLeashHolder())) {
                leashedCleats.add(cleat);
                count++;
            }
        }

        if (count == 2) {
            CleatEntity cleat1 = leashedCleats.get(0);
            CleatEntity cleat2 = leashedCleats.get(1);
            Entity leashHolder1 = cleat1.getLeashHolder();
            Entity leashHolder2 = cleat2.getLeashHolder();
            if (leashHolder1 != null && leashHolder2 != null) {
                if (leashHolder1.is(leashHolder2)) {
                    count = 1;
                } else {
                    double d0 = leashHolder1.getX() - leashHolder2.getX();
                    double d2 = leashHolder1.getZ() - leashHolder2.getZ();
                    float finalRotation = Mth.wrapDegrees((float)(Mth.atan2(d2, d0) * 180.0F / (float)Math.PI) - 90.0F);
                    float approach = Mth.approachDegrees(vehicle.getYRot(), finalRotation, 0.25F);
                    if (Mth.degreesDifferenceAbs(vehicle.getYRot(), finalRotation) < 1.0) {
                        vehicle.setDeltaRotation(0.0F);
                        vehicle.setYRot(vehicle.getYRot());
                    } else {
                        vehicle.setDeltaRotation(-1.0F * (vehicle.getYRot() - approach));
                    }

                    Vec3 averageLeashHolderPosition = new Vec3(
                        (leashHolder1.getPosition(0.0F).x + leashHolder2.getPosition(0.0F).x) / 2.0,
                        0.0,
                        (leashHolder1.getPosition(0.0F).z + leashHolder2.getPosition(0.0F).z) / 2.0
                    );
                    Vec3 averageCleatPosition = new Vec3(
                        (cleat1.getPosition(0.0F).x + cleat2.getPosition(0.0F).x) / 2.0, 0.0, (cleat1.getPosition(0.0F).z + cleat2.getPosition(0.0F).z) / 2.0
                    );
                    Vec3 vectorToVehicle = averageCleatPosition.vectorTo(averageLeashHolderPosition).normalize();
                    Vec3 movementVector = vectorToVehicle.multiply(0.04, 0.0, 0.04).add(0.0, vehicle.getDeltaMovement().y, 0.0);
                    if (averageCleatPosition.distanceTo(averageLeashHolderPosition) > 1.0) {
                        vehicle.setDeltaMovement(movementVector);
                    } else {
                        vehicle.setDeltaMovement(Vec3.ZERO);
                    }
                }
            }
        }

        if (count == 1) {
            CleatEntity cleatx = leashedCleats.get(0);
            Entity leashHolder = cleatx.getLeashHolder();
            if (leashHolder != null) {
                if (leashHolder instanceof Player) {
                    if (vehicle.distanceTo(leashHolder) > 4.0F) {
                        Vec3 vectorToVehicle = leashHolder.getPosition(0.0F).vectorTo(vehicle.getPosition(0.0F)).normalize();
                        Vec3 movementVector = new Vec3(vectorToVehicle.x * -0.03F, vehicle.getDeltaMovement().y, vectorToVehicle.z * -0.03F);
                        double vehicleSize = Mth.clamp(vehicle.getBbWidth(), 1.0F, 100.0F);
                        movementVector = movementVector.multiply(1.0 / vehicleSize, 0.0, 1.0 / vehicleSize);
                        movementVector = movementVector.multiply(this.getCleatMovementMultiplier(), 0.0, this.getCleatMovementMultiplier());
                        vehicle.setDeltaMovement(movementVector);
                    } else {
                        vehicle.setDeltaMovement(Vec3.ZERO);
                    }
                }

                if (leashHolder instanceof HangingEntity) {
                    Vec3 vectorToVehicle = leashHolder.getPosition(0.0F).vectorTo(vehicle.getPosition(0.0F)).normalize();
                    Vec3 movementVector = new Vec3(vectorToVehicle.x * -0.001F, vehicle.getDeltaMovement().y, vectorToVehicle.z * -0.001F);
                    movementVector = movementVector.multiply(this.getCleatMovementMultiplier(), 0.0, this.getCleatMovementMultiplier());
                    if (cleatx.distanceTo(leashHolder) > 1.0F) {
                        vehicle.setDeltaMovement(movementVector);
                    } else {
                        vehicle.setDeltaMovement(Vec3.ZERO);
                    }
                }
            }
        }

        if (count != 1 && count != 2) {
            for (CleatEntity cleatx : leashedCleats) {
                Entity leashHolder = cleatx.getLeashHolder();
                if (leashHolder != null) {
                    Vec3 vectorToVehicle = leashHolder.getPosition(0.0F).vectorTo(vehicle.getPosition(0.0F)).normalize();
                    double var10002 = vectorToVehicle.x * -0.01F / count;
                    double var10004 = vectorToVehicle.z * -0.01F;
                    Vec3 movementVector = new Vec3(var10002, vehicle.getDeltaMovement().y, var10004 / count);
                    movementVector = movementVector.multiply(this.getCleatMovementMultiplier(), 0.0, this.getCleatMovementMultiplier());
                    if (cleatx.distanceTo(leashHolder) > 1.0F) {
                        vehicle.setDeltaMovement(movementVector);
                    } else {
                        vehicle.setDeltaMovement(Vec3.ZERO);
                    }
                }
            }
        }
    }
}
