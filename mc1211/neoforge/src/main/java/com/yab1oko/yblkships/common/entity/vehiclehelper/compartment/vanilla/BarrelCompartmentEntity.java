package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartment;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.RandomizableContainerCompartmentEntity;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;

public class BarrelCompartmentEntity extends RandomizableContainerCompartmentEntity.RandomizableContainerMenuCompartmentEntity implements BlockCompartment {
    public static final int SLOT_COUNT = 27;
    private static final EntityDataAccessor<BlockState> DATA_ID_DISPLAY_BLOCK = SynchedEntityData.defineId(
        BarrelCompartmentEntity.class, EntityDataSerializers.BLOCK_STATE
    );
    private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
        protected void onOpen(Level level, BlockPos blockPos, BlockState blockState) {
            BarrelCompartmentEntity.this.playSound(SoundEvents.BARREL_OPEN, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
            BarrelCompartmentEntity.this.setDisplayBlockState((BlockState)blockState.setValue(BarrelBlock.OPEN, true));
        }

        protected void onClose(Level level, BlockPos blockPos, BlockState blockState) {
            BarrelCompartmentEntity.this.playSound(SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
            BarrelCompartmentEntity.this.setDisplayBlockState((BlockState)blockState.setValue(BarrelBlock.OPEN, false));
        }

        protected void openerCountChanged(Level level, BlockPos blockPos, BlockState blockState, int count, int openCount) {
        }

        protected boolean isOwnContainer(Player player) {
            if (!(player.containerMenu instanceof ChestMenu)) {
                return false;
            } else {
                Container container = ((ChestMenu)player.containerMenu).getContainer();
                return container == BarrelCompartmentEntity.this;
            }
        }
    };

    public BarrelCompartmentEntity(CompartmentType<? extends BarrelCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level, 27);
    }

    public BarrelCompartmentEntity(CompartmentType<? extends BarrelCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, 27, itemStack);
        this.setDisplayBlockState(
            (BlockState)((BlockState)Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP)).setValue(BarrelBlock.OPEN, false)
        );
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ID_DISPLAY_BLOCK, Blocks.AIR.defaultBlockState());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.isPassenger() && !player.isSecondaryUseActive()) {
            return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        } else {
            InteractionResult interactionResult = super.interact(player, hand);
            if (interactionResult.consumesAction()) {
                player.awardStat(Stats.OPEN_BARREL);
                PiglinAi.angerNearbyPiglins(player, true);
            }

            return interactionResult;
        }
    }

    public void startOpen(Player player) {
        if (!player.isSpectator() || !this.isPassenger()) {
            this.openersCounter.incrementOpeners(player, this.level(), this.blockPosition(), this.getDisplayBlockState());
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (!player.isSpectator() || !this.isPassenger()) {
            this.openersCounter.decrementOpeners(player, this.level(), this.blockPosition(), this.getDisplayBlockState());
        }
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

    public double getPassengersRidingOffset() {
        return 0.4;
    }

    @Override
    public BlockState getDisplayBlockState() {
        return this.isPassenger()
            ? (BlockState)this.entityData.get(DATA_ID_DISPLAY_BLOCK)
            : (BlockState)((BlockState)this.entityData.get(DATA_ID_DISPLAY_BLOCK)).setValue(BarrelBlock.OPEN, true);
    }

    @Override
    public void setDisplayBlockState(BlockState blockState) {
        this.entityData.set(DATA_ID_DISPLAY_BLOCK, blockState);
    }

    @Override
    protected void onPlaced() {
        BlockCompartment.playPlaceSound(this);
    }

    @Override
    protected void onBreak() {
        super.onBreak();
        BlockCompartment.playBreakSound(this);
    }

    @Override
    public double getBuoyancy() {
        return this.tickCount % 21 > 10 ? -0.01 : 0.01;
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
    public AbstractCompartmentEntity.RidingPose getRidingPose() {
        return AbstractCompartmentEntity.RidingPose.STANDING;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory playerInventory) {
        return ChestMenu.threeRows(id, playerInventory, this);
    }
}
