package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartment;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.ContainerCompartmentEntity;
import java.util.Arrays;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.Containers;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BrewingStandBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.brewing.BrewingRecipeRegistry;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.SidedInvWrapper;

public class BrewingStandCompartmentEntity extends ContainerCompartmentEntity.ContainerMenuCompartmentEntity implements WorldlyContainer, BlockCompartment {
    public static final int SLOT_COUNT = 5;
    public static final String FUEL_KEY = "Fuel";
    public static final String BREW_TIME_KEY = "BrewTime";
    public static final int INGREDIENT_SLOT = 3;
    public static final int FUEL_SLOT = 4;
    private static final int[] SLOTS_FOR_UP = new int[]{3};
    private static final int[] SLOTS_FOR_DOWN = new int[]{0, 1, 2, 3};
    private static final int[] SLOTS_FOR_SIDES = new int[]{0, 1, 2, 4};
    private static final EntityDataAccessor<BlockState> DATA_ID_DISPLAY_BLOCK = SynchedEntityData.defineId(
        BrewingStandCompartmentEntity.class, EntityDataSerializers.BLOCK_STATE
    );
    protected int brewTime;
    protected int fuel;
    protected final ContainerData dataAccess = new ContainerData() {
        public int get(int dataType) {
            return switch (dataType) {
                case 0 -> BrewingStandCompartmentEntity.this.brewTime;
                case 1 -> BrewingStandCompartmentEntity.this.fuel;
                default -> 0;
            };
        }

        public void set(int dataType, int dataValue) {
            switch (dataType) {
                case 0:
                    BrewingStandCompartmentEntity.this.brewTime = dataValue;
                    break;
                case 1:
                    BrewingStandCompartmentEntity.this.fuel = dataValue;
            }
        }

        public int getCount() {
            return 2;
        }
    };
    private LazyOptional<? extends IItemHandler>[] directionalHandlers = SidedInvWrapper.create(
        this, new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH}
    );
    @Nullable
    private boolean[] lastPotionCount;
    @Nullable
    private Item ingredient;

    public BrewingStandCompartmentEntity(CompartmentType<? extends BrewingStandCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level, 5);
    }

    public BrewingStandCompartmentEntity(CompartmentType<? extends BrewingStandCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, 5, itemStack);
        this.setDisplayBlockState(Blocks.BREWING_STAND.defaultBlockState());
    }

    private static void doBrew(Level level, BlockPos blockPos, NonNullList<ItemStack> itemStacks) {
        if (!ForgeEventFactory.onPotionAttemptBrew(itemStacks)) {
            ItemStack itemstack = (ItemStack)itemStacks.get(3);
            BrewingRecipeRegistry.brewPotions(itemStacks, itemstack, SLOTS_FOR_SIDES);
            ForgeEventFactory.onPotionBrewed(itemStacks);
            if (itemstack.hasCraftingRemainingItem()) {
                ItemStack craftingRemainder = itemstack.getCraftingRemainingItem();
                itemstack.shrink(1);
                if (itemstack.isEmpty()) {
                    itemStacks.set(3, craftingRemainder);
                    level.levelEvent(1035, blockPos, 0);
                } else {
                    Containers.dropItemStack(level, blockPos.getX(), blockPos.getY(), blockPos.getZ(), craftingRemainder);
                    itemStacks.set(3, itemstack);
                    level.levelEvent(1035, blockPos, 0);
                }
            } else {
                itemstack.shrink(1);
                itemStacks.set(3, itemstack);
                level.levelEvent(1035, blockPos, 0);
            }
        }
    }

    private static boolean isBrewable(NonNullList<ItemStack> itemStacks) {
        ItemStack itemstack = (ItemStack)itemStacks.get(3);
        if (!itemstack.isEmpty()) {
            return BrewingRecipeRegistry.canBrew(itemStacks, itemstack, SLOTS_FOR_SIDES);
        } else if (itemstack.isEmpty()) {
            return false;
        } else if (!PotionBrewing.isIngredient(itemstack)) {
            return false;
        } else {
            for (int i = 0; i < 3; i++) {
                ItemStack itemStack = (ItemStack)itemStacks.get(i);
                if (!itemStack.isEmpty() && PotionBrewing.hasMix(itemStack, itemstack)) {
                    return true;
                }
            }

            return false;
        }
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            if (this.isAlive() && this.tickCount % 5 == 0) {
                double x = this.getX() - 0.1 + this.random.nextDouble() * 0.2;
                double y = this.getY() + 0.5 + this.random.nextDouble() * 0.3;
                double z = this.getZ() - 0.1 + this.random.nextDouble() * 0.2;
                this.level().addParticle(ParticleTypes.SMOKE, x, y, z, 0.0, 0.0, 0.0);
            }
        } else {
            ItemStack fuelStack = this.getItem(4);
            if (this.fuel <= 0 && fuelStack.is(Items.BLAZE_POWDER)) {
                this.fuel = 20;
                fuelStack.shrink(1);
            }

            boolean canBrew = isBrewable(this.itemStacks);
            ItemStack ingredientStack = this.getItem(3);
            if (this.brewTime > 0) {
                this.brewTime--;
                if (this.brewTime == 0 && canBrew) {
                    doBrew(this.level(), this.blockPosition(), this.itemStacks);
                } else if (!canBrew || !ingredientStack.is(this.ingredient)) {
                    this.brewTime = 0;
                }
            } else if (canBrew && this.fuel > 0) {
                this.fuel--;
                this.brewTime = 400;
                this.ingredient = ingredientStack.getItem();
            }

            boolean[] potionBits = this.getPotionBits();
            if (!Arrays.equals(potionBits, this.lastPotionCount)) {
                this.lastPotionCount = potionBits;
                BlockState blockstate = this.getDisplayBlockState();
                if (!(blockstate.getBlock() instanceof BrewingStandBlock)) {
                    return;
                }

                for (int i = 0; i < BrewingStandBlock.HAS_BOTTLE.length; i++) {
                    blockstate = (BlockState)blockstate.setValue(BrewingStandBlock.HAS_BOTTLE[i], potionBits[i]);
                }

                this.setDisplayBlockState(blockstate);
            }
        }
    }

    private boolean[] getPotionBits() {
        boolean[] potionBits = new boolean[3];

        for (int i = 0; i < 3; i++) {
            if (!this.getItem(i).isEmpty()) {
                potionBits[i] = true;
            }
        }

        return potionBits;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ID_DISPLAY_BLOCK, Blocks.AIR.defaultBlockState());
    }

    @Override
    protected void onHurt(DamageSource damageSource) {
        BlockCompartment.playHitSound(this);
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

    public boolean canPlaceItem(int slotIndex, ItemStack itemStack) {
        if (slotIndex == 3) {
            return BrewingRecipeRegistry.isValidIngredient(itemStack);
        } else {
            return slotIndex == 4 ? itemStack.is(Items.BLAZE_POWDER) : BrewingRecipeRegistry.isValidInput(itemStack) && this.getItem(slotIndex).isEmpty();
        }
    }

    public int[] getSlotsForFace(Direction direction) {
        if (direction == Direction.UP) {
            return SLOTS_FOR_UP;
        } else {
            return direction == Direction.DOWN ? SLOTS_FOR_DOWN : SLOTS_FOR_SIDES;
        }
    }

    public boolean canPlaceItemThroughFace(int slotIndex, ItemStack itemStack, @Nullable Direction direction) {
        return this.canPlaceItem(slotIndex, itemStack);
    }

    public boolean canTakeItemThroughFace(int slotIndex, ItemStack itemStack, Direction direction) {
        return slotIndex != 3 || itemStack.is(Items.GLASS_BOTTLE);
    }

    @Override
    public BlockState getDisplayBlockState() {
        return (BlockState)this.entityData.get(DATA_ID_DISPLAY_BLOCK);
    }

    @Override
    public void setDisplayBlockState(BlockState blockState) {
        this.entityData.set(DATA_ID_DISPLAY_BLOCK, blockState);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.loadCommonNBTData(compoundTag);
        BlockCompartment.readBlockstate(this, compoundTag);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        this.saveCommonNBTData(compoundTag);
        BlockCompartment.saveBlockstate(this, compoundTag);
    }

    @Override
    public void loadFromStackNBT(CompoundTag compoundTag) {
        super.loadFromStackNBT(compoundTag);
        this.loadCommonNBTData(compoundTag);
    }

    @Override
    public CompoundTag saveForItemStack() {
        CompoundTag compoundTag = super.saveForItemStack();
        this.saveCommonNBTData(compoundTag);
        return compoundTag;
    }

    private void loadCommonNBTData(CompoundTag compoundTag) {
        if (compoundTag.contains("BrewTime", 2)) {
            this.brewTime = compoundTag.getShort("BrewTime");
        }

        if (compoundTag.contains("Fuel", 1)) {
            this.fuel = compoundTag.getByte("Fuel");
        }
    }

    private void saveCommonNBTData(CompoundTag compoundTag) {
        compoundTag.putShort("BrewTime", (short)this.brewTime);
        compoundTag.putByte("Fuel", (byte)this.fuel);
    }

    public int getFuel() {
        return this.fuel;
    }

    public int getBrewTime() {
        return this.brewTime;
    }

    @Override
    protected ItemStack getDropStack() {
        return new ItemStack(Items.BREWING_STAND);
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return new ItemStack(Items.BREWING_STAND);
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory playerInventory) {
        return new BrewingStandMenu(id, playerInventory, this, this.dataAccess);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction facing) {
        if (!this.isAlive() || facing == null || capability != ForgeCapabilities.ITEM_HANDLER) {
            return super.getCapability(capability, facing);
        } else if (facing == Direction.UP) {
            return this.directionalHandlers[0].cast();
        } else {
            return facing == Direction.DOWN ? this.directionalHandlers[1].cast() : this.directionalHandlers[2].cast();
        }
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        Arrays.stream(this.directionalHandlers).forEach(LazyOptional::invalidate);
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        this.directionalHandlers = SidedInvWrapper.create(this, new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH});
    }
}
