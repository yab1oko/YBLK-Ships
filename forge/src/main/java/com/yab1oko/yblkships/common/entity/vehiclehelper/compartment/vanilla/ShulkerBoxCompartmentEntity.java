package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.RandomizableContainerCompartmentEntity;
import com.yab1oko.yblkships.mixins.accessors.ShulkerBoxMenuAccessor;
import com.yab1oko.yblkships.util.CommonHelper;
import java.util.stream.IntStream;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.entity.IEntityAdditionalSpawnData;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.SidedInvWrapper;
import net.minecraftforge.network.NetworkHooks;

public class ShulkerBoxCompartmentEntity
    extends RandomizableContainerCompartmentEntity.RandomizableContainerMenuCompartmentEntity
    implements WorldlyContainer,
    IEntityAdditionalSpawnData {
    public static final byte CONTAINER_OPEN = 1;
    public static final byte CONTAINER_CLOSE = 2;
    public static final String COLOR_KEY = "Color";
    public static final int SLOT_COUNT = 27;
    private static final int NULL_COLOR = -1;
    private static final int[] SLOTS = IntStream.range(0, 27).toArray();
    private final ChestLidController chestLidController = new ChestLidController();
    private final ContainerOpenersCounter openersCounter = new ContainerOpenersCounter() {
        protected void onOpen(Level level, BlockPos blockPos, BlockState blockState) {
            ShulkerBoxCompartmentEntity.this.playSound(SoundEvents.SHULKER_BOX_OPEN, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        }

        protected void onClose(Level level, BlockPos blockPos, BlockState blockState) {
            ShulkerBoxCompartmentEntity.this.playSound(SoundEvents.SHULKER_BOX_CLOSE, SoundSource.BLOCKS, 0.5F, level.random.nextFloat() * 0.1F + 0.9F);
        }

        protected void openerCountChanged(Level level, BlockPos blockPos, BlockState blockState, int count, int openCount) {
            ShulkerBoxCompartmentEntity.this.signalOpenCount(level, openCount);
        }

        protected boolean isOwnContainer(Player player) {
            if (!(player.containerMenu instanceof ShulkerBoxMenu)) {
                return false;
            } else {
                Container container = ((ShulkerBoxMenuAccessor)player.containerMenu).getContainer();
                return container == ShulkerBoxCompartmentEntity.this;
            }
        }
    };
    @Nullable
    private DyeColor color;

    @Override
    public double getBuoyancy() {
        return this.tickCount % 21 > 10 ? -0.01 : 0.01;
    }

    public ShulkerBoxCompartmentEntity(CompartmentType<? extends ShulkerBoxCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level, 27);
    }

    public ShulkerBoxCompartmentEntity(CompartmentType<? extends ShulkerBoxCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, 27, itemStack);
        if (itemStack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock shulkerBoxBlock) {
            this.color = shulkerBoxBlock.getColor();
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.chestLidController.tickLid();
        if (!this.isRemoved() && this.level().isClientSide()) {
            this.openersCounter.recheckOpeners(this.level(), this.blockPosition(), Blocks.AIR.defaultBlockState());
        }
    }

    public void chestVehicleDestroyed(DamageSource damageSource, Level level, Entity entity) {
        if (level.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS) && !level.isClientSide) {
            Entity directEntity = damageSource.getDirectEntity();
            if (directEntity != null && directEntity.getType() == EntityType.PLAYER) {
                PiglinAi.angerNearbyPiglins((Player)directEntity, true);
            }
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
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        if (this.color == null) {
            compoundTag.putInt("Color", -1);
        } else {
            compoundTag.putInt("Color", this.color.getId());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        int colorID = compoundTag.getInt("Color");
        if (-1 != colorID) {
            this.color = DyeColor.byId(colorID);
        }
    }

    public void writeSpawnData(FriendlyByteBuf buffer) {
        buffer.writeByte(this.color == null ? -1 : this.color.getId());
    }

    public void readSpawnData(FriendlyByteBuf additionalData) {
        byte colorID = additionalData.readByte();
        if (-1 != colorID) {
            this.color = DyeColor.byId(colorID);
        }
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

    public boolean canPlaceItem(int slotIndex, ItemStack itemStack) {
        return !(Block.byItem(itemStack.getItem()) instanceof ShulkerBoxBlock) && itemStack.getItem().canFitInsideContainerItems();
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory playerInventory) {
        return new ShulkerBoxMenu(id, playerInventory, this);
    }

    @Override
    public ItemStack getDropStack() {
        ItemStack dropStack = new ItemStack(ShulkerBoxBlock.getBlockByColor(this.color));
        CompoundTag compoundTag = new CompoundTag();
        ContainerHelper.saveAllItems(compoundTag, this.getItemStacks(), false);
        if (!compoundTag.isEmpty()) {
            dropStack.addTagElement("BlockEntityTag", compoundTag);
        }

        return dropStack;
    }

    @Override
    public ItemStack getPickResult() {
        return new ItemStack(ShulkerBoxBlock.getBlockByColor(this.color));
    }

    public float getOpenNess(float partialTicks) {
        return this.chestLidController.getOpenness(partialTicks);
    }

    private void signalOpenCount(Level level, int openCount) {
        level.broadcastEntityEvent(this, (byte)(openCount > 0 ? 1 : 2));
    }

    @Override
    protected void onHurt(DamageSource damageSource) {
        CommonHelper.playHitSound(this::playSound, SoundType.STONE);
    }

    @Override
    protected void onBreak() {
        CommonHelper.playBreakSound(this::playSound, SoundType.STONE);
    }

    public int[] getSlotsForFace(Direction pSide) {
        return SLOTS;
    }

    public boolean canPlaceItemThroughFace(int slotIndex, ItemStack itemStack, @Nullable Direction direction) {
        return !(Block.byItem(itemStack.getItem()) instanceof ShulkerBoxBlock) && itemStack.getItem().canFitInsideContainerItems();
    }

    public boolean canTakeItemThroughFace(int slotIndex, ItemStack itemStack, Direction direction) {
        return true;
    }

    @Override
    protected void onPlaced() {
        CommonHelper.playPlaceSound(this::playSound, SoundType.STONE);
    }

    public Packet<ClientGamePacketListener> getAddEntityPacket() {
        return NetworkHooks.getEntitySpawningPacket(this);
    }

    @Nullable
    public DyeColor getColor() {
        return this.color;
    }

    @Override
    protected IItemHandler createItemHandler() {
        return new SidedInvWrapper(this, Direction.UP);
    }
}
