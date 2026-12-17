package com.yab1oko.yblkships.common.block;

import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.util.CommonHelper;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.EnumMap;
import java.util.function.Supplier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;


public final class YblkShipsBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, "yblk_ships");
    static final SoundType BOAT_FRAME_SOUND = new SoundType(
        SoundType.SCAFFOLDING.volume,
        SoundType.SCAFFOLDING.pitch,
        SoundType.SCAFFOLDING.getBreakSound(),
        SoundType.SCAFFOLDING.getStepSound(),
        SoundType.WOOD.getPlaceSound(),
        SoundType.SCAFFOLDING.getHitSound(),
        SoundType.SCAFFOLDING.getFallSound()
    );
    public static final java.util.function.Supplier<AngledBoatFrameBlock> BOAT_FRAME_ANGLED = registerBlockWithItem(
        "watercraft_frame_angled",
        () -> new AngledBoatFrameBlock(Properties.ofFullCopy(Blocks.STRIPPED_OAK_WOOD).instabreak().noOcclusion().sound(SoundType.SCAFFOLDING))
    );
    public static final EnumMap<VanillaWood, java.util.function.Supplier<AngledWoodenBoatFrameBlock>> WOODEN_BOAT_FRAME_ANGLED = CommonHelper.mapOfKeys(
        VanillaWood.class,
        vanillaWood -> registerBlock(
            "wood/watercraft_frame/angled/" + vanillaWood.getSerializedName(),
            () -> new AngledWoodenBoatFrameBlock(vanillaWood, Properties.ofFullCopy((BlockBehaviour)BOAT_FRAME_ANGLED.get()).sound(BOAT_FRAME_SOUND))
        )
    );
    public static final java.util.function.Supplier<Block> BOAT_FRAME_FULL = registerBlockWithItem(
        "watercraft_frame_full", () -> new com.yab1oko.yblkships.common.block.FrameTimber(Properties.ofFullCopy(Blocks.STRIPPED_OAK_WOOD).noOcclusion())
    );
    public static final java.util.function.Supplier<FlatBoatFrameBlock> BOAT_FRAME_FLAT = registerBlockWithItem(
        "watercraft_frame_flat", () -> new FlatBoatFrameBlock(Properties.ofFullCopy((BlockBehaviour)BOAT_FRAME_ANGLED.get()))
    );
    public static final EnumMap<VanillaWood, java.util.function.Supplier<FlatWoodenBoatFrameBlock>> WOODEN_BOAT_FRAME_FLAT = CommonHelper.mapOfKeys(
        VanillaWood.class,
        vanillaWood -> registerBlock(
            "wood/watercraft_frame/flat/" + vanillaWood.getSerializedName(),
            () -> new FlatWoodenBoatFrameBlock(vanillaWood, Properties.ofFullCopy((BlockBehaviour)BOAT_FRAME_FLAT.get()).sound(BOAT_FRAME_SOUND))
        )
    );
    public static final java.util.function.Supplier<OarlockBlock> OARLOCK = registerBlockWithItem(
        "oarlock", () -> new OarlockBlock(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion())
    );
    public static final java.util.function.Supplier<CleatBlock> CLEAT = registerBlockWithItem(
        "cleat", () -> new CleatBlock(Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion())
    );

    private static <T extends Block> java.util.function.Supplier<T> registerBlock(String name, Supplier<T> block) {
        return BLOCKS.register(name, block);
    }

    private static <T extends Block> java.util.function.Supplier<T> registerBlockWithItem(String name, Supplier<T> block) {
        java.util.function.Supplier<T> blockRegistryObject = BLOCKS.register(name, block);
        registerBlockItem(name, blockRegistryObject);
        return blockRegistryObject;
    }

    private static <T extends Block> void registerBlockItem(String name, java.util.function.Supplier<T> block) {
        YblkShipsItems.ITEMS.register(name, () -> new BlockItem((Block)block.get(), new net.minecraft.world.item.Item.Properties()));
    }
}
