package com.yab1oko.yblkships.data.loot;

import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import com.yab1oko.yblkships.common.block.AngledWoodenBoatFrameBlock;
import com.yab1oko.yblkships.common.block.FlatWoodenBoatFrameBlock;
import com.yab1oko.yblkships.common.block.ProcessedBoatFrame;
import com.yab1oko.yblkships.data.DataGenHelper;
import com.yab1oko.yblkships.util.BoatMaterial;
import java.util.Set;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer.Builder;
import net.minecraftforge.registries.RegistryObject;

public class YblkShipsBlockLootTables extends BlockLootSubProvider {
    protected YblkShipsBlockLootTables(Set<Item> explosionResistant) {
        super(explosionResistant, FeatureFlags.REGISTRY.allFlags());
    }

    public YblkShipsBlockLootTables() {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags());
    }

    public static <B extends Block & ProcessedBoatFrame> net.minecraft.world.level.storage.loot.LootPool.Builder createProcessedFrameTable(
        B block, Item plankItem, int plankStates
    ) {
        net.minecraft.world.level.storage.loot.LootPool.Builder contentsPool = LootPool.lootPool();

        for (int propertyValue = 0; propertyValue < plankStates; propertyValue++) {
            Builder<? extends Builder<?>> lootItem = DataGenHelper.setCount(LootItem.lootTableItem(plankItem), propertyValue, true);
            contentsPool.add(DataGenHelper.matchProperty(lootItem, block, block.getProcessingProperty(), propertyValue));
        }

        return contentsPool;
    }

    protected void generate() {
        this.dropSelf((Block)YblkShipsBlocks.BOAT_FRAME_ANGLED.get());
        YblkShipsBlocks.WOODEN_BOAT_FRAME_ANGLED.forEach(this::dropAngledWoodenFrame);
        YblkShipsBlocks.WOODEN_BOAT_FRAME_FLAT.forEach(this::dropFlatWoodenFrame);
        this.dropSelf((Block)YblkShipsBlocks.BOAT_FRAME_FLAT.get());
        this.dropSelf((Block)YblkShipsBlocks.OARLOCK.get());
        this.dropSelf((Block)YblkShipsBlocks.CLEAT.get());
    }

    private void dropAngledWoodenFrame(BoatMaterial material, RegistryObject<AngledWoodenBoatFrameBlock> registryObject) {
        this.add(
            (Block)registryObject.get(),
            this.createSingleItemTable((ItemLike)YblkShipsBlocks.BOAT_FRAME_ANGLED.get())
                .withPool(
                    (net.minecraft.world.level.storage.loot.LootPool.Builder)this.applyExplosionCondition(
                        material.getDeckItem(), createProcessedFrameTable((AngledWoodenBoatFrameBlock)registryObject.get(), material.getDeckItem(), 4)
                    )
                )
        );
    }

    private void dropFlatWoodenFrame(BoatMaterial material, RegistryObject<FlatWoodenBoatFrameBlock> registryObject) {
        this.add(
            (Block)registryObject.get(),
            this.createSingleItemTable((ItemLike)YblkShipsBlocks.BOAT_FRAME_FLAT.get())
                .withPool(
                    (net.minecraft.world.level.storage.loot.LootPool.Builder)this.applyExplosionCondition(
                        material.getDeckItem(), createProcessedFrameTable((FlatWoodenBoatFrameBlock)registryObject.get(), material.getDeckItem(), 4)
                    )
                )
        );
    }

    protected Iterable<Block> getKnownBlocks() {
        return YblkShipsBlocks.BLOCKS.getEntries().stream().map(RegistryObject::get)::iterator;
    }
}
