package com.yab1oko.yblkships.data.providers;

import com.yab1oko.yblkships.data.loot.YblkShipsBlockLootTables;
import com.yab1oko.yblkships.data.loot.YblkShipsEntityLootTables;
import com.yab1oko.yblkships.data.loot.YblkShipsStructureLoot;
import java.util.List;
import java.util.Set;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.loot.LootTableProvider.SubProviderEntry;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;

public final class YblkShipsLootTableProvider {
    public static LootTableProvider create(PackOutput packOutput) {
        return new LootTableProvider(
            packOutput,
            Set.of(),
            List.of(
                new SubProviderEntry(YblkShipsEntityLootTables::new, LootContextParamSets.ENTITY),
                new SubProviderEntry(YblkShipsBlockLootTables::new, LootContextParamSets.BLOCK),
                new SubProviderEntry(YblkShipsStructureLoot::new, LootContextParamSets.CHEST)
            )
        );
    }
}
