package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.SailSwitchEntity;
import java.util.ArrayList;

public interface IHaveSailSwitches {
    int[] getSailSwitchIndices();

    default ArrayList<SailSwitchEntity> getSailSwitches(AbstractVehicle vehicle) {
        ArrayList<SailSwitchEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getSailSwitchIndices()) {
                if (vehicle.helperAt(i) instanceof SailSwitchEntity switchEntity) {
                    list.add(switchEntity);
                }
            }
        }

        return list;
    }

    default ArrayList<SailSwitchEntity> getSailSwitches() {
        return this.getSailSwitches((AbstractVehicle)this);
    }
}
