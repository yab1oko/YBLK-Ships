package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.ConstructionEntity;
import java.util.ArrayList;

public interface IHaveConstructionEntities {
    int[] getConstructionIndices();

    default ArrayList<ConstructionEntity> getConstructionEntities(AbstractVehicle vehicle) {
        ArrayList<ConstructionEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getConstructionIndices()) {
                if (vehicle.helperAt(i) instanceof ConstructionEntity constructionEntity) {
                    list.add(constructionEntity);
                }
            }
        }

        return list;
    }

    default ArrayList<ConstructionEntity> getConstructionEntities() {
        return this.getConstructionEntities((AbstractVehicle)this);
    }
}
