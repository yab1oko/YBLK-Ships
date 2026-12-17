package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import java.util.ArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

public interface ICannonable {
    int[] getCanAddCannonsIndices();

    default ArrayList<CannonEntity> getCannons(AbstractVehicle vehicle) {
        ArrayList<CannonEntity> list = new ArrayList<>();

        for (AbstractCompartmentEntity compartment : this.getCanAddCannons()) {
            if (compartment.getFirstPassenger() instanceof CannonEntity cannonEntity) {
                list.add(cannonEntity);
            }
        }

        return list;
    }

    default ArrayList<AbstractCompartmentEntity> getCanAddCannons(AbstractVehicle vehicle) {
        ArrayList<AbstractCompartmentEntity> list = new ArrayList<>();
        if (vehicle.hasAllParts()) {
            for (int i : this.getCanAddCannonsIndices()) {
                if (vehicle.helperAt(i) instanceof AbstractCompartmentEntity compartment) {
                    list.add(compartment);
                }
            }
        }

        return list;
    }

    default ArrayList<AbstractCompartmentEntity> getCanAddCannons() {
        return this.getCanAddCannons((AbstractVehicle)this);
    }

    default ArrayList<CannonEntity> getCannons() {
        return this.getCannons((AbstractVehicle)this);
    }

}
