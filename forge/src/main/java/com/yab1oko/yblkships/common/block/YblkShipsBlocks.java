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
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class YblkShipsBlocks {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "yblk_ships");
    static final SoundType BOAT_FRAME_SOUND = new SoundType(
        SoundType.SCAFFOLDING.volume,
        SoundType.SCAFFOLDING.pitch,
        SoundType.SCAFFOLDING.getBreakSound(),
        SoundType.SCAFFOLDING.getStepSound(),
        SoundType.WOOD.getPlaceSound(),
        SoundType.SCAFFOLDING.getHitSound(),
        SoundType.SCAFFOLDING.getFallSound()
    );
    public static final RegistryObject<AngledBoatFrameBlock> BOAT_FRAME_ANGLED = registerBlockWithItem(
        "watercraft_frame_angled",
        () -> new AngledBoatFrameBlock(Properties.copy(Blocks.STRIPPED_OAK_WOOD).instabreak().noOcclusion().sound(SoundType.SCAFFOLDING))
    );
    public static final EnumMap<VanillaWood, RegistryObject<AngledWoodenBoatFrameBlock>> WOODEN_BOAT_FRAME_ANGLED = CommonHelper.mapOfKeys(
        VanillaWood.class,
        vanillaWood -> registerBlock(
            "wood/watercraft_frame/angled/" + vanillaWood.getSerializedName(),
            () -> new AngledWoodenBoatFrameBlock(vanillaWood, Properties.copy((BlockBehaviour)BOAT_FRAME_ANGLED.get()).sound(BOAT_FRAME_SOUND))
        )
    );
    public static final RegistryObject<Block> BOAT_FRAME_FULL = registerBlockWithItem(
        "watercraft_frame_full", () -> new com.yab1oko.yblkships.common.block.FrameTimber(Properties.copy(Blocks.STRIPPED_OAK_WOOD).noOcclusion())
    );
    public static final RegistryObject<FlatBoatFrameBlock> BOAT_FRAME_FLAT = registerBlockWithItem(
        "watercraft_frame_flat", () -> new FlatBoatFrameBlock(Properties.copy((BlockBehaviour)BOAT_FRAME_ANGLED.get()))
    );
    public static final EnumMap<VanillaWood, RegistryObject<FlatWoodenBoatFrameBlock>> WOODEN_BOAT_FRAME_FLAT = CommonHelper.mapOfKeys(
        VanillaWood.class,
        vanillaWood -> registerBlock(
            "wood/watercraft_frame/flat/" + vanillaWood.getSerializedName(),
            () -> new FlatWoodenBoatFrameBlock(vanillaWood, Properties.copy((BlockBehaviour)BOAT_FRAME_FLAT.get()).sound(BOAT_FRAME_SOUND))
        )
    );
    public static final RegistryObject<OarlockBlock> OARLOCK = registerBlockWithItem(
        "oarlock", () -> new OarlockBlock(Properties.copy(Blocks.IRON_BLOCK).noOcclusion())
    );
    public static final RegistryObject<CleatBlock> CLEAT = registerBlockWithItem(
        "cleat", () -> new CleatBlock(Properties.copy(Blocks.IRON_BLOCK).noOcclusion())
    );

    private static <T extends Block> RegistryObject<T> registerBlock(String name, Supplier<T> block) {
        return BLOCKS.register(name, block);
    }

    private static <T extends Block> RegistryObject<T> registerBlockWithItem(String name, Supplier<T> block) {
        RegistryObject<T> blockRegistryObject = BLOCKS.register(name, block);
        registerBlockItem(name, blockRegistryObject);
        return blockRegistryObject;
    }

    private static <T extends Block> void registerBlockItem(String name, RegistryObject<T> block) {
        YblkShipsItems.ITEMS.register(name, () -> new BlockItem((Block)block.get(), new net.minecraft.world.item.Item.Properties()));
    }
}
