package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.ColliderEntity;
import java.util.ArrayList;

public interface IHaveColliders {
    int[] getColliderIndices();

    default ArrayList<ColliderEntity> getColliders(AbstractVehicle vehicle) {
        ArrayList<ColliderEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getColliderIndices()) {
                if (vehicle.helperAt(i) instanceof ColliderEntity collider) {
                    list.add(collider);
                }
            }
        }

        return list;
    }

    default ArrayList<ColliderEntity> getColliders() {
        return this.getColliders((AbstractVehicle)this);
    }
}
