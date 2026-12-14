package com.yab1oko.yblkships.data.loot;

import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.vehicle.RowboatEntity;
import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.data.DataGenHelper;
import com.yab1oko.yblkships.util.BoatMaterial;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.data.loot.EntityLootSubProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootTable.Builder;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraftforge.registries.RegistryObject;

public class YblkShipsEntityLootTables extends EntityLootSubProvider {
    public static final int FRAME_CAPACITY = 4;
    public static final int ROWBOAT_FRAMES = 6;
    public static final int SLOOP_FRAMES = 24;
    public static final float DESTRUCTION_MODIFIER = 0.2F;
    private static final Set<EntityType<?>> VEHICLE_LOOT_TABLE_TYPES = Stream.concat(
            YblkShipsEntities.ROWBOATS.values().stream().map(RegistryObject::get), YblkShipsEntities.SLOOPS.values().stream().map(RegistryObject::get)
        )
        .collect(Collectors.toUnmodifiableSet());

    public YblkShipsEntityLootTables() {
        super(FeatureFlags.REGISTRY.allFlags());
    }

    public static Builder createRowboatLootTable(BoatMaterial material) {
        Builder rowboatLootTable = LootTable.lootTable();
        rowboatLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem((ItemLike)YblkShipsBlocks.OARLOCK.get()), 0.0F, 2.0F
                )
            )
        );
        rowboatLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem(material.getDeckItem()), 4.8F, 24.0F
                )
            )
        );
        return rowboatLootTable;
    }

    public static Builder createSloopLootTable(BoatMaterial material) {
        Builder sloopLootTable = LootTable.lootTable();
        sloopLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem((ItemLike)YblkShipsBlocks.CLEAT.get()), 1.0F, 3.0F
                )
            )
        );
        sloopLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem(Items.LEAD), 2.0F, 7.0F
                )
            )
        );
        sloopLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem((ItemLike)YblkShipsItems.ANCHOR.get()), 0.0F, 1.0F
                )
            )
        );
        sloopLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem(material.getStrippedLog()), 0.0F, 20.0F
                )
            )
        );
        sloopLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem(material.getDeckItem()), 0.0F, 15.0F
                )
            )
        );
        sloopLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem(material.getRailing()), 0.0F, 10.0F
                )
            )
        );
        sloopLootTable.withPool(
            DataGenHelper.lootPoolOf(
                (net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder)DataGenHelper.setCountBetween(
                    LootItem.lootTableItem(material.getDeckItem()), 19.2F, 96.0F
                )
            )
        );
        return sloopLootTable;
    }

    public void generate() {
        YblkShipsEntities.ROWBOATS.forEach(this::dropRowboatTable);
        YblkShipsEntities.SLOOPS.forEach(this::dropSloopTable);
    }

    protected final void dropSloopTable(BoatMaterial material, RegistryObject<EntityType<SloopEntity>> registryObject) {
        this.add((EntityType)registryObject.get(), createSloopLootTable(material));
    }

    protected final void dropRowboatTable(BoatMaterial material, RegistryObject<EntityType<RowboatEntity>> registryObject) {
        this.add((EntityType)registryObject.get(), createRowboatLootTable(material));
    }

    protected boolean canHaveLootTable(EntityType<?> entityType) {
        return VEHICLE_LOOT_TABLE_TYPES.contains(entityType) || super.canHaveLootTable(entityType);
    }

    protected Stream<EntityType<?>> getKnownEntityTypes() {
        return YblkShipsEntities.ENTITY_TYPES.getEntries().stream().map(RegistryObject::get);
    }
}
