package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment;

import com.yab1oko.yblkships.YblkShips;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.util.YblkShipsTags;
import javax.annotation.Nullable;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class BlockCompartmentEntity extends AbstractCompartmentEntity implements BlockCompartment {
    private static final EntityDataAccessor<BlockState> DATA_ID_DISPLAY_BLOCK = SynchedEntityData.defineId(
        BlockCompartmentEntity.class, EntityDataSerializers.BLOCK_STATE
    );

    public BlockCompartmentEntity(CompartmentType<? extends BlockCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    public BlockCompartmentEntity(CompartmentType<? extends BlockCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level);
        if (itemStack.getItem() instanceof BlockItem blockItem) {
            this.setDisplayBlockState(blockItem.getBlock().defaultBlockState());
        } else {
            if (SharedConstants.IS_RUNNING_IN_IDE) {
                YblkShips.LOGGER
                    .warn("Inspect {} a dev likely broke the tag. Otherwise {} is at fault", YblkShipsTags.Items.CAN_PLACE_IN_COMPARTMENTS, compartmentType);
            }

            YblkShips.LOGGER.debug("A block compartment was created using a stack of {} but it's not a BlockItem", itemStack);
            YblkShips.LOGGER.debug("Please inspect {} for any items that don't have a block form", YblkShipsTags.Items.CAN_PLACE_IN_COMPARTMENTS);
        }
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ID_DISPLAY_BLOCK, Blocks.AIR.defaultBlockState());
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        BlockCompartment.saveBlockstate(this, compoundTag);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        BlockCompartment.readBlockstate(this, compoundTag);
    }

    @Override
    protected void onHurt(DamageSource damageSource) {
        BlockCompartment.playHitSound(this);
    }

    @Override
    protected void onBreak() {
        BlockCompartment.playBreakSound(this);
    }

    @Override
    public ItemStack getDropStack() {
        return new ItemStack(this.getDisplayBlockState().getBlock());
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return new ItemStack(this.getDisplayBlockState().getBlock());
    }

    @Override
    protected void onPlaced() {
        BlockCompartment.playPlaceSound(this);
    }

    @Override
    public BlockState getDisplayBlockState() {
        return (BlockState)this.entityData.get(DATA_ID_DISPLAY_BLOCK);
    }

    @Override
    public void setDisplayBlockState(BlockState blockState) {
        this.entityData.set(DATA_ID_DISPLAY_BLOCK, blockState);
    }
}
