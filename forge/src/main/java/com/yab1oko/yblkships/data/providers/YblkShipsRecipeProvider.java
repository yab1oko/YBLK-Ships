package com.yab1oko.yblkships.data.providers;

import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.data.recipes.ShapedRecipeBuilder;
import com.yab1oko.yblkships.data.recipes.ShapelessRecipeBuilder;
import java.util.function.Consumer;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

public class YblkShipsRecipeProvider extends RecipeProvider {
    public YblkShipsRecipeProvider(PackOutput packOutput) {
        super(packOutput);
    }

    protected void buildRecipes(Consumer<FinishedRecipe> writer) {
        ShapedRecipeBuilder.shaped((ItemLike)YblkShipsBlocks.BOAT_FRAME_ANGLED.get(), 5)
            .pattern("  S", " SS", "SS ")
            .define('S', Items.STRIPPED_OAK_LOG)
            .unlockedBy("has_stripped_oak_log", has(Items.STRIPPED_OAK_LOG))
            .save(writer);
        ShapedRecipeBuilder.shaped((ItemLike)YblkShipsBlocks.BOAT_FRAME_FLAT.get(), 3)
            .pattern("SSS")
            .define('S', Items.STRIPPED_OAK_LOG)
            .unlockedBy("has_stripped_oak_log", has(Items.STRIPPED_OAK_LOG))
            .save(writer);
        ShapedRecipeBuilder.shaped((ItemLike)YblkShipsItems.OAR.get())
            .pattern("  S", " S ", "L  ")
            .define('S', net.minecraftforge.common.Tags.Items.RODS_WOODEN)
            .define('L', ItemTags.WOODEN_SLABS)
            .unlockedBy("has_stick", has(Items.STICK))
            .unlockedBy("has_wooden_slab", has(ItemTags.WOODEN_SLABS))
            .save(writer);
        ShapedRecipeBuilder.shaped((ItemLike)YblkShipsItems.CANNON.get())
            .pattern("BBB", "LL ", "R R")
            .define('B', Items.IRON_BLOCK)
            .define('L', ItemTags.WOODEN_SLABS)
            .define('R', Items.IRON_NUGGET)
            .unlockedBy("has_iron_block", has(Items.IRON_BLOCK))
            .unlockedBy("has_wooden_slab", has(ItemTags.WOODEN_SLABS))
            .unlockedBy("has_iron_nugget", has(Items.IRON_NUGGET))
            .save(writer);
        ShapedRecipeBuilder.shaped((ItemLike)YblkShipsItems.ANCHOR.get())
            .pattern("NIN", " I ", "IBI")
            .define('N', Items.IRON_NUGGET)
            .define('I', Items.IRON_INGOT)
            .define('B', Items.IRON_BLOCK)
            .unlockedBy("has_iron_nugget", has(Items.IRON_NUGGET))
            .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
            .unlockedBy("has_iron_block", has(Items.IRON_BLOCK))
            .save(writer);
        ShapedRecipeBuilder.shaped((ItemLike)YblkShipsBlocks.CLEAT.get())
            .pattern("III", "N N")
            .define('N', Items.IRON_NUGGET)
            .define('I', Items.IRON_INGOT)
            .unlockedBy("has_iron_nugget", has(Items.IRON_NUGGET))
            .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
            .save(writer);
        ShapedRecipeBuilder.shaped((ItemLike)YblkShipsBlocks.OARLOCK.get())
            .pattern(" I ", "III")
            .define('I', Items.IRON_INGOT)
            .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
            .save(writer);
        ShapelessRecipeBuilder.shapeless((ItemLike)YblkShipsItems.CANNONBALL.get())
            .requires(Items.IRON_INGOT)
            .requires(Items.PAPER)
            .requires(Items.GUNPOWDER)
            .unlockedBy("has_iron_ingot", has(Items.IRON_INGOT))
            .unlockedBy("has_paper", has(Items.PAPER))
            .unlockedBy("has_gunpowder", has(Items.GUNPOWDER))
            .save(writer);
    }
}
