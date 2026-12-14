package com.yab1oko.yblkships.data;

import com.yab1oko.yblkships.data.providers.YblkShipsLanguageProvider;
import com.yab1oko.yblkships.data.providers.YblkShipsLootTableProvider;
import com.yab1oko.yblkships.data.providers.YblkShipsRecipeProvider;
import com.yab1oko.yblkships.data.providers.models.YblkShipsBlockStateProvider;
import com.yab1oko.yblkships.data.providers.models.YblkShipsItemModelProvider;
import com.yab1oko.yblkships.data.providers.tags.YblkShipsBlockTagsProvider;
import com.yab1oko.yblkships.data.providers.tags.YblkShipsEntityTypeTagsProvider;
import com.yab1oko.yblkships.data.providers.tags.YblkShipsItemTagsProvider;
import com.yab1oko.yblkships.data.providers.tags.YblkShipsStructureTagProvider;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.data.event.GatherDataEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "yblk_ships",
    bus = Bus.MOD
)
public final class DataGenerators {
    @SubscribeEvent
    public static void gatherData(GatherDataEvent event) {
        DataGenerator generator = event.getGenerator();
        PackOutput packOutput = generator.getPackOutput();
        CompletableFuture<Provider> lookupProvider = event.getLookupProvider();
        ExistingFileHelper existingFileHelper = event.getExistingFileHelper();
        YblkShipsBlockTagsProvider blockTags = new YblkShipsBlockTagsProvider(packOutput, lookupProvider, existingFileHelper);
        generator.addProvider(event.includeServer(), blockTags);
        generator.addProvider(event.includeServer(), new YblkShipsItemTagsProvider(packOutput, lookupProvider, blockTags.contentsGetter(), existingFileHelper));
        generator.addProvider(event.includeServer(), new YblkShipsEntityTypeTagsProvider(packOutput, lookupProvider, existingFileHelper));
        generator.addProvider(event.includeServer(), new YblkShipsStructureTagProvider(packOutput, lookupProvider, existingFileHelper));
        generator.addProvider(event.includeServer(), new YblkShipsRecipeProvider(packOutput));
        generator.addProvider(event.includeServer(), YblkShipsLootTableProvider.create(packOutput));
        generator.addProvider(event.includeClient(), new YblkShipsLanguageProvider(packOutput));
        generator.addProvider(event.includeClient(), new YblkShipsItemModelProvider(packOutput, existingFileHelper));
        generator.addProvider(event.includeClient(), new YblkShipsBlockStateProvider(packOutput, existingFileHelper));
    }
}
