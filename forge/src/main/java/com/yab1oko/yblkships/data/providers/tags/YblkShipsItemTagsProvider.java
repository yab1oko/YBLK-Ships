package com.yab1oko.yblkships.data.providers.tags;

import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.util.YblkShipsTags;
import java.util.Arrays;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.IntrinsicHolderTagsProvider.IntrinsicTagAppender;
import net.minecraft.data.tags.TagsProvider.TagLookup;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraftforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.Nullable;

public class YblkShipsItemTagsProvider extends ItemTagsProvider {
    public YblkShipsItemTagsProvider(
        PackOutput packOutput,
        CompletableFuture<Provider> lookupProvider,
        CompletableFuture<TagLookup<Block>> blockTags,
        @Nullable ExistingFileHelper existingFileHelper
    ) {
        super(packOutput, lookupProvider, blockTags, "yblk_ships", existingFileHelper);
    }

    protected void addTags(Provider provider) {
        this.tag(YblkShipsTags.Items.CAN_PLACE_IN_COMPARTMENTS)
            .add(
                new Item[]{
                    Items.BARREL,
                    Items.CHEST,
                    Items.ENDER_CHEST,
                    Items.FURNACE,
                    Items.BLAST_FURNACE,
                    Items.SMOKER,
                    Items.STONECUTTER,
                    Items.CARTOGRAPHY_TABLE,
                    Items.SMITHING_TABLE,
                    Items.GRINDSTONE,
                    Items.LOOM,
                    Items.BREWING_STAND,
                    Items.NOTE_BLOCK,
                    Items.JUKEBOX
                }
            )
            .addTag(YblkShipsTags.Items.CRAFTING_TABLES)
            .addTag(YblkShipsTags.Items.SHULKER_BOXES);
        this.tag(YblkShipsTags.Items.CRAFTING_TABLES).add(Items.CRAFTING_TABLE);
        IntrinsicTagAppender<Item> shulkerBoxes = this.tag(YblkShipsTags.Items.SHULKER_BOXES).add(Items.SHULKER_BOX);
        Arrays.stream(DyeColor.values()).map(ShulkerBoxBlock::getBlockByColor).map(ItemLike::asItem).forEach(shulkerBoxes::add);
        this.tag(YblkShipsTags.Items.ICEBREAKER_UPGRADES).add(Items.IRON_BLOCK);
    }
}
