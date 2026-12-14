package com.yab1oko.yblkships.data.providers.tags;

import com.yab1oko.yblkships.util.YblkShipsTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.StructureTagsProvider;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

public class YblkShipsStructureTagProvider extends StructureTagsProvider {
    public YblkShipsStructureTagProvider(PackOutput packOutput, CompletableFuture<Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper) {
        super(packOutput, lookupProvider, "yblk_ships", existingFileHelper);
    }

    private static ResourceKey<Structure> createKey(String name) {
        return ResourceKey.create(Registries.STRUCTURE, new ResourceLocation("yblk_ships", name));
    }

    protected void addTags(Provider provider) {
        this.tag(YblkShipsTags.Structures.UNFINISHED_SLOOP)
            .add(
                new ResourceKey[]{
                    createKey("unfinished_sloop_birch"),
                    createKey("unfinished_sloop_cherry"),
                    createKey("unfinished_sloop_dark_oak"),
                    createKey("unfinished_sloop_oak"),
                    createKey("unfinished_sloop_spruce")
                }
            );
        this.tag(YblkShipsTags.Structures.UNFINISHED_ROWBOAT)
            .add(
                new ResourceKey[]{
                    createKey("unfinished_rowboat_birch"),
                    createKey("unfinished_rowboat_cherry"),
                    createKey("unfinished_rowboat_dark_oak"),
                    createKey("unfinished_rowboat_oak"),
                    createKey("unfinished_rowboat_spruce")
                }
            );
    }
}
