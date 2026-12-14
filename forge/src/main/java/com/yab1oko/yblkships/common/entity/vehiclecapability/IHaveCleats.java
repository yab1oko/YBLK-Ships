package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import java.util.ArrayList;
import java.util.Iterator;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public interface IHaveCleats {
    int[] getCleatIndices();

    float getCleatMovementMultiplier();

    private ArrayList<CleatEntity> getCleats(AbstractVehicle vehicle) {
        ArrayList<CleatEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getCleatIndices()) {
                if (vehicle.helperAt(i) instanceof CleatEntity cleat) {
                    list.add(cleat);
                }
            }
        }

        return list;
    }

    default ArrayList<CleatEntity> getCleats() {
        return this.getCleats((AbstractVehicle)this);
    }

    default boolean isBeingTowed(AbstractVehicle vehicle) {
        if (vehicle.hasAllParts()) {
            Iterator var2 = this.getCleats().iterator();
            if (var2.hasNext()) {
                CleatEntity cleat = (CleatEntity)var2.next();
                return cleat.isLeashed() && vehicle.getDeltaMovement().length() != 0.0;
            }
        }

        return false;
    }

    default boolean isBeingTowed() {
        return this.isBeingTowed((AbstractVehicle)this);
    }

    default void tickCleatInput() {
        AbstractVehicle vehicle = (AbstractVehicle)this;

        for (CleatEntity cleat : this.getCleats()) {
            if (cleat.isLeashed()) {
                Entity leashHolder = cleat.getLeashHolder();
                if (leashHolder != null) {
                    if (leashHolder instanceof Player player) {
                        if (vehicle.collectEntitesToTakeWith().contains(player)) {
                            return;
                        }

                        if (cleat.distanceTo(leashHolder) > 4.0F) {
                            Vec3 vectorToVehicle = leashHolder.getPosition(0.0F).vectorTo(cleat.getPosition(0.0F)).normalize();
                            Vec3 movementVector = new Vec3(vectorToVehicle.x * -0.04F, vehicle.getDeltaMovement().y, vectorToVehicle.z * -0.04F);
                            double vehicleSize = Mth.clamp(vehicle.getBbWidth(), 1.0F, 100.0F);
                            movementVector = movementVector.multiply(1.0 / vehicleSize, 0.0, 1.0 / vehicleSize);
                            double d0 = leashHolder.getPosition(0.0F).x - vehicle.getX();
                            double d2 = leashHolder.getPosition(0.0F).z - vehicle.getZ();
                            float finalRotation = Mth.wrapDegrees((float)(Mth.atan2(d2, d0) * 180.0F / (float)Math.PI) - 90.0F);
                            double difference = leashHolder.getY() - vehicle.getY();
                            if (leashHolder.getY() > vehicle.getY() && difference >= 0.4 && difference <= 1.0 && vehicle.getDeltaMovement().length() < 0.02F) {
                                vehicle.setPos(vehicle.getX(), vehicle.getY() + 0.55F, vehicle.getZ());
                            }

                            float approach = Mth.approachDegrees(vehicle.getYRot(), finalRotation, 6.0F);
                            vehicle.setDeltaMovement(vehicle.getDeltaMovement().add(movementVector));
                            vehicle.setDeltaRotation(-1.0F * (vehicle.getYRot() - approach));
                        }
                    }

                    if (leashHolder instanceof HangingEntity && vehicle.getStatus() != AbstractVehicle.MediumStatus.ON_LAND) {
                        Vec3 vectorToVehicle = leashHolder.getPosition(0.0F).vectorTo(cleat.getPosition(0.0F)).normalize();
                        Vec3 movementVector = new Vec3(vectorToVehicle.x * -0.005F, vehicle.getDeltaMovement().y, vectorToVehicle.z * -0.005F);
                        double d0 = leashHolder.getPosition(0.0F).x - vehicle.getX();
                        double d2 = leashHolder.getPosition(0.0F).z - vehicle.getZ();
                        float finalRotation = Mth.wrapDegrees((float)(Mth.atan2(d2, d0) * 180.0F / (float)Math.PI) - 90.0F);
                        float approach = Mth.approachDegrees(vehicle.getYRot(), finalRotation, 0.5F);
                        if (Mth.degreesDifferenceAbs(vehicle.getYRot(), finalRotation) < 4.0F) {
                            vehicle.setDeltaRotation(0.0F);
                            vehicle.setYRot(vehicle.getYRot());
                        } else {
                            vehicle.setDeltaRotation(-1.0F * (vehicle.getYRot() - approach));
                        }

                        if (cleat.distanceTo(leashHolder) > 2.0F) {
                            vehicle.setDeltaMovement(movementVector);
                        } else {
                            Player player = vehicle.level().getNearestPlayer(vehicle, 96.0);
                            vehicle.setDeltaMovement(Vec3.ZERO);
                        }
                    }
                }
            }
        }
    }
}
