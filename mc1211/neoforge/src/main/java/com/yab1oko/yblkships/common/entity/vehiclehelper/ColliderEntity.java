package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.common.entity.IHaveIcons;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.Level;

public class ColliderEntity extends AbstractPassthroughHelper implements IHaveIcons {
    public ColliderEntity(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        if (this.tickCount < 20) {
            this.refreshDimensions();
        }

        super.tick();
    }

    public boolean canCollideWith(Entity other) {
        return canVehicleCollide(this, other);
    }

    public boolean canBeCollidedWith() {
        return true;
    }

    public static boolean canVehicleCollide(Entity vehicle, Entity entity) {
        return !(entity instanceof AbstractVehicle) && !(entity instanceof AbstractCompartmentEntity)
            ? (entity.canBeCollidedWith() || entity.isPushable()) && !vehicle.isPassengerOfSameVehicle(entity)
            : false;
    }

    protected void readAdditionalSaveData(CompoundTag pCompound) {
    }

    public void onSyncedDataUpdated(EntityDataAccessor<?> pKey) {
    }

    protected void addAdditionalSaveData(CompoundTag pCompound) {
    }

    public EntityDimensions getDimensions(Pose pPose) {
        return this.getRootVehicle() instanceof AbstractVehicle vehicle
            ? EntityDimensions.scalable(vehicle.getDefaultColliderDimensions()[0], vehicle.getDefaultColliderDimensions()[1])
            : super.getDimensions(pPose);
    }
}
