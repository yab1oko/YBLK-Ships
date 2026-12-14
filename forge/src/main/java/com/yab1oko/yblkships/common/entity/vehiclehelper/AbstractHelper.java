package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import javax.annotation.Nullable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

public abstract class AbstractHelper extends Entity {
    public AbstractHelper(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    public void tick() {
        if (!this.isPassenger()) {
            this.kill();
        }

        super.tick();
    }

    @Nullable
    public AbstractVehicle getTrueVehicle() {
        return this.getRootVehicle() instanceof AbstractVehicle vehicle ? vehicle : null;
    }
}
