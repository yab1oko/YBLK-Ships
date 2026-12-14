package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.LidCompartment;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.RandomizableContainerCompartmentEntity;
import com.yab1oko.yblkships.util.CommonHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public class ChestCompartmentEntity extends RandomizableContainerCompartmentEntity.RandomizableContainerMenuCompartmentEntity implements LidCompartment {
    public static final byte CONTAINER_OPEN = 1;
    public static final byte CONTAINER_CLOSE = 2;
    public static final int SLOT_COUNT = 27;
    private final ChestLidController chestLidController = new ChestLidController();
    private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
        protected void onOpen(Level level, BlockPos blockPos, BlockState blockState) {
            ChestCompartmentEntity.this.playSound(SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        }

        protected void onClose(Level level, BlockPos blockPos, BlockState blockState) {
            ChestCompartmentEntity.this.playSound(SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        }

        protected void openerCountChanged(Level level, BlockPos blockPos, BlockState blockState, int count, int openCount) {
            ChestCompartmentEntity.this.signalOpenCount(level, (byte)openCount);
        }

        protected boolean isOwnContainer(Player player) {
            if (!(player.containerMenu instanceof ChestMenu)) {
                return false;
            } else {
                Container container = ((ChestMenu)player.containerMenu).getContainer();
                return container == ChestCompartmentEntity.this;
            }
        }
    };

    public ChestCompartmentEntity(CompartmentType<? extends ChestCompartmentEntity> compartmentType, Level level) {
        this(compartmentType, level, 27);
    }

    public ChestCompartmentEntity(CompartmentType<? extends ChestCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        this(compartmentType, level, 27, itemStack);
    }

    protected ChestCompartmentEntity(CompartmentType<? extends ChestCompartmentEntity> compartmentType, Level level, int slotCount) {
        super(compartmentType, level, slotCount);
    }

    protected ChestCompartmentEntity(CompartmentType<? extends ChestCompartmentEntity> compartmentType, Level level, int slotCount, ItemStack itemStack) {
        super(compartmentType, level, slotCount, itemStack);
    }

    @Override
    public void tick() {
        super.tick();
        this.chestLidController.tickLid();
        if (!this.isRemoved() && !this.level().isClientSide()) {
            this.openersCounter.recheckOpeners(this.level(), this.blockPosition(), Blocks.AIR.defaultBlockState());
        }
    }

    public void handleEntityEvent(byte dataID) {
        switch (dataID) {
            case 1:
                this.chestLidController.shouldBeOpen(true);
                break;
            case 2:
                this.chestLidController.shouldBeOpen(false);
        }

        super.handleEntityEvent(dataID);
    }

    @Override
    protected void onHurt(DamageSource damageSource) {
        CommonHelper.playHitSound(this::playSound, SoundType.WOOD);
    }

    @Override
    protected void onPlaced() {
        CommonHelper.playPlaceSound(this::playSound, SoundType.WOOD);
    }

    @Override
    protected void onBreak() {
        super.onBreak();
        CommonHelper.playBreakSound(this::playSound, SoundType.WOOD);
    }

    public void startOpen(Player player) {
        if (!this.isRemoved() && !player.isSpectator() || !this.isPassenger()) {
            this.openersCounter.incrementOpeners(player, this.level(), this.blockPosition(), Blocks.AIR.defaultBlockState());
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (!this.isRemoved() && !player.isSpectator() || !this.isPassenger()) {
            this.openersCounter.decrementOpeners(player, this.level(), this.blockPosition(), Blocks.AIR.defaultBlockState());
        }
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory playerInventory) {
        return ChestMenu.threeRows(id, playerInventory, this);
    }

    @Override
    public float getOpenNess(float partialTicks) {
        return this.chestLidController.getOpenness(partialTicks);
    }

    private void signalOpenCount(Level level, byte openCount) {
        level.broadcastEntityEvent(this, (byte)(openCount > 0 ? 1 : 2));
    }

    @Override
    public ItemStack getDropStack() {
        return new ItemStack(Blocks.CHEST.asItem());
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return new ItemStack(Blocks.CHEST.asItem());
    }
}
