package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.LidCompartment;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.SimpleBlockMenuCompartment;
import com.yab1oko.yblkships.util.CommonHelper;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.PlayerEnderChestContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;

public class EnderChestCompartmentEntity extends AbstractCompartmentEntity implements SimpleBlockMenuCompartment, LidCompartment {
    public static final byte CONTAINER_OPEN = 1;
    public static final byte CONTAINER_CLOSE = 2;
    private static final Component CONTAINER_TITLE = Component.translatable("container.enderchest");
    private final ChestLidController chestLidController = new ChestLidController();
    private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
        protected void onOpen(Level level, BlockPos blockPos, BlockState blockState) {
            EnderChestCompartmentEntity.this.playSound(SoundEvents.ENDER_CHEST_OPEN, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        }

        protected void onClose(Level level, BlockPos blockPos, BlockState blockState) {
            EnderChestCompartmentEntity.this.playSound(SoundEvents.ENDER_CHEST_CLOSE, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        }

        protected void openerCountChanged(Level level, BlockPos blockPos, BlockState blockState, int count, int openCount) {
            EnderChestCompartmentEntity.this.signalOpenCount(level, (byte)openCount);
        }

        protected boolean isOwnContainer(Player player) {
            return false;
        }
    };

    public EnderChestCompartmentEntity(CompartmentType<? extends EnderChestCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    @Override
    public void tick() {
        super.tick();
        this.chestLidController.tickLid();
        if (!this.isRemoved() && this.level().isClientSide()) {
            for (int i = 0; i < 2; i++) {
                this.level()
                    .addParticle(
                        ParticleTypes.PORTAL,
                        this.getRandomX(0.5),
                        this.getRandomY() - 0.25,
                        this.getRandomZ(0.5),
                        (this.random.nextDouble() - 0.5) * 2.0,
                        -this.random.nextDouble(),
                        (this.random.nextDouble() - 0.5) * 2.0
                    );
            }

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

    public InteractionResult interact(Player player, InteractionHand hand) {
        player.openMenu(this.getMenuProvider());
        this.gameEvent(GameEvent.CONTAINER_OPEN, player);
        player.awardStat(Stats.OPEN_ENDERCHEST);
        PiglinAi.angerNearbyPiglins(player, true);
        return InteractionResult.sidedSuccess(player.level().isClientSide());
    }

    public void startOpen(Player player) {
        if (!this.isRemoved() && !player.isSpectator() || !this.isPassenger()) {
            this.openersCounter.incrementOpeners(player, this.level(), this.blockPosition(), Blocks.AIR.defaultBlockState());
        }
    }

    public void stopOpen(Player player) {
        if (!this.isRemoved() && !player.isSpectator() || !this.isPassenger()) {
            this.openersCounter.decrementOpeners(player, this.level(), this.blockPosition(), Blocks.AIR.defaultBlockState());
        }
    }

    @Override
    public float getOpenNess(float partialTicks) {
        return this.chestLidController.getOpenness(partialTicks);
    }

    private void signalOpenCount(Level level, byte openCount) {
        level.broadcastEntityEvent(this, (byte)(openCount > 0 ? 1 : 2));
    }

    @Override
    protected void onPlaced() {
        CommonHelper.playPlaceSound(this::playSound, SoundType.STONE);
    }

    @Override
    protected void onHurt(DamageSource damageSource) {
        CommonHelper.playHitSound(this::playSound, SoundType.STONE);
    }

    @Override
    protected void onBreak() {
        CommonHelper.playBreakSound(this::playSound, SoundType.STONE);
    }

    @Override
    public ItemStack getDropStack() {
        return new ItemStack(Blocks.ENDER_CHEST);
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return new ItemStack(Blocks.ENDER_CHEST);
    }

    @Override
    public int getCompartmentBlockLight() {
        return 7;
    }

    @Override
    public double getBuoyancy() {
        return -0.02;
    }

    @Override
    public MenuProvider getMenuProvider() {
        return new SimpleMenuProvider(this::createMenu, CONTAINER_TITLE);
    }

    private AbstractContainerMenu createMenu(int id, Inventory playerInventory, final Player player) {
        class EnderChestContainerWrapper extends SimpleContainer {
            private final PlayerEnderChestContainer enderChestInventory = player.getEnderChestInventory();

            EnderChestContainerWrapper() {
                super(new ItemStack[0]);
            }

            public ItemStack getItem(int slotIndex) {
                return this.enderChestInventory.getItem(slotIndex);
            }

            public List<ItemStack> removeAllItems() {
                return this.enderChestInventory.removeAllItems();
            }

            public ItemStack removeItem(int slotIndex, int count) {
                return this.enderChestInventory.removeItem(slotIndex, count);
            }

            public ItemStack removeItemType(Item item, int amount) {
                return this.enderChestInventory.removeItemType(item, amount);
            }

            public ItemStack addItem(ItemStack itemStack) {
                return this.enderChestInventory.addItem(itemStack);
            }

            public boolean canAddItem(ItemStack itemStack) {
                return this.enderChestInventory.canAddItem(itemStack);
            }

            public ItemStack removeItemNoUpdate(int slotIndex) {
                return this.enderChestInventory.removeItemNoUpdate(slotIndex);
            }

            public void setItem(int slotIndex, ItemStack itemStack) {
                this.enderChestInventory.setItem(slotIndex, itemStack);
            }

            public int getContainerSize() {
                return this.enderChestInventory.getContainerSize();
            }

            public boolean isEmpty() {
                return this.enderChestInventory.isEmpty();
            }

            public void setChanged() {
                this.enderChestInventory.setChanged();
            }

            public boolean stillValid(Player playerx) {
                return CommonHelper.stillValidEntity(EnderChestCompartmentEntity.this, player) && super.stillValid(player);
            }

            public void clearContent() {
                this.enderChestInventory.clearContent();
            }

            public void fillStackedContents(StackedContents stackedContents) {
                this.enderChestInventory.fillStackedContents(stackedContents);
            }

            public String toString() {
                return this.enderChestInventory.toString();
            }

            public void fromTag(ListTag containerNBT) {
                this.enderChestInventory.fromTag(containerNBT, registryAccess());
            }

            public ListTag createTag() {
                return this.enderChestInventory.createTag(registryAccess());
            }

            public void startOpen(Player playerx) {
                EnderChestCompartmentEntity.this.startOpen(player);
                super.startOpen(player);
            }

            public void stopOpen(Player playerx) {
                EnderChestCompartmentEntity.this.stopOpen(player);
                super.stopOpen(player);
            }
        }

        return ChestMenu.threeRows(id, playerInventory, new EnderChestContainerWrapper());
    }
}
