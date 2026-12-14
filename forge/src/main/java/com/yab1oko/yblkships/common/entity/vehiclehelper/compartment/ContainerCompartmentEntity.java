package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.util.CommonHelper;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.monster.piglin.PiglinAi;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEvent.Context;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;

public abstract class ContainerCompartmentEntity extends AbstractCompartmentEntity implements Container, CompartmentCloneable {
    public static final String CUSTOM_NAME_KEY = "CustomName";
    protected final int slotCount;
    protected final NonNullList<ItemStack> itemStacks;
    private LazyOptional<IItemHandler> itemHandler = LazyOptional.of(this::createItemHandler);

    protected ContainerCompartmentEntity(CompartmentType<? extends ContainerCompartmentEntity> compartmentType, Level level, int slotCount) {
        super(compartmentType, level);
        this.slotCount = slotCount;
        this.itemStacks = NonNullList.withSize(slotCount, ItemStack.EMPTY);
    }

    protected ContainerCompartmentEntity(CompartmentType<? extends ContainerCompartmentEntity> compartmentType, Level level, int slotCount, ItemStack itemStack) {
        this(compartmentType, level, slotCount);
        if (itemStack.hasCustomHoverName()) {
            this.setCustomName(itemStack.getHoverName());
        }

        CompoundTag blockEntityTag = BlockItem.getBlockEntityData(itemStack);
        if (blockEntityTag != null) {
            this.loadFromStackNBT(blockEntityTag);
        }
    }

    protected void loadFromStackNBT(CompoundTag compoundTag) {
        this.readContents(compoundTag);
        if (compoundTag.contains("CustomName", 8)) {
            this.setCustomName(Serializer.fromJson(compoundTag.getString("CustomName")));
        }
    }

    @Override
    public CompoundTag saveForItemStack() {
        CompoundTag compoundTag = new CompoundTag();
        this.saveContents(compoundTag);
        if (this.hasCustomName()) {
            compoundTag.putString("CustomName", Serializer.toJson(this.getCustomName()));
        }

        return compoundTag;
    }

    @Override
    protected void destroy(DamageSource damageSource) {
        super.destroy(damageSource);
        if (!this.level().isClientSide) {
            Entity entity = damageSource.getDirectEntity();
            if (entity != null && entity.getType() == EntityType.PLAYER) {
                PiglinAi.angerNearbyPiglins((Player)entity, true);
            }
        }
    }

    @Override
    protected void onBreak() {
        CommonHelper.dropContents(this.level(), this.getX(), CommonHelper.maxHeightOfCollidableEntities(this), this.getZ(), this);
    }

    public boolean stillValid(Player player) {
        return !this.isRemoved() && this.position().closerThan(player.position(), 8.0);
    }

    public void stopOpen(Player player) {
        this.level().gameEvent(GameEvent.CONTAINER_CLOSE, this.position(), Context.of(player));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        this.saveContents(compoundTag);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.readContents(compoundTag);
    }

    protected void saveContents(CompoundTag compoundTag) {
        ContainerHelper.saveAllItems(compoundTag, this.itemStacks, false);
    }

    protected void readContents(CompoundTag compoundTag) {
        ContainerHelper.loadAllItems(compoundTag, this.itemStacks);
    }

    public void setChanged() {
    }

    public void clearContent() {
        this.itemStacks.clear();
    }

    public final int getContainerSize() {
        return this.slotCount;
    }

    public ItemStack removeItem(int slotIndex, int amount) {
        ItemStack itemStack = ContainerHelper.removeItem(this.itemStacks, slotIndex, amount);
        if (!itemStack.isEmpty()) {
            this.setChanged();
        }

        return itemStack;
    }

    public ItemStack removeItemNoUpdate(int slotIndex) {
        return ContainerHelper.takeItem(this.itemStacks, slotIndex);
    }

    public void setItem(int slotIndex, ItemStack itemStack) {
        this.itemStacks.set(slotIndex, itemStack);
        if (!itemStack.isEmpty() && itemStack.getCount() > this.getMaxStackSize()) {
            itemStack.setCount(this.getMaxStackSize());
        }

        this.setChanged();
    }

    public ItemStack getItem(int slotIndex) {
        return (ItemStack)this.itemStacks.get(slotIndex);
    }

    public SlotAccess getSlot(final int slotIndex) {
        return slotIndex >= 0 && slotIndex < this.getContainerSize() ? new SlotAccess() {
            public ItemStack get() {
                return ContainerCompartmentEntity.this.getItem(slotIndex);
            }

            public boolean set(ItemStack itemStack) {
                ContainerCompartmentEntity.this.setItem(slotIndex, itemStack);
                return true;
            }
        } : SlotAccess.NULL;
    }

    public boolean isEmpty() {
        return this.itemStacks.stream().allMatch(ItemStack::isEmpty);
    }

    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction facing) {
        return this.isAlive() && capability == ForgeCapabilities.ITEM_HANDLER ? this.itemHandler.cast() : super.getCapability(capability, facing);
    }

    public void invalidateCaps() {
        super.invalidateCaps();
        this.itemHandler.invalidate();
    }

    public void reviveCaps() {
        super.reviveCaps();
        this.itemHandler = LazyOptional.of(this::createItemHandler);
    }

    protected IItemHandler createItemHandler() {
        return new InvWrapper(this);
    }

    public abstract static class ContainerMenuCompartmentEntity extends ContainerCompartmentEntity implements MenuProvider {
        protected ContainerMenuCompartmentEntity(
            CompartmentType<? extends ContainerCompartmentEntity.ContainerMenuCompartmentEntity> compartmentType, Level level, int slotCount
        ) {
            super(compartmentType, level, slotCount);
        }

        protected ContainerMenuCompartmentEntity(
            CompartmentType<? extends ContainerCompartmentEntity.ContainerMenuCompartmentEntity> compartmentType,
            Level level,
            int slotCount,
            ItemStack itemStack
        ) {
            super(compartmentType, level, slotCount, itemStack);
        }

        public InteractionResult interact(Player player, InteractionHand hand) {
            player.openMenu(this);
            this.gameEvent(GameEvent.CONTAINER_OPEN, player);
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }

        @Nullable
        public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
            return this.createMenu(id, inventory);
        }

        protected abstract AbstractContainerMenu createMenu(int var1, Inventory var2);
    }
}
