package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.MastEntity;
import java.util.ArrayList;

public interface IHaveMasts {
    int[] getMastIndices();

    default ArrayList<MastEntity> getMasts(AbstractVehicle vehicle) {
        ArrayList<MastEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getMastIndices()) {
                if (vehicle.helperAt(i) instanceof MastEntity mast) {
                    list.add(mast);
                }
            }
        }

        return list;
    }

    default ArrayList<MastEntity> getMasts() {
        return this.getMasts((AbstractVehicle)this);
    }
}
