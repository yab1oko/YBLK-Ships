package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.google.common.collect.Lists;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartment;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.ContainerCompartmentEntity;
import com.yab1oko.yblkships.util.CommonHelper;
import it.unimi.dsi.fastutil.objects.Object2IntOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import it.unimi.dsi.fastutil.objects.Object2IntMap.Entry;
import java.util.Arrays;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.StackedContents;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.RecipeHolder;
import net.minecraft.world.inventory.StackedContentsCompatible;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.RecipeManager.CachedCheck;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.SidedInvWrapper;

public abstract class AbstractFurnaceCompartmentEntity
    extends ContainerCompartmentEntity.ContainerMenuCompartmentEntity
    implements WorldlyContainer,
    RecipeHolder,
    StackedContentsCompatible,
    BlockCompartment {
    public static final int SLOT_COUNT = 3;
    public static final String BURN_TIME_KEY = "BurnTime";
    public static final String COOK_TIME_KEY = "CookTime";
    public static final String COOK_TIME_TOTAL_KEY = "CookTimeTotal";
    public static final String RECIPES_USED_KEY = "RecipesUsed";
    public static final int SLOT_INPUT = 0;
    public static final int SLOT_FUEL = 1;
    public static final int SLOT_RESULT = 2;
    private static final EntityDataAccessor<BlockState> DATA_ID_DISPLAY_BLOCK = SynchedEntityData.defineId(
        AbstractFurnaceCompartmentEntity.class, EntityDataSerializers.BLOCK_STATE
    );
    private static final int[] SLOTS_FOR_UP = new int[]{0};
    private static final int[] SLOTS_FOR_DOWN = new int[]{2, 1};
    private static final int[] SLOTS_FOR_SIDES = new int[]{1};
    private final RecipeType<? extends AbstractCookingRecipe> recipeType;
    private final CachedCheck<Container, ? extends AbstractCookingRecipe> quickCheck;
    private final Object2IntOpenHashMap<ResourceLocation> recipesUsed = new Object2IntOpenHashMap();
    protected int litTime;
    protected int litDuration;
    protected int cookingProgress;
    protected int cookingTotalTime;
    protected final ContainerData dataAccess = new ContainerData() {
        public int get(int dataType) {
            return switch (dataType) {
                case 0 -> AbstractFurnaceCompartmentEntity.this.litTime;
                case 1 -> AbstractFurnaceCompartmentEntity.this.litDuration;
                case 2 -> AbstractFurnaceCompartmentEntity.this.cookingProgress;
                case 3 -> AbstractFurnaceCompartmentEntity.this.cookingTotalTime;
                default -> 0;
            };
        }

        public void set(int dataType, int dataValue) {
            switch (dataType) {
                case 0:
                    AbstractFurnaceCompartmentEntity.this.litTime = dataValue;
                    break;
                case 1:
                    AbstractFurnaceCompartmentEntity.this.litDuration = dataValue;
                    break;
                case 2:
                    AbstractFurnaceCompartmentEntity.this.cookingProgress = dataValue;
                    break;
                case 3:
                    AbstractFurnaceCompartmentEntity.this.cookingTotalTime = dataValue;
            }
        }

        public int getCount() {
            return 4;
        }
    };
    private LazyOptional<? extends IItemHandler>[] directionalHandlers = SidedInvWrapper.create(
        this, new Direction[]{Direction.UP, Direction.DOWN, Direction.NORTH}
    );

    protected AbstractFurnaceCompartmentEntity(
        CompartmentType<? extends AbstractFurnaceCompartmentEntity> compartmentType, Level level, RecipeType<? extends AbstractCookingRecipe> recipeType
    ) {
        super(compartmentType, level, 3);
        this.quickCheck = RecipeManager.createCheck(recipeType);
        this.recipeType = recipeType;
    }

    protected AbstractFurnaceCompartmentEntity(
        CompartmentType<? extends AbstractFurnaceCompartmentEntity> compartmentType,
        Level level,
        RecipeType<? extends AbstractCookingRecipe> recipeType,
        ItemStack itemStack
    ) {
        super(compartmentType, level, 3, itemStack);
        this.quickCheck = RecipeManager.createCheck(recipeType);
        this.recipeType = recipeType;
        if (itemStack.getItem() instanceof BlockItem blockItem) {
            this.setDisplayBlockState((BlockState)blockItem.getBlock().defaultBlockState().setValue(AbstractFurnaceBlock.LIT, this.isLit()));
        }
    }

    private static void createExperience(ServerLevel level, Vec3 vec3, int recipeIndex, float experience) {
        int i = Mth.floor(recipeIndex * experience);
        float f = Mth.frac(recipeIndex * experience);
        if (f != 0.0F && Math.random() < f) {
            i++;
        }

        ExperienceOrb.award(level, vec3, i);
    }

    private static int getTotalCookTime(Level pLevel, AbstractFurnaceCompartmentEntity furnaceCompartment) {
        return furnaceCompartment.quickCheck.getRecipeFor(furnaceCompartment, pLevel).<Integer>map(AbstractCookingRecipe::getCookingTime).orElse(200);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ID_DISPLAY_BLOCK, Blocks.AIR.defaultBlockState());
    }

    @Override
    public void tick() {
        super.tick();
        boolean isLitStart = this.isLit();
        if (this.isLit()) {
            this.litTime--;
        }

        if (this.level().isClientSide()) {
            if (!this.isRemoved() && CommonHelper.everyNthTickUnique(this.getId(), this.tickCount, 10)) {
                this.animateTick();
            }
        } else {
            ItemStack fuelStack = this.getItem(1);
            boolean inputSlotEmpty = !this.getItem(0).isEmpty();
            boolean fuelSlotEmpty = !fuelStack.isEmpty();
            if (this.isLit() || fuelSlotEmpty && inputSlotEmpty) {
                AbstractCookingRecipe recipe;
                if (inputSlotEmpty) {
                    recipe = (AbstractCookingRecipe)this.quickCheck.getRecipeFor(this, this.level()).orElse(null);
                } else {
                    recipe = null;
                }

                int maxStackSize = this.getMaxStackSize();
                if (!this.isLit() && this.canBurn(this.level().registryAccess(), recipe, this.itemStacks, maxStackSize)) {
                    this.litTime = this.getBurnDuration(fuelStack);
                    this.litDuration = this.litTime;
                    if (this.isLit()) {
                        if (fuelStack.hasCraftingRemainingItem()) {
                            this.setItem(1, fuelStack.getCraftingRemainingItem());
                        } else if (fuelSlotEmpty) {
                            fuelStack.shrink(1);
                            if (fuelStack.isEmpty()) {
                                this.setItem(1, fuelStack.getCraftingRemainingItem());
                            }
                        }
                    }
                }

                if (this.isLit() && this.canBurn(this.level().registryAccess(), recipe, this.itemStacks, maxStackSize)) {
                    this.cookingProgress++;
                    if (this.cookingProgress == this.cookingTotalTime) {
                        this.cookingProgress = 0;
                        this.cookingTotalTime = getTotalCookTime(this.level(), this);
                        if (this.burn(this.level().registryAccess(), recipe, this.itemStacks, maxStackSize)) {
                            this.setRecipeUsed(recipe);
                        }
                    }
                } else {
                    this.cookingProgress = 0;
                }
            } else if (!this.isLit() && this.cookingProgress > 0) {
                this.cookingProgress = Mth.clamp(this.cookingProgress - 2, 0, this.cookingTotalTime);
            }

            if (isLitStart != this.isLit()) {
                this.setDisplayBlockState((BlockState)this.getDisplayBlockState().setValue(AbstractFurnaceBlock.LIT, this.isLit()));
            }
        }
    }

    public void fillStackedContents(StackedContents stackedContents) {
        for (ItemStack itemstack : this.itemStacks) {
            stackedContents.accountStack(itemstack);
        }
    }

    @Nullable
    public Recipe<?> getRecipeUsed() {
        return null;
    }

    public void setRecipeUsed(@Nullable Recipe<?> recipe) {
        if (recipe != null) {
            ResourceLocation resourceLocation = recipe.getId();
            this.recipesUsed.addTo(resourceLocation, 1);
        }
    }

    private boolean burn(RegistryAccess registryAccess, @Nullable AbstractCookingRecipe cookingRecipe, NonNullList<ItemStack> itemStacks, int maxStackSize) {
        if (cookingRecipe != null && this.canBurn(registryAccess, cookingRecipe, itemStacks, maxStackSize)) {
            ItemStack inputStack = (ItemStack)itemStacks.get(0);
            ItemStack recipeOutput = cookingRecipe.assemble(this, registryAccess);
            ItemStack outputSlot = (ItemStack)itemStacks.get(2);
            if (outputSlot.isEmpty()) {
                itemStacks.set(2, recipeOutput.copy());
            } else if (outputSlot.is(recipeOutput.getItem())) {
                outputSlot.grow(recipeOutput.getCount());
            }

            if (inputStack.is(Blocks.WET_SPONGE.asItem()) && !((ItemStack)itemStacks.get(1)).isEmpty() && ((ItemStack)itemStacks.get(1)).is(Items.BUCKET)) {
                itemStacks.set(1, Items.WATER_BUCKET.getDefaultInstance());
            }

            inputStack.shrink(1);
            return true;
        } else {
            return false;
        }
    }

    protected int getBurnDuration(ItemStack itemStack) {
        return ForgeHooks.getBurnTime(itemStack, this.recipeType);
    }

    private boolean canBurn(RegistryAccess registryAccess, @Nullable AbstractCookingRecipe cookingRecipe, NonNullList<ItemStack> itemStacks, int maxStackSize) {
        if (!((ItemStack)itemStacks.get(0)).isEmpty() && cookingRecipe != null) {
            ItemStack itemstack = cookingRecipe.assemble(this, registryAccess);
            if (itemstack.isEmpty()) {
                return false;
            } else {
                ItemStack outputStack = (ItemStack)itemStacks.get(2);
                if (outputStack.isEmpty()) {
                    return true;
                } else if (!ItemStack.isSameItem(outputStack, itemstack)) {
                    return false;
                } else {
                    return outputStack.getCount() + itemstack.getCount() <= maxStackSize
                            && outputStack.getCount() + itemstack.getCount() <= outputStack.getMaxStackSize()
                        ? true
                        : outputStack.getCount() + itemstack.getCount() <= itemstack.getMaxStackSize();
                }
            }
        } else {
            return false;
        }
    }

    public void awardUsedRecipesAndPopExperience(ServerPlayer player) {
        List<Recipe<?>> list = this.getRecipesToAwardAndPopExperience(player.serverLevel(), player.position());
        player.awardRecipes(list);

        for (Recipe<?> recipe : list) {
            if (recipe != null) {
                player.triggerRecipeCrafted(recipe, this.itemStacks);
            }
        }

        this.recipesUsed.clear();
    }

    public List<Recipe<?>> getRecipesToAwardAndPopExperience(ServerLevel level, Vec3 vec3) {
        List<Recipe<?>> list = Lists.newArrayList();
        ObjectIterator var4 = this.recipesUsed.object2IntEntrySet().iterator();

        while (var4.hasNext()) {
            Entry<ResourceLocation> entry = (Entry<ResourceLocation>)var4.next();
            level.getRecipeManager().byKey((ResourceLocation)entry.getKey()).ifPresent(recipe -> {
                list.add((Recipe<?>)recipe);
                createExperience(level, vec3, entry.getIntValue(), ((AbstractCookingRecipe)recipe).getExperience());
            });
        }

        return list;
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

    public int[] getSlotsForFace(Direction direction) {
        if (direction == Direction.DOWN) {
            return SLOTS_FOR_DOWN;
        } else {
            return direction == Direction.UP ? SLOTS_FOR_UP : SLOTS_FOR_SIDES;
        }
    }

    public boolean canPlaceItemThroughFace(int slotIndex, ItemStack itemStack, @Nullable Direction direction) {
        return this.canPlaceItem(slotIndex, itemStack);
    }

    public boolean canTakeItemThroughFace(int slotIndex, ItemStack itemStack, Direction direction) {
        return direction == Direction.DOWN && slotIndex == 1 ? itemStack.is(Items.WATER_BUCKET) || itemStack.is(Items.BUCKET) : true;
    }

    public boolean canPlaceItem(int slotIndex, ItemStack itemStack) {
        if (slotIndex == 2) {
            return false;
        } else if (slotIndex == 1) {
            ItemStack itemstack = this.getItem(1);
            return 0 < ForgeHooks.getBurnTime(itemStack, this.recipeType) ? true : itemStack.is(Items.BUCKET) && !itemstack.is(Items.BUCKET);
        } else {
            return true;
        }
    }

    @Override
    public void setItem(int slotIndex, ItemStack itemStack) {
        ItemStack currentStack = this.getItem(slotIndex);
        boolean flag = !itemStack.isEmpty() && ItemStack.isSameItemSameTags(currentStack, itemStack);
        super.setItem(slotIndex, itemStack);
        if (itemStack.getCount() > this.getMaxStackSize()) {
            itemStack.setCount(this.getMaxStackSize());
        }

        if (slotIndex == 0 && !flag) {
            this.cookingTotalTime = getTotalCookTime(this.level(), this);
            this.cookingProgress = 0;
            this.setChanged();
        }
    }

    public int getCookTime() {
        return this.cookingProgress;
    }

    public int getTotalCookTime() {
        return this.cookingTotalTime;
    }

    public boolean isLit() {
        return this.litTime > 0;
    }

    @Override
    public double getBuoyancy() {
        return -0.03;
    }

    @Override
    public int getCompartmentBlockLight() {
        return this.getDisplayBlockState().getValue(BlockStateProperties.LIT) ? 13 : 0;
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
        if (compoundTag.contains("BurnTime", 3)) {
            this.litTime = compoundTag.getInt("BurnTime");
        }

        if (compoundTag.contains("CookTime", 3)) {
            this.cookingProgress = compoundTag.getInt("CookTime");
        }

        if (compoundTag.contains("CookTimeTotal", 3)) {
            this.cookingTotalTime = compoundTag.getInt("CookTimeTotal");
        }

        this.litDuration = this.getBurnDuration(this.getItem(1));
        if (compoundTag.contains("RecipesUsed", 10)) {
            CompoundTag compoundtag = compoundTag.getCompound("RecipesUsed");

            for (String recipeKey : compoundtag.getAllKeys()) {
                this.recipesUsed.put(new ResourceLocation(recipeKey), compoundtag.getInt(recipeKey));
            }
        }
    }

    private void saveCommonNBTData(CompoundTag compoundTag) {
        compoundTag.putInt("BurnTime", this.litTime);
        compoundTag.putInt("CookTime", this.cookingProgress);
        compoundTag.putInt("CookTimeTotal", this.cookingTotalTime);
        CompoundTag compoundtag = new CompoundTag();
        this.recipesUsed.forEach((recipeKey, integer) -> compoundtag.putInt(recipeKey.toString(), integer));
        compoundTag.put("RecipesUsed", compoundtag);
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

    protected abstract void animateTick();

    protected abstract AbstractFurnaceMenu createMenu(int var1, Inventory var2);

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
