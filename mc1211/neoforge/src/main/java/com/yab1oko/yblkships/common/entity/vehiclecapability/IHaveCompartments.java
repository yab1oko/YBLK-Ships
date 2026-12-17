package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import java.util.ArrayList;

public interface IHaveCompartments {
    int[] getCompartmentIndices();

    int[][] getCompartmentRotationsArray();

    int getCompartmentRotation(int var1);

    private ArrayList<AbstractCompartmentEntity> getCompartments(AbstractVehicle vehicle) {
        ArrayList<AbstractCompartmentEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getCompartmentIndices()) {
                if (vehicle.helperAt(i) instanceof AbstractCompartmentEntity compartment) {
                    list.add(compartment);
                }
            }
        }

        return list;
    }

    default ArrayList<AbstractCompartmentEntity> getCompartments() {
        return this.getCompartments((AbstractVehicle)this);
    }
}
