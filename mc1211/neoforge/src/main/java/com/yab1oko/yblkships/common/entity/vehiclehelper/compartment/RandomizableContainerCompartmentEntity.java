package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import org.jetbrains.annotations.Nullable;

public abstract class RandomizableContainerCompartmentEntity extends ContainerCompartmentEntity implements ContainerEntity {
    public static final String LOOT_TABLE_TAG = "LootTable";
    public static final String LOOT_TABLE_SEED_TAG = "LootTableSeed";
    @Nullable
    private net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> lootTable;
    private long lootTableSeed;

    protected RandomizableContainerCompartmentEntity(
        CompartmentType<? extends RandomizableContainerCompartmentEntity> compartmentType, Level level, int slotCount
    ) {
        super(compartmentType, level, slotCount);
    }

    protected RandomizableContainerCompartmentEntity(
        CompartmentType<? extends RandomizableContainerCompartmentEntity> compartmentType, Level level, int slotCount, ItemStack itemStack
    ) {
        super(compartmentType, level, slotCount, itemStack);
    }

    @Override
    public ItemStack removeItem(int slotIndex, int amount) {
        this.unpackChestVehicleLootTable(null);
        return super.removeItem(slotIndex, amount);
    }

    @Override
    public void clearContent() {
        this.unpackChestVehicleLootTable(null);
        super.clearContent();
    }

    @Override
    public ItemStack removeItemNoUpdate(int slotIndex) {
        this.unpackChestVehicleLootTable(null);
        return super.removeItemNoUpdate(slotIndex);
    }

    @Override
    public void setItem(int slotIndex, ItemStack itemStack) {
        this.unpackChestVehicleLootTable(null);
        super.setItem(slotIndex, itemStack);
    }

    @Override
    public ItemStack getItem(int slotIndex) {
        this.unpackChestVehicleLootTable(null);
        return super.getItem(slotIndex);
    }

    @Override
    public SlotAccess getSlot(int slotIndex) {
        this.unpackChestVehicleLootTable(null);
        return super.getSlot(slotIndex);
    }

    @Nullable
    public final net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> getLootTable() {
        return this.lootTable;
    }

    public final void setLootTable(@Nullable net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> lootTable) {
        this.lootTable = lootTable;
    }

    public final long getLootTableSeed() {
        return this.lootTableSeed;
    }

    public final void setLootTableSeed(long lootTableSeed) {
        this.lootTableSeed = lootTableSeed;
    }

    public final NonNullList<ItemStack> getItemStacks() {
        return this.itemStacks;
    }

    public final void clearItemStacks() {
        this.itemStacks.clear();
    }

    @Override
    protected void saveContents(CompoundTag compoundTag) {
        if (this.lootTable == null) {
            super.saveContents(compoundTag);
        } else {
            compoundTag.putString("LootTable", this.lootTable.location().toString());
            if (this.lootTableSeed != 0L) {
                compoundTag.putLong("LootTableSeed", this.lootTableSeed);
            }
        }
    }

    @Override
    protected void readContents(CompoundTag compoundTag) {
        this.itemStacks.clear();
        if (!compoundTag.contains("LootTable", 8)) {
            com.yab1oko.yblkships.ShipStacks.loadCargo(compoundTag, this.itemStacks,registryAccess());
        } else {
            this.setLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,ResourceLocation.parse(compoundTag.getString("LootTable"))));
            this.setLootTableSeed(compoundTag.getLong("LootTableSeed"));
        }
    }

    public abstract static class RandomizableContainerMenuCompartmentEntity extends RandomizableContainerCompartmentEntity implements MenuProvider {
        protected RandomizableContainerMenuCompartmentEntity(
            CompartmentType<? extends RandomizableContainerCompartmentEntity.RandomizableContainerMenuCompartmentEntity> compartmentType,
            Level level,
            int slotCount
        ) {
            super(compartmentType, level, slotCount);
        }

        protected RandomizableContainerMenuCompartmentEntity(
            CompartmentType<? extends RandomizableContainerCompartmentEntity.RandomizableContainerMenuCompartmentEntity> compartmentType,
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
        public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
            if (this.getLootTable() != null && player.isSpectator()) {
                return null;
            } else {
                this.unpackChestVehicleLootTable(playerInventory.player);
                return this.createMenu(id, playerInventory);
            }
        }

        protected abstract AbstractContainerMenu createMenu(int var1, Inventory var2);
    }
}
