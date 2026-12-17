package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.common.entity.IHaveIcons;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public abstract class AbstractSwitchEntity extends AbstractPassthroughHelper implements IHaveIcons {
    protected static final EntityDataAccessor<Boolean> DATA_ID_SWITCH = SynchedEntityData.defineId(AbstractSwitchEntity.class, EntityDataSerializers.BOOLEAN);

    public AbstractSwitchEntity(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.level().isClientSide()) {
            this.setSwitched(!this.getSwitched());
        }

        return InteractionResult.sidedSuccess(this.level().isClientSide());
    }

    public void setSwitched(boolean switched) {
        this.entityData.set(DATA_ID_SWITCH, switched);
    }

    public boolean getSwitched() {
        return (Boolean)this.entityData.get(DATA_ID_SWITCH);
    }

    public boolean canRiderInteract() {
        return true;
    }

    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(DATA_ID_SWITCH, false);
    }

    protected void readAdditionalSaveData(CompoundTag pCompound) {
        this.setSwitched(pCompound.getBoolean("switched"));
    }

    protected void addAdditionalSaveData(CompoundTag pCompound) {
        pCompound.putBoolean("switched", this.getSwitched());
    }
}
