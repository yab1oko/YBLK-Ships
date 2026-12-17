package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.YblkShips;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveAnchorWindlass;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveCleats;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveColliders;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveConstructionEntities;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveMasts;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveSailSwitches;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.level.Level;

public class VehiclePart extends Entity {
    protected static final EntityDataAccessor<Float> DATA_ID_COMPARTMENT_ROTATION = SynchedEntityData.defineId(VehiclePart.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> SLOT = SynchedEntityData.defineId(VehiclePart.class, EntityDataSerializers.INT);
    private boolean rotationInitialized;
    private int selfDestructTicks = 0;

    public int slot() {
        return (Integer)this.entityData.get(SLOT);
    }

    public void assignSlot(int slot) {
        this.entityData.set(SLOT, slot);
    }

    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == SLOT && this.getVehicle() instanceof AbstractVehicle ship) {
            ship.invalidateSlotCache();
        }
    }

    public VehiclePart(EntityType<?> entityType, Level level) {
        super(entityType, level);
    }

    public void tick() {
        if (!this.level().isClientSide()) {
            if (!this.isPassenger()) {
                this.selfDestructTicks++;
                if (this.selfDestructTicks++ >= 5) {
                    this.ejectPassengers();
                    this.remove(RemovalReason.DISCARDED);
                }
            }

            if (!(this.getVehicle() instanceof AbstractVehicle vehicle)) {
                return;
            }

            if (!this.rotationInitialized && this.slot() >= 0 && vehicle.hasAllParts()) {
                this.rotationInitialized = true;

                for (int[] i : vehicle.getCompartmentRotationsArray()) {
                    if (this.slot() == i[0]) {
                        this.setCompartmentRotation(i[1]);
                    }
                }
            }

            if (this.getPassengers().isEmpty() && vehicle.hasAllParts()) {
                this.installSlotEquipment(vehicle);
            }
        }

        super.tick();
    }

    protected void positionRider(Entity passenger, MoveFunction moveFunction) {
        if (this.getVehicle() instanceof AbstractVehicle abstractVehicle) {
            double localY = (this.isRemoved() ? 0.01 : getPassengerRidingPosition(passenger).y-getY()) + passenger.getVehicleAttachmentPoint(this).y * -1.0;
            moveFunction.accept(passenger, this.getX(), this.getY() + localY, this.getZ());
            passenger.setPos(this.getX(), this.getY() + localY, this.getZ());
            if (passenger instanceof AbstractCompartmentEntity || passenger instanceof CleatEntity) {
                this.setYRot(abstractVehicle.getYRot());
                passenger.setYRot(this.getYRot() + this.getCompartmentRotation());
            }
        }
    }

    public void installSlotEquipment(AbstractVehicle vehicle) {
        if (!this.tickAddCollider(vehicle)) {
            if (!(vehicle instanceof IHaveCleats) || !this.tickAddCleat((IHaveCleats)vehicle)) {
                if (!(vehicle instanceof IHaveSailSwitches) || !this.tickAddSailSwitch((IHaveSailSwitches)vehicle)) {
                    if (!(vehicle instanceof IHaveAnchorWindlass) || !this.tickAddWindlass((IHaveAnchorWindlass)vehicle)) {
                        if (!(vehicle instanceof IHaveMasts) || !this.tickAddMast((IHaveMasts)vehicle)) {
                            if (!(vehicle instanceof IHaveConstructionEntities) || !this.tickAddConstruction((IHaveConstructionEntities)vehicle)) {
                                if (!this.installEmptyCompartment(vehicle)) {
                                    ;
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    protected boolean tickAddCleat(IHaveCleats vehicle) {
        for (int i : vehicle.getCleatIndices()) {
            if (this.slot() == i && !this.isVehicle()) {
                CleatEntity cleat = (CleatEntity)((EntityType)YblkShipsEntities.VEHICLE_CLEAT_ENTITY.get()).create(this.level());

                assert cleat != null;

                cleat.setPos(this.getX(), this.getY(), this.getZ());
                cleat.setYRot(this.getVehicle().getYRot());
                if (!cleat.startRiding(this)) {
                    YblkShips.LOGGER.error("New Cleat: {} unable to ride Vehicle Part: {}", cleat, this);
                }

                this.level().addFreshEntity(cleat);
                return true;
            }
        }

        return false;
    }

    protected boolean tickAddCollider(IHaveColliders vehicle) {
        for (int i : vehicle.getColliderIndices()) {
            if (this.slot() == i && !this.isVehicle()) {
                ColliderEntity collider = (ColliderEntity)((EntityType)YblkShipsEntities.VEHICLE_COLLIDER_ENTITY.get()).create(this.level());

                assert collider != null;

                collider.setPos(this.getX(), this.getY(), this.getZ());
                if (!collider.startRiding(this)) {
                    YblkShips.LOGGER.error("New Collider: {} unable to ride Vehicle Part: {}", collider, this);
                }

                this.level().addFreshEntity(collider);
                collider.refreshDimensions();
                return true;
            }
        }

        return false;
    }

    public boolean installEmptyCompartment(AbstractVehicle vehicle) {
        for (int i : vehicle.getCompartmentIndices()) {
            if (this.slot() == i && !this.isVehicle()) {
                EmptyCompartmentEntity newCompartment = (EmptyCompartmentEntity)((CompartmentType)YblkShipsEntities.EMPTY_COMPARTMENT_ENTITY.get())
                    .create(this.level());
                if (newCompartment != null) {
                    newCompartment.setYRot(this.getVehicle().getYRot() + this.getCompartmentRotation());
                    newCompartment.setPos(this.getX(), this.getY(), this.getZ());
                    if (!newCompartment.startRiding(this)) {
                        YblkShips.LOGGER.error("New Compartment: {} unable to ride Vehicle Part: {}", newCompartment, this);
                    }

                    this.level().addFreshEntity(newCompartment);
                    return true;
                }
            }
        }

        return false;
    }

    protected boolean tickAddSailSwitch(IHaveSailSwitches vehicle) {
        for (int i : vehicle.getSailSwitchIndices()) {
            if (this.slot() == i && !this.isVehicle()) {
                AbstractSwitchEntity switchEntity = (AbstractSwitchEntity)((EntityType)YblkShipsEntities.SAIL_SWITCH_ENTITY.get()).create(this.level());

                assert switchEntity != null;

                switchEntity.setPos(this.getX(), this.getY(), this.getZ());
                if (!switchEntity.startRiding(this)) {
                    YblkShips.LOGGER.error("New Sail Switch: {} unable to ride Vehicle Part: {}", switchEntity, this);
                }

                this.level().addFreshEntity(switchEntity);
                return true;
            }
        }

        return false;
    }

    protected boolean tickAddWindlass(IHaveAnchorWindlass vehicle) {
        for (int i : vehicle.getWindlassIndices()) {
            if (this.slot() == i && !this.isVehicle()) {
                WindlassSwitchEntity windlass = (WindlassSwitchEntity)((EntityType)YblkShipsEntities.WINDLASS_SWITCH_ENTITY.get()).create(this.level());

                assert windlass != null;

                windlass.setPos(this.getX(), this.getY(), this.getZ());
                if (!windlass.startRiding(this)) {
                    YblkShips.LOGGER.error("New Windlass: {} unable to ride Vehicle Part: {}", windlass, this);
                }

                this.level().addFreshEntity(windlass);
                return true;
            }
        }

        return false;
    }

    protected boolean tickAddMast(IHaveMasts vehicle) {
        for (int i : vehicle.getMastIndices()) {
            if (this.slot() == i && !this.isVehicle()) {
                MastEntity mast = (MastEntity)((EntityType)YblkShipsEntities.MAST_ENTITY.get()).create(this.level());

                assert mast != null;

                mast.setPos(this.getX(), this.getY(), this.getZ());
                mast.setYRot(this.getVehicle().getYRot());
                if (!mast.startRiding(this)) {
                    YblkShips.LOGGER.error("New Mast: {} unable to ride Vehicle Part: {}", mast, this);
                }

                this.level().addFreshEntity(mast);
                return true;
            }
        }

        return false;
    }

    protected boolean tickAddConstruction(IHaveConstructionEntities vehicle) {
        for (int i : vehicle.getConstructionIndices()) {
            if (this.slot() == i && !this.isVehicle()) {
                ConstructionEntity constructionEntity = (ConstructionEntity)((EntityType)YblkShipsEntities.CONSTRUCTION_ENTITY.get()).create(this.level());

                assert constructionEntity != null;

                constructionEntity.setPos(this.getX(), this.getY(), this.getZ());
                constructionEntity.setYRot(this.getVehicle().getYRot());
                if (!constructionEntity.startRiding(this)) {
                    YblkShips.LOGGER.error("New Construction Entity: {} unable to ride Vehicle Part: {}", constructionEntity, this);
                }

                this.level().addFreshEntity(constructionEntity);
                return true;
            }
        }

        return false;
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(SLOT, -1);
        builder.define(DATA_ID_COMPARTMENT_ROTATION, 0.0F);
    }

    public void setCompartmentRotation(float rotation) {
        this.rotationInitialized = true;
        this.entityData.set(DATA_ID_COMPARTMENT_ROTATION, rotation);
    }

    public float getCompartmentRotation() {
        return (Float)this.entityData.get(DATA_ID_COMPARTMENT_ROTATION);
    }

    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        this.assignSlot(compoundTag.contains("shipSlot") ? compoundTag.getInt("shipSlot") : -1);
        if (compoundTag.contains("compartmentRotation")) {
            this.setCompartmentRotation(compoundTag.getFloat("compartmentRotation"));
        }
    }

    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        compoundTag.putInt("shipSlot", this.slot());
        if (this.rotationInitialized) {
            compoundTag.putFloat("compartmentRotation", this.getCompartmentRotation());
        }
    }

    public Component getName() {
        return this.getRootVehicle() instanceof AbstractVehicle vehicle ? vehicle.getName() : super.getName();
    }
}
