package com.yab1oko.yblkships.data.providers.tags;

import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import com.yab1oko.yblkships.util.YblkShipsTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.IntrinsicHolderTagsProvider.IntrinsicTagAppender;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.common.data.BlockTagsProvider;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

public class YblkShipsBlockTagsProvider extends BlockTagsProvider {
    public YblkShipsBlockTagsProvider(PackOutput output, CompletableFuture<Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, "yblk_ships", existingFileHelper);
    }

    protected void addTags(Provider provider) {
        IntrinsicTagAppender<Block> tag = this.tag(YblkShipsTags.Blocks.WOODEN_WATERCRAFT_FRAMES);
        YblkShipsBlocks.WOODEN_BOAT_FRAME_ANGLED.values().stream().map(RegistryObject::get).forEach(tag::add);
        YblkShipsBlocks.WOODEN_BOAT_FRAME_FLAT.values().stream().map(RegistryObject::get).forEach(tag::add);
        this.tag(YblkShipsTags.Blocks.PLANTS_THAT_GET_MOWED).add(Blocks.KELP);
        this.tag(BlockTags.MINEABLE_WITH_AXE).addTag(YblkShipsTags.Blocks.WOODEN_WATERCRAFT_FRAMES);
        this.tag(BlockTags.MINEABLE_WITH_PICKAXE).add(new Block[]{(Block)YblkShipsBlocks.OARLOCK.get(), (Block)YblkShipsBlocks.CLEAT.get()});
    }
}
