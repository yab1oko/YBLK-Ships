package com.yab1oko.yblkships.util;

import com.yab1oko.yblkships.common.block.AngledBoatFrameBlock;
import com.yab1oko.yblkships.common.block.BoatFrame;
import com.yab1oko.yblkships.common.block.FlatBoatFrameBlock;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public enum VanillaWood implements BoatMaterial {
    OAK(Blocks.OAK_PLANKS, Items.OAK_FENCE, Items.STRIPPED_OAK_LOG),
    SPRUCE(Blocks.SPRUCE_PLANKS, Items.SPRUCE_FENCE, Items.STRIPPED_SPRUCE_LOG),
    BIRCH(Blocks.BIRCH_PLANKS, Items.BIRCH_FENCE, Items.STRIPPED_BIRCH_LOG),
    ACACIA(Blocks.ACACIA_PLANKS, Items.ACACIA_FENCE, Items.STRIPPED_ACACIA_LOG),
    CHERRY(Blocks.CHERRY_PLANKS, Items.CHERRY_FENCE, Items.STRIPPED_CHERRY_LOG),
    JUNGLE(Blocks.JUNGLE_PLANKS, Items.JUNGLE_FENCE, Items.STRIPPED_JUNGLE_LOG),
    DARK_OAK(Blocks.DARK_OAK_PLANKS, Items.DARK_OAK_FENCE, Items.STRIPPED_DARK_OAK_LOG),
    CRIMSON(Blocks.CRIMSON_PLANKS, Items.CRIMSON_FENCE, Items.STRIPPED_CRIMSON_STEM),
    WARPED(Blocks.WARPED_PLANKS, Items.WARPED_FENCE, Items.STRIPPED_WARPED_STEM),
    MANGROVE(Blocks.MANGROVE_PLANKS, Items.MANGROVE_FENCE, Items.STRIPPED_MANGROVE_LOG),
    BAMBOO(Blocks.BAMBOO_PLANKS, Items.BAMBOO_FENCE, Items.STRIPPED_BAMBOO_BLOCK);

    private static final VanillaWood[] SPECIES = values();
    private final String serializedName = name().toLowerCase(Locale.ROOT);

    public static VanillaWood byIndex(int id) {
        return id >= 0 && id < SPECIES.length ? SPECIES[id] : OAK;
    }

    public static VanillaWood byName(String name) {
        for (VanillaWood species : SPECIES) if (species.serializedName.equals(name)) return species;
        return OAK;
    }

    private final Block plankBlock;
    private final Item railingItem;
    private final Item strippedLogItem;

    private VanillaWood(Block plankBlock, Item railingItem, Item strippedLogItem) {
        this.plankBlock = plankBlock;
        this.railingItem = railingItem;
        this.strippedLogItem = strippedLogItem;
    }

    public static void registerFrames() {
        for (VanillaWood wood : values()) {
            String name = wood.getSerializedName();
            ((FlatBoatFrameBlock)FrameBlocks.get("watercraft_frame_flat"))
                .registerFrame(wood.getDeckItem(), (BoatFrame)FrameBlocks.get("wood/watercraft_frame/flat/" + name));
            ((AngledBoatFrameBlock)FrameBlocks.get("watercraft_frame_angled"))
                .registerFrame(wood.getDeckItem(), (BoatFrame)FrameBlocks.get("wood/watercraft_frame/angled/" + name));
        }
    }

    public String getSerializedName() {
        return serializedName;
    }

    @Override
    public Item getDeckItem() {
        return this.plankBlock.asItem();
    }

    @Override
    public Item getRailing() {
        return this.railingItem;
    }

    @Override
    public Item getStrippedLog() {
        return this.strippedLogItem;
    }

    @Override
    public boolean withstandsLava() {
        return this.equals(WARPED) || this.equals(CRIMSON);
    }

    @Override
    public BlockState getDeckBlock() {
        return this.plankBlock.defaultBlockState();
    }

    @Override
    public Optional<EntityType<?>> getEntityType(BoatMaterial.BoatType boatType) {
        String hull = switch (boatType) {
            case ROWBOAT -> "rowboat";
            case SLOOP -> "sloop";
            case CONSTRUCTION_SLOOP -> "sloop_construction";
        };
        return BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath("yblk_ships", hull + "/" + this.getSerializedName()));
    }
}
