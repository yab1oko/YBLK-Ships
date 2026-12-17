package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import java.util.ArrayList;

public interface IHaveBlockOnlyCompartments {
    int[] getCanAddOnlyBlocksIndices();

    default ArrayList<AbstractCompartmentEntity> getCanAddOnlyBlocks(AbstractVehicle vehicle) {
        ArrayList<AbstractCompartmentEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getCanAddOnlyBlocksIndices()) {
                if (vehicle.helperAt(i) instanceof AbstractCompartmentEntity compartment) {
                    list.add(compartment);
                }
            }
        }

        return list;
    }

    default ArrayList<AbstractCompartmentEntity> getCanAddOnlyBlocks() {
        return this.getCanAddOnlyBlocks((AbstractVehicle)this);
    }
}
