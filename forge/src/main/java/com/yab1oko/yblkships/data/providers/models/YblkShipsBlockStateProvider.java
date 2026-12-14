package com.yab1oko.yblkships.data.providers.models;

import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import com.yab1oko.yblkships.common.block.AngledBoatFrameBlock;
import com.yab1oko.yblkships.common.block.AngledWoodenBoatFrameBlock;
import com.yab1oko.yblkships.common.block.CleatBlock;
import com.yab1oko.yblkships.common.block.FlatWoodenBoatFrameBlock;
import com.yab1oko.yblkships.common.block.OarlockBlock;
import com.yab1oko.yblkships.util.BoatMaterial;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import net.minecraft.core.Direction;
import net.minecraft.data.PackOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraftforge.client.model.generators.BlockModelBuilder;
import net.minecraftforge.client.model.generators.BlockStateProvider;
import net.minecraftforge.client.model.generators.ConfiguredModel;
import net.minecraftforge.client.model.generators.ModelFile;
import net.minecraftforge.client.model.generators.MultiPartBlockStateBuilder;
import net.minecraftforge.client.model.generators.ModelFile.ExistingModelFile;
import net.minecraftforge.client.model.generators.MultiPartBlockStateBuilder.PartBuilder;
import net.minecraftforge.common.data.ExistingFileHelper;

public class YblkShipsBlockStateProvider extends BlockStateProvider {
    private static final String[] PROGRESS_STRINGS = new String[]{"first", "second", "third", "fourth"};

    public YblkShipsBlockStateProvider(PackOutput output, ExistingFileHelper existingFileHelper) {
        super(output, "yblk_ships", existingFileHelper);
    }

    public static Function<BlockState, ConfiguredModel[]> angledBoatFrame(ModelFile straight, ModelFile inner, ModelFile outer) {
        return blockState -> {
            StairsShape shape = (StairsShape)blockState.getValue(StairBlock.SHAPE);
            int yRot = angledBoatFrameYRot(shape, (Direction)blockState.getValue(StairBlock.FACING));
            return ConfiguredModel.builder()
                .modelFile(shape == StairsShape.STRAIGHT ? straight : (shape != StairsShape.INNER_LEFT && shape != StairsShape.INNER_RIGHT ? outer : inner))
                .rotationY(yRot)
                .build();
        };
    }

    public static BiConsumer<BoatMaterial, Supplier<? extends Block>> woodenBoatFrameFlat(BlockStateProvider blockStateProvider, ExistingModelFile frameFlat) {
        return (wood, registryObject) -> {
            ResourceLocation plankTexture = blockStateProvider.blockTexture(wood.getDeckBlock().getBlock());
            MultiPartBlockStateBuilder multipartBuilder = ((PartBuilder)blockStateProvider.getMultipartBuilder(registryObject.get())
                    .part()
                    .modelFile(frameFlat)
                    .addModel())
                .end();
            IntStream.range(0, 4)
                .forEach(
                    progress -> {
                        BlockModelBuilder plankModel = (BlockModelBuilder)((BlockModelBuilder)blockStateProvider.models()
                                .withExistingParent(
                                    String.format(Locale.ROOT, "block/wood/watercraft_frame/flat/%s/%s", wood.getSerializedName(), PROGRESS_STRINGS[progress]),
                                    new ResourceLocation(
                                        "yblk_ships", String.format(Locale.ROOT, "block/watercraft_frame/flat/template/%s", PROGRESS_STRINGS[progress])
                                    )
                                ))
                            .texture("plank", plankTexture);
                        ((PartBuilder)multipartBuilder.part().modelFile(plankModel).addModel())
                            .condition(FlatWoodenBoatFrameBlock.FRAME_PROCESSED, IntStream.range(progress, 4).boxed().toArray(Integer[]::new));
                    }
                );
        };
    }

    public static BiConsumer<VanillaWood, Supplier<? extends Block>> woodenBoatFrameAngled(
        BlockStateProvider blockStateProvider, ExistingModelFile straight, ExistingModelFile inner, ExistingModelFile outer
    ) {
        return (wood, registryObject) -> {
            ResourceLocation plankTexture = blockStateProvider.blockTexture(wood.getDeckBlock().getBlock());
            AngledWoodenBoatFrameBlock.FACING
                .getPossibleValues()
                .forEach(
                    facing -> AngledWoodenBoatFrameBlock.SHAPE
                        .getPossibleValues()
                        .forEach(
                            shape -> {
                                MultiPartBlockStateBuilder multipartBuilder = blockStateProvider.getMultipartBuilder((Block)registryObject.get());
                                int yRot = angledBoatFrameYRot(shape, facing);
                                ((PartBuilder)multipartBuilder.part()
                                        .modelFile(
                                            shape == StairsShape.STRAIGHT
                                                ? straight
                                                : (shape != StairsShape.INNER_LEFT && shape != StairsShape.INNER_RIGHT ? outer : inner)
                                        )
                                        .rotationY(yRot)
                                        .addModel())
                                    .condition(AngledWoodenBoatFrameBlock.FACING, new Direction[]{facing})
                                    .condition(AngledWoodenBoatFrameBlock.SHAPE, new StairsShape[]{shape});
                                IntStream.range(0, 4)
                                    .forEach(
                                        progress -> {
                                            String modelShape = shape == StairsShape.STRAIGHT
                                                ? "straight"
                                                : (shape != StairsShape.INNER_LEFT && shape != StairsShape.INNER_RIGHT ? "outer" : "inner");
                                            BlockModelBuilder plankModel = (BlockModelBuilder)((BlockModelBuilder)blockStateProvider.models()
                                                    .withExistingParent(
                                                        String.format(
                                                            Locale.ROOT,
                                                            "block/wood/watercraft_frame/angled/%s/%s/%s",
                                                            wood.getSerializedName(),
                                                            modelShape,
                                                            PROGRESS_STRINGS[progress]
                                                        ),
                                                        new ResourceLocation(
                                                            "yblk_ships",
                                                            String.format(
                                                                Locale.ROOT,
                                                                "block/watercraft_frame/angled/template/%s/%s",
                                                                modelShape,
                                                                PROGRESS_STRINGS[progress]
                                                            )
                                                        )
                                                    ))
                                                .texture("plank", plankTexture);
                                            ((PartBuilder)multipartBuilder.part().modelFile(plankModel).rotationY(yRot).uvLock(yRot != 0).addModel())
                                                .condition(AngledWoodenBoatFrameBlock.FACING, new Direction[]{facing})
                                                .condition(AngledWoodenBoatFrameBlock.SHAPE, new StairsShape[]{shape})
                                                .condition(
                                                    AngledWoodenBoatFrameBlock.FRAME_PROCESSED, IntStream.range(progress, 4).boxed().toArray(Integer[]::new)
                                                );
                                        }
                                    );
                            }
                        )
                );
        };
    }

    public static int angledBoatFrameYRot(StairsShape shape, Direction facing) {
        return switch (shape) {
            case INNER_RIGHT, STRAIGHT -> (int)facing.toYRot();
            case OUTER_LEFT -> (int)facing.toYRot() + 90;
            case OUTER_RIGHT -> (int)facing.toYRot() + 180;
            case INNER_LEFT -> (int)facing.toYRot() + 270;
            default -> throw new IncompatibleClassChangeError();
        } % 360;
    }

    protected void registerStatesAndModels() {
        ExistingModelFile frameFlat = this.models().getExistingFile(this.modLoc("block/watercraft_frame/flat/frame"));
        YblkShipsBlocks.WOODEN_BOAT_FRAME_FLAT.forEach(woodenBoatFrameFlat(this, frameFlat));
        ExistingModelFile angledFrameStraight = this.models().getExistingFile(this.modLoc("block/watercraft_frame/angled/straight"));
        ExistingModelFile angledFrameInner = this.models().getExistingFile(this.modLoc("block/watercraft_frame/angled/inner"));
        ExistingModelFile angledFrameOuter = this.models().getExistingFile(this.modLoc("block/watercraft_frame/angled/outer"));
        YblkShipsBlocks.WOODEN_BOAT_FRAME_ANGLED.forEach(woodenBoatFrameAngled(this, angledFrameStraight, angledFrameInner, angledFrameOuter));
        this.angledBoatFrame((Block)YblkShipsBlocks.BOAT_FRAME_ANGLED.get(), angledFrameStraight, angledFrameInner, angledFrameOuter);
        this.simpleBlockItem((Block)YblkShipsBlocks.BOAT_FRAME_ANGLED.get(), angledFrameStraight);
        this.simpleBlockWithItem((Block)YblkShipsBlocks.BOAT_FRAME_FLAT.get(), frameFlat);
        this.horizontalBlock((Block)YblkShipsBlocks.OARLOCK.get(), this.models().getExistingFile(this.modLoc("block/oarlock")), 180, OarlockBlock.WATERLOGGED);
        this.simpleBlockItem((Block)YblkShipsBlocks.OARLOCK.get(), this.models().getExistingFile(this.modLoc("block/oarlock")));
        this.horizontalBlock((Block)YblkShipsBlocks.CLEAT.get(), this.models().getExistingFile(this.modLoc("block/cleat")), 180, CleatBlock.WATERLOGGED);
        this.simpleBlockItem((Block)YblkShipsBlocks.CLEAT.get(), this.models().getExistingFile(this.modLoc("block/cleat")));
    }

    public void angledBoatFrame(Block block, ExistingModelFile straight, ExistingModelFile inner, ExistingModelFile outer) {
        this.getVariantBuilder(block).forAllStatesExcept(angledBoatFrame(straight, inner, outer), new Property[]{AngledBoatFrameBlock.WATERLOGGED});
    }

    public void horizontalBlock(Block block, ModelFile model, int angleOffset, Property<?>... ignoredProperties) {
        this.horizontalBlock(block, (Function<BlockState, ModelFile>)($ -> model), angleOffset, ignoredProperties);
    }

    public void horizontalBlock(Block block, Function<BlockState, ModelFile> modelFunc, int angleOffset, Property<?>... ignoredProperties) {
        this.getVariantBuilder(block).forAllStatesExcept(blockState -> {
            int yRot = ((int)((Direction)blockState.getValue(BlockStateProperties.HORIZONTAL_FACING)).toYRot() + angleOffset) % 360;
            return ConfiguredModel.builder().modelFile(modelFunc.apply(blockState)).rotationY(yRot).uvLock(yRot != 0).build();
        }, ignoredProperties);
    }
}
