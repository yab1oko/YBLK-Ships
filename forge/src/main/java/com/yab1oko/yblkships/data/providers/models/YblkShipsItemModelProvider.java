package com.yab1oko.yblkships.data.providers.models;

import com.yab1oko.yblkships.common.item.YblkShipsItems;
import java.util.Objects;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraftforge.client.model.generators.ItemModelBuilder;
import net.minecraftforge.client.model.generators.ItemModelProvider;
import net.minecraftforge.client.model.generators.ModelFile.UncheckedModelFile;
import net.minecraftforge.client.model.generators.loaders.SeparateTransformsModelBuilder;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.ForgeRegistries;

public class YblkShipsItemModelProvider extends ItemModelProvider {
    public YblkShipsItemModelProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, "yblk_ships", existingFileHelper);
    }

    protected void registerModels() {
        this.basicItem((Item)YblkShipsItems.CANNONBALL.get());
    }

    public ItemModelBuilder heldItem(Item item) {
        return this.heldItem(Objects.requireNonNull(ForgeRegistries.ITEMS.getKey(item)));
    }

    public ItemModelBuilder itemNoTexture(ResourceLocation item) {
        return (ItemModelBuilder)((ItemModelBuilder)this.getBuilder(item.toString())).parent(new UncheckedModelFile("item/generated"));
    }

    public ItemModelBuilder heldItem(ResourceLocation item) {
        return (ItemModelBuilder)SeparateTransformsModelBuilder.begin(
                this.itemNoTexture(new ResourceLocation(item.getNamespace(), "held/" + item.getPath())), this.existingFileHelper
            )
            .base((ItemModelBuilder)((ItemModelBuilder)this.getBuilder(item.toString())).parent(new UncheckedModelFile("held/")))
            .perspective(ItemDisplayContext.FIXED, this.iconItem(item))
            .perspective(ItemDisplayContext.GROUND, this.iconItem(item))
            .perspective(ItemDisplayContext.GUI, this.iconItem(item))
            .end();
    }

    public ItemModelBuilder iconItem(ResourceLocation item) {
        return (ItemModelBuilder)((ItemModelBuilder)this.getBuilder(item.toString()))
            .parent(this.itemNoTexture(new ResourceLocation(item.getNamespace(), "icon/" + item.getPath())));
    }
}
