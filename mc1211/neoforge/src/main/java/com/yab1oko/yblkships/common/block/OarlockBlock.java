package com.yab1oko.yblkships.common.block;

import com.yab1oko.yblkships.drakkar.Drakkar;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class OarlockBlock extends AbstractHullSideBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;
    private static final VoxelShape SHAPE_NORTH = Stream.of(Block.box(3.0, 0.0, 0.0, 13.0, 3.0, 3.0))
        .reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR))
        .get();
    private static final VoxelShape SHAPE_SOUTH = Stream.of(Block.box(3.0, 0.0, 13.0, 13.0, 3.0, 16.0))
        .reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR))
        .get();
    private static final VoxelShape SHAPE_WEST = Stream.of(Block.box(0.0, 0.0, 3.0, 3.0, 3.0, 13.0))
        .reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR))
        .get();
    private static final VoxelShape SHAPE_EAST = Stream.of(Block.box(13.0, 0.0, 3.0, 16.0, 3.0, 13.0))
        .reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR))
        .get();

    @Override protected com.mojang.serialization.MapCodec<OarlockBlock> codec() { return simpleCodec(OarlockBlock::new); }

    public OarlockBlock(Properties pProperties) {
        super(pProperties);
        this.registerDefaultState(
            (BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH)).setValue(WATERLOGGED, false)
        );
    }

    public VoxelShape getShape(BlockState pstate, BlockGetter pLevel, BlockPos pPos, CollisionContext pContext) {
        Direction direction = (Direction)pstate.getValue(FACING);

        return switch (direction) {
            case DOWN, UP, NORTH -> SHAPE_NORTH;
            case SOUTH -> SHAPE_SOUTH;
            case WEST -> SHAPE_WEST;
            case EAST -> SHAPE_EAST;
            default -> throw new IncompatibleClassChangeError();
        };
    }

    public void onPlace(BlockState pState, Level pLevel, BlockPos pPos, BlockState pOldState, boolean pIsMoving) {
        if (!pOldState.is(pState.getBlock())) {
            this.validateMultiblock(pLevel, pPos, pState);
        }

        super.onPlace(pState, pLevel, pPos, pOldState, pIsMoving);
    }

    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && placer instanceof Player player && level.getBlockState(pos).is(this)) {
            Drakkar.layKeel(level, pos.below(), player);
        }
    }

    public void validateMultiblock(Level level, BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server) {
            SmallShipKeel.ROWBOAT.assemble(server, pos, state);
        }
    }
}
