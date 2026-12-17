package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.YblkShips;
import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import java.util.ArrayList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class WindlassSwitchEntity extends AbstractSwitchEntity {
    protected static final EntityDataAccessor<Float> DATA_ID_ANCHOR_DISTANCE = SynchedEntityData.defineId(
        WindlassSwitchEntity.class, EntityDataSerializers.FLOAT
    );
    protected static final EntityDataAccessor<Boolean> DATA_ID_ANCHORED = SynchedEntityData.defineId(WindlassSwitchEntity.class, EntityDataSerializers.BOOLEAN);

    public WindlassSwitchEntity(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.isVehicle()) {
            AnchorEntity anchor = (AnchorEntity)((EntityType)YblkShipsEntities.ANCHOR_ENTITY.get()).create(this.level());

            assert anchor != null;

            anchor.setPos(this.getX(), this.getY(), this.getZ());
            if (!anchor.startRiding(this)) {
                YblkShips.LOGGER.error("New Anchor: {} unable to ride Windlass: {}", anchor, this);
            }

            this.level().addFreshEntity(anchor);
        }

        if (this.getFirstPassenger() instanceof AnchorEntity anchorx) {
            if (this.getAnchorDistance() > 0.0F
                && !this.level().getBlockState(anchorx.blockPosition()).isAir()
                && this.level().getFluidState(anchorx.blockPosition()).isEmpty()) {
                this.setAnchored(true);
            } else {
                this.setAnchored(false);
            }
        }

        if (this.getSwitched() && this.getAnchorDistance() < 100.0F && !this.getAnchored()) {
            this.setAnchorDistance(this.getAnchorDistance() + 0.1F);
        } else if (this.getAnchorDistance() > 0.0F && !this.getSwitched()) {
            this.setAnchorDistance(this.getAnchorDistance() - 0.1F);
        }
    }

    protected void positionRider(Entity pPassenger, MoveFunction pCallback) {
        if (this.hasPassenger(pPassenger)) {
            pCallback.accept(pPassenger, this.getX() + 0.05, this.getY() - this.getAnchorDistance(), this.getZ() + 0.05);
        }
    }

    public Vec3 getRopeHoldPosition(float pPartialTicks) {
        return this.getPosition(pPartialTicks).add(0.0, 0.35, 0.0);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ID_ANCHOR_DISTANCE, 0.0F);
        builder.define(DATA_ID_ANCHORED, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag pCompound) {
        super.readAdditionalSaveData(pCompound);
        this.setAnchorDistance(pCompound.getFloat("anchorDistance"));
        this.setAnchored(pCompound.getBoolean("isAnchored"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag pCompound) {
        super.addAdditionalSaveData(pCompound);
        pCompound.putFloat("anchorDistance", this.getAnchorDistance());
        pCompound.putBoolean("isAnchored", this.getAnchored());
    }

    public void setAnchorDistance(float distance) {
        this.entityData.set(DATA_ID_ANCHOR_DISTANCE, Mth.clamp(distance, 0.0F, 100.0F));
    }

    public float getAnchorDistance() {
        return (Float)this.entityData.get(DATA_ID_ANCHOR_DISTANCE);
    }

    public void setAnchored(boolean anchored) {
        this.entityData.set(DATA_ID_ANCHORED, anchored);
    }

    public boolean getAnchored() {
        return (Boolean)this.entityData.get(DATA_ID_ANCHORED);
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        ArrayList<IngameOverlays.IconState> states = new ArrayList<>();
        if (this.getRootVehicle() instanceof AbstractVehicle) {
            if (this.getSwitched()) {
                states.add(IngameOverlays.IconState.ANCHOR_ARROW_UP);
            } else {
                states.add(IngameOverlays.IconState.ANCHOR_ARROW_DOWN);
            }
        }

        return states;
    }
}
