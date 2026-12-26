package com.yab1oko.yblkships.common.block;

import com.yab1oko.yblkships.shipyard.ShipAssembly;
import java.util.IdentityHashMap;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

public class AngledBoatFrameBlock extends Block implements SimpleWaterloggedBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<StairsShape> SHAPE = BlockStateProperties.STAIRS_SHAPE;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    protected static final VoxelShape[] SHAPES;
    private static final int[] SHAPE_BY_STATE = new int[]{12, 5, 3, 10, 14, 13, 7, 11, 13, 7, 11, 14, 8, 4, 1, 2, 4, 1, 2, 8};
    private final IdentityHashMap<Item, BoatFrame> boatFrames = new IdentityHashMap<>();

    public AngledBoatFrameBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(
            (BlockState)((BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH))
                    .setValue(SHAPE, StairsShape.STRAIGHT))
                .setValue(WATERLOGGED, false)
        );
    }

    public static boolean isInner(BlockState blockState) {
        return blockState.getValue(SHAPE) == StairsShape.INNER_LEFT || blockState.getValue(SHAPE) == StairsShape.INNER_RIGHT;
    }

    public static boolean isOuter(BlockState blockState) {
        return blockState.getValue(SHAPE) == StairsShape.OUTER_LEFT || blockState.getValue(SHAPE) == StairsShape.OUTER_RIGHT;
    }

    public static boolean isStraight(BlockState blockState) {
        return blockState.getValue(SHAPE) == StairsShape.STRAIGHT;
    }

    public static Direction[] getSolid(BlockState state) {
        AngledBoatFrameBlock.ConstantShape shape = AngledBoatFrameBlock.ConstantShape.getConstantShape(state);
        AngledBoatFrameBlock.ConstantDirection directions = AngledBoatFrameBlock.ConstantDirection.getConstantDirection(state);
        if (shape == AngledBoatFrameBlock.ConstantShape.STRAIGHT) {
            return new Direction[]{(Direction)state.getValue(FACING)};
        } else {
            if (shape == AngledBoatFrameBlock.ConstantShape.INNER) {
                if (directions == AngledBoatFrameBlock.ConstantDirection.NORTH_AND_EAST) {
                    return new Direction[]{Direction.WEST, Direction.SOUTH};
                }

                if (directions == AngledBoatFrameBlock.ConstantDirection.SOUTH_AND_EAST) {
                    return new Direction[]{Direction.WEST, Direction.NORTH};
                }

                if (directions == AngledBoatFrameBlock.ConstantDirection.NORTH_AND_WEST) {
                    return new Direction[]{Direction.SOUTH, Direction.EAST};
                }

                if (directions == AngledBoatFrameBlock.ConstantDirection.SOUTH_AND_WEST) {
                    return new Direction[]{Direction.EAST, Direction.NORTH};
                }
            }

            return new Direction[0];
        }
    }

    private static VoxelShape[] makeShapes(
        VoxelShape slabShape, VoxelShape northWestCorner, VoxelShape northEastCorner, VoxelShape southWestCorner, VoxelShape southEastCorner
    ) {
        return IntStream.range(0, 16)
            .mapToObj(bitfield -> makeStairShape(bitfield, slabShape, northWestCorner, northEastCorner, southWestCorner, southEastCorner))
            .toArray(VoxelShape[]::new);
    }

    private static VoxelShape makeStairShape(
        int bitfield, VoxelShape slabShape, VoxelShape northWestCorner, VoxelShape northEastCorner, VoxelShape southWestCorner, VoxelShape southEastCorner
    ) {
        VoxelShape northWestCornerOpposite = northWestCorner.move(0.0, -0.5, 0.0);
        VoxelShape northEastCornerOpposite = northEastCorner.move(0.0, -0.5, 0.0);
        VoxelShape southWestCornerOpposite = southWestCorner.move(0.0, -0.5, 0.0);
        VoxelShape southEastCornerOpposite = southEastCorner.move(0.0, -0.5, 0.0);
        VoxelShape voxelshape = slabShape;
        if ((bitfield & 1) != 0) {
            voxelshape = Shapes.or(slabShape, northWestCorner);
            voxelshape = Shapes.join(voxelshape, northWestCornerOpposite, BooleanOp.ONLY_FIRST);
        }

        if ((bitfield & 2) != 0) {
            voxelshape = Shapes.or(voxelshape, northEastCorner);
            voxelshape = Shapes.join(voxelshape, northEastCornerOpposite, BooleanOp.ONLY_FIRST);
        }

        if ((bitfield & 4) != 0) {
            voxelshape = Shapes.or(voxelshape, southWestCorner);
            voxelshape = Shapes.join(voxelshape, southWestCornerOpposite, BooleanOp.ONLY_FIRST);
        }

        if ((bitfield & 8) != 0) {
            voxelshape = Shapes.or(voxelshape, southEastCorner);
            voxelshape = Shapes.join(voxelshape, southEastCornerOpposite, BooleanOp.ONLY_FIRST);
        }

        return voxelshape;
    }

    protected static StairsShape getStairsShape(BlockState blockState, BlockGetter blockGetter, BlockPos blockPos) {
        Direction direction = (Direction)blockState.getValue(FACING);
        BlockState neighborBlockState = blockGetter.getBlockState(blockPos.relative(direction));
        if (isAngledBoatFrame(neighborBlockState)) {
            Direction neighborFacing = (Direction)neighborBlockState.getValue(FACING);
            if (neighborFacing.getAxis() != ((Direction)blockState.getValue(FACING)).getAxis()
                && canTakeShape(blockState, blockGetter, blockPos, neighborFacing.getOpposite())) {
                if (neighborFacing == direction.getCounterClockWise()) {
                    return StairsShape.OUTER_LEFT;
                }

                return StairsShape.OUTER_RIGHT;
            }
        }

        neighborBlockState = blockGetter.getBlockState(blockPos.relative(direction.getOpposite()));
        if (isAngledBoatFrame(neighborBlockState)) {
            Direction neighborFacing = (Direction)neighborBlockState.getValue(FACING);
            if (neighborFacing.getAxis() != ((Direction)blockState.getValue(FACING)).getAxis()
                && canTakeShape(blockState, blockGetter, blockPos, neighborFacing)) {
                if (neighborFacing == direction.getCounterClockWise()) {
                    return StairsShape.INNER_LEFT;
                }

                return StairsShape.INNER_RIGHT;
            }
        }

        return StairsShape.STRAIGHT;
    }

    private static boolean canTakeShape(BlockState blockState, BlockGetter blockGetter, BlockPos blockPos, Direction direction) {
        BlockState blockstate = blockGetter.getBlockState(blockPos.relative(direction));
        return !isAngledBoatFrame(blockstate) || blockstate.getValue(FACING) != blockState.getValue(FACING);
    }

    public static boolean isAngledBoatFrame(BlockState blockState) {
        return blockState.getBlock() instanceof AngledBoatFrameBlock;
    }

    public final void registerFrame(Item item, BoatFrame boatFrame) {
        assert boatFrame instanceof Block : "Registered Frames must be implemented on a Block";

        this.boatFrames.put(item, boatFrame);
    }

    @Nullable
    protected BoatFrame getFrame(Item item) {
        return this.boatFrames.get(item);
    }

    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!state.is(next.getBlock())) FrameProgress.clear(level, pos);
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected net.minecraft.world.ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        return switch (use(state,level,pos,player,hand,hit)) {
            case CONSUME, CONSUME_PARTIAL -> net.minecraft.world.ItemInteractionResult.CONSUME;
            case SUCCESS, SUCCESS_NO_ITEM_USED -> net.minecraft.world.ItemInteractionResult.SUCCESS;
            case FAIL -> net.minecraft.world.ItemInteractionResult.FAIL;
            default -> net.minecraft.world.ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        };
    }

    public InteractionResult use(BlockState blockState, Level level, BlockPos blockPos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (hand != InteractionHand.MAIN_HAND || !player.mayBuild() || player.isSpectator()) return InteractionResult.PASS;
        if (player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
            if (FrameProgress.undo(level, blockPos, player)) {
                return InteractionResult.SUCCESS;
            }
            return InteractionResult.PASS;
        }
        Item pending = FrameProgress.pending(level, blockPos);
        ItemStack heldStack = ShipAssembly.frameStack(
            player,
            hand,
            stack -> this.getFrame(stack.getItem()) != null && (pending == null || stack.is(pending))
        );
        if (heldStack.isEmpty()) return ShipAssembly.rejectedFrame(player);
        BoatFrame frameBlock = this.getFrame(heldStack.getItem());
        if (frameBlock == null) {
            return InteractionResult.PASS;
        } else {
            BlockState frameBlockstate = frameBlock.inheritFrameProperties(blockState);
            if (!FrameProgress.advance(level, blockPos, player, heldStack, true)) {
                return InteractionResult.SUCCESS;
            } else {
                level.setBlockAndUpdate(blockPos, frameBlockstate);
                SoundType soundType = frameBlockstate.getSoundType();
                level.playSound(
                    null, blockPos, soundType.getPlaceSound(), SoundSource.BLOCKS, (soundType.getVolume() + 1.0F) / 2.0F, soundType.getPitch() * 0.8F
                );
                return InteractionResult.SUCCESS;
            }
        }
    }

    public boolean useShapeForLightOcclusion(BlockState blockState) {
        return true;
    }

    public VoxelShape getShape(BlockState blockState, BlockGetter blockGetter, BlockPos blockPos, CollisionContext context) {
        return FrameTimber.angled(blockState);
    }

    private int getShapeIndex(BlockState blockState) {
        return ((StairsShape)blockState.getValue(SHAPE)).ordinal() * 4 + ((Direction)blockState.getValue(FACING)).get2DDataValue();
    }

    public BlockState getStateForPlacement(BlockPlaceContext placeContext) {
        BlockPos blockpos = placeContext.getClickedPos();
        FluidState fluidstate = placeContext.getLevel().getFluidState(blockpos);
        BlockState blockstate = (BlockState)((BlockState)this.defaultBlockState().setValue(FACING, placeContext.getHorizontalDirection()))
            .setValue(WATERLOGGED, fluidstate.getType() == Fluids.WATER);
        return com.yab1oko.yblkships.shipyard.PlanBook.snap(placeContext, FrameTimber.connect(blockstate, placeContext.getLevel(), blockpos, getStairsShape(blockstate, placeContext.getLevel(), blockpos)));
    }

    public BlockState updateShape(
        BlockState blockState, Direction direction, BlockState neighborState, LevelAccessor levelAccessor, BlockPos blockPos, BlockPos neighborPos
    ) {
        if ((Boolean)blockState.getValue(WATERLOGGED)) {
            levelAccessor.scheduleTick(blockPos, Fluids.WATER, Fluids.WATER.getTickDelay(levelAccessor));
        }

        return direction.getAxis().isHorizontal()
            ? FrameTimber.connect(blockState, levelAccessor, blockPos, getStairsShape(blockState, levelAccessor, blockPos))
            : super.updateShape(blockState, direction, neighborState, levelAccessor, blockPos, neighborPos);
    }

    public BlockState rotate(BlockState blockState, Rotation rotation) {
        return (BlockState)blockState.setValue(FACING, rotation.rotate((Direction)blockState.getValue(FACING)));
    }

    public BlockState mirror(BlockState blockState, Mirror mirror) {
        Direction direction = (Direction)blockState.getValue(FACING);
        StairsShape stairsshape = (StairsShape)blockState.getValue(SHAPE);
        switch (mirror) {
            case LEFT_RIGHT:
                if (direction.getAxis() == Axis.Z) {
                    return switch (stairsshape) {
                        case INNER_LEFT -> (BlockState)blockState.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, StairsShape.INNER_RIGHT);
                        case INNER_RIGHT -> (BlockState)blockState.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, StairsShape.INNER_LEFT);
                        case OUTER_LEFT -> (BlockState)blockState.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, StairsShape.OUTER_RIGHT);
                        case OUTER_RIGHT -> (BlockState)blockState.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, StairsShape.OUTER_LEFT);
                        default -> blockState.rotate(Rotation.CLOCKWISE_180);
                    };
                }
                break;
            case FRONT_BACK:
                if (direction.getAxis() == Axis.X) {
                    return switch (stairsshape) {
                        case INNER_LEFT -> (BlockState)blockState.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, StairsShape.INNER_LEFT);
                        case INNER_RIGHT -> (BlockState)blockState.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, StairsShape.INNER_RIGHT);
                        case OUTER_LEFT -> (BlockState)blockState.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, StairsShape.OUTER_RIGHT);
                        case OUTER_RIGHT -> (BlockState)blockState.rotate(Rotation.CLOCKWISE_180).setValue(SHAPE, StairsShape.OUTER_LEFT);
                        case STRAIGHT -> blockState.rotate(Rotation.CLOCKWISE_180);
                        default -> throw new IncompatibleClassChangeError();
                    };
                }
        }

        return super.mirror(blockState, mirror);
    }

    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        builder.add(new Property[]{FACING, SHAPE, WATERLOGGED});
    }

    public FluidState getFluidState(BlockState blockState) {
        return blockState.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(blockState);
    }

    public boolean isPathfindable(BlockState blockState, BlockGetter blockGetter, BlockPos blockPos, PathComputationType computationType) {
        return false;
    }

    static {
        VoxelShape bottom = Block.box(0.0, 0.0, 0.0, 16.0, 8.0, 16.0);
        VoxelShape northWest = Block.box(0.0, 8.0, 0.0, 8.0, 16.0, 8.0);
        VoxelShape northEast = Block.box(8.0, 8.0, 0.0, 16.0, 16.0, 8.0);
        VoxelShape southWest = Block.box(0.0, 8.0, 8.0, 8.0, 16.0, 16.0);
        VoxelShape southEast = Block.box(8.0, 8.0, 8.0, 16.0, 16.0, 16.0);
        SHAPES = makeShapes(bottom, northWest, northEast, southWest, southEast);
    }

    public static enum ConstantDirection {
        NORTH_AND_EAST,
        NORTH_AND_WEST,
        SOUTH_AND_EAST,
        SOUTH_AND_WEST,
        NORTH_AND_SOUTH,
        EAST_AND_WEST;

        @Nullable
        public static AngledBoatFrameBlock.ConstantDirection getConstantDirection(BlockState blockState) {
            if (!(blockState.getBlock() instanceof AngledBoatFrameBlock)) {
                return null;
            } else {
                return switch ((Direction)blockState.getValue(AngledBoatFrameBlock.FACING)) {
                    case SOUTH -> {
                        switch ((StairsShape)blockState.getValue(AngledBoatFrameBlock.SHAPE)) {
                            case INNER_LEFT:
                                yield NORTH_AND_WEST;
                            case INNER_RIGHT:
                                yield NORTH_AND_EAST;
                            case OUTER_LEFT:
                                yield SOUTH_AND_EAST;
                            case OUTER_RIGHT:
                                yield SOUTH_AND_WEST;
                            case STRAIGHT:
                                yield EAST_AND_WEST;
                            default:
                                throw new IncompatibleClassChangeError();
                        }
                    }
                    case NORTH -> {
                        switch ((StairsShape)blockState.getValue(AngledBoatFrameBlock.SHAPE)) {
                            case INNER_LEFT:
                                yield SOUTH_AND_EAST;
                            case INNER_RIGHT:
                                yield SOUTH_AND_WEST;
                            case OUTER_LEFT:
                                yield NORTH_AND_WEST;
                            case OUTER_RIGHT:
                                yield NORTH_AND_EAST;
                            case STRAIGHT:
                                yield EAST_AND_WEST;
                            default:
                                throw new IncompatibleClassChangeError();
                        }
                    }
                    case EAST -> {
                        switch ((StairsShape)blockState.getValue(AngledBoatFrameBlock.SHAPE)) {
                            case INNER_LEFT:
                                yield SOUTH_AND_WEST;
                            case INNER_RIGHT:
                                yield NORTH_AND_WEST;
                            case OUTER_LEFT:
                                yield NORTH_AND_EAST;
                            case OUTER_RIGHT:
                                yield SOUTH_AND_EAST;
                            case STRAIGHT:
                                yield NORTH_AND_SOUTH;
                            default:
                                throw new IncompatibleClassChangeError();
                        }
                    }
                    case WEST -> {
                        switch ((StairsShape)blockState.getValue(AngledBoatFrameBlock.SHAPE)) {
                            case INNER_LEFT:
                                yield NORTH_AND_EAST;
                            case INNER_RIGHT:
                                yield SOUTH_AND_EAST;
                            case OUTER_LEFT:
                                yield SOUTH_AND_WEST;
                            case OUTER_RIGHT:
                                yield NORTH_AND_WEST;
                            case STRAIGHT:
                                yield NORTH_AND_SOUTH;
                            default:
                                throw new IncompatibleClassChangeError();
                        }
                    }
                    default -> null;
                };
            }
        }

        @Nullable
        public static AngledBoatFrameBlock.ConstantDirection rotateConstantDirection(
            AngledBoatFrameBlock.ConstantDirection constantDirection, Direction direction
        ) {
            return switch (direction) {
                case SOUTH -> {
                    switch (constantDirection) {
                        case NORTH_AND_SOUTH:
                        case EAST_AND_WEST:
                            yield constantDirection;
                        case NORTH_AND_EAST:
                            yield SOUTH_AND_WEST;
                        case NORTH_AND_WEST:
                            yield SOUTH_AND_EAST;
                        case SOUTH_AND_EAST:
                            yield NORTH_AND_WEST;
                        case SOUTH_AND_WEST:
                            yield NORTH_AND_EAST;
                        default:
                            throw new IncompatibleClassChangeError();
                    }
                }
                case NORTH -> constantDirection;
                case EAST -> {
                    switch (constantDirection) {
                        case NORTH_AND_SOUTH:
                            yield EAST_AND_WEST;
                        case EAST_AND_WEST:
                            yield NORTH_AND_SOUTH;
                        case NORTH_AND_EAST:
                            yield SOUTH_AND_EAST;
                        case NORTH_AND_WEST:
                            yield NORTH_AND_EAST;
                        case SOUTH_AND_EAST:
                            yield SOUTH_AND_WEST;
                        case SOUTH_AND_WEST:
                            yield NORTH_AND_WEST;
                        default:
                            throw new IncompatibleClassChangeError();
                    }
                }
                case WEST -> {
                    switch (constantDirection) {
                        case NORTH_AND_SOUTH:
                            yield EAST_AND_WEST;
                        case EAST_AND_WEST:
                            yield NORTH_AND_SOUTH;
                        case NORTH_AND_EAST:
                            yield NORTH_AND_WEST;
                        case NORTH_AND_WEST:
                            yield SOUTH_AND_WEST;
                        case SOUTH_AND_EAST:
                            yield NORTH_AND_EAST;
                        case SOUTH_AND_WEST:
                            yield SOUTH_AND_EAST;
                        default:
                            throw new IncompatibleClassChangeError();
                    }
                }
                default -> null;
            };
        }
    }

    public static enum ConstantShape {
        STRAIGHT,
        INNER,
        OUTER;

        public static AngledBoatFrameBlock.ConstantShape getConstantShape(BlockState blockState) {
            if (AngledBoatFrameBlock.isInner(blockState)) {
                return INNER;
            } else {
                return AngledBoatFrameBlock.isOuter(blockState) ? OUTER : STRAIGHT;
            }
        }
    }
}
