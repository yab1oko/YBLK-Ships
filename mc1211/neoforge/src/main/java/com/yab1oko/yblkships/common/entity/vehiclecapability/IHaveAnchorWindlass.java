package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.WindlassSwitchEntity;
import java.util.ArrayList;
import net.minecraft.world.phys.Vec3;

public interface IHaveAnchorWindlass {
    int[] getWindlassIndices();

    default ArrayList<WindlassSwitchEntity> getWindlasses(AbstractVehicle vehicle) {
        ArrayList<WindlassSwitchEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getWindlassIndices()) {
                if (vehicle.helperAt(i) instanceof WindlassSwitchEntity windlass) {
                    list.add(windlass);
                }
            }
        }

        return list;
    }

    default ArrayList<WindlassSwitchEntity> getWindlasses() {
        return this.getWindlasses((AbstractVehicle)this);
    }

    default void tickAnchorInput() {
        for (WindlassSwitchEntity windlass : this.getWindlasses()) {
            if (windlass.getAnchored()) {
                ((AbstractVehicle)this).setDeltaMovement(Vec3.ZERO);
            }
        }
    }

    default boolean isAnchorDown() {
        for (WindlassSwitchEntity windlass : this.getWindlasses()) {
            if (windlass.getAnchored()) {
                return true;
            }
        }

        return false;
    }
}
