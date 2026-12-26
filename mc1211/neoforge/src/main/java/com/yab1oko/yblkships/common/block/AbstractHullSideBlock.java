package com.yab1oko.yblkships.common.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SimpleWaterloggedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

public abstract class AbstractHullSideBlock extends HorizontalDirectionalBlock implements SimpleWaterloggedBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty WATERLOGGED = BlockStateProperties.WATERLOGGED;

    protected AbstractHullSideBlock(Properties pProperties) {
        super(pProperties);
        this.registerDefaultState(
            (BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH)).setValue(WATERLOGGED, false)
        );
    }

    public static boolean isSupportedByWatercraftFrame(LevelReader pLevel, BlockPos thispos) {
        return !(pLevel.getBlockState(thispos.below()).getBlock() instanceof AngledWoodenBoatFrameBlock)
                && !(pLevel.getBlockState(thispos.below()).getBlock() instanceof AngledBoatFrameBlock)
            ? false
            : AngledBoatFrameBlock.ConstantShape.getConstantShape(pLevel.getBlockState(thispos.below())) == AngledBoatFrameBlock.ConstantShape.INNER
                || AngledBoatFrameBlock.ConstantShape.getConstantShape(pLevel.getBlockState(thispos.below())) == AngledBoatFrameBlock.ConstantShape.STRAIGHT;
    }

    public boolean canSurvive(BlockState pState, LevelReader pLevel, BlockPos pPos) {
        return isSupportedByWatercraftFrame(pLevel, pPos);
    }

    public BlockState getStateForPlacement(BlockPlaceContext pContext) {
        Direction direction = pContext.getClickedFace();
        BlockPos blockpos = pContext.getClickedPos();
        FluidState fluidstate = pContext.getLevel().getFluidState(blockpos);
        LevelAccessor level = pContext.getLevel();
        BlockState blockstate = (BlockState)((BlockState)this.defaultBlockState().setValue(FACING, pContext.getHorizontalDirection().getOpposite()))
            .setValue(WATERLOGGED, fluidstate.getType() == Fluids.WATER);
        if (level.getBlockState(blockpos.below()).getBlock() instanceof AngledWoodenBoatFrameBlock
            || level.getBlockState(blockpos.below()).getBlock() instanceof AngledBoatFrameBlock) {
            Direction[] directions = AngledBoatFrameBlock.getSolid(level.getBlockState(blockpos.below()));
            // On an inside corner either rail supports a cleat. With an active
            // plan choose the outer rail even when the player faces along the hull.
            var player = pContext.getPlayer();
            if (player != null && !player.isShiftKeyDown()) {
                var guide = com.yab1oko.yblkships.shipyard.PlanBook.guide(player);
                var goal = guide == null ? null : guide.cells().get(blockpos);
                if (goal != null && goal.is(this)) {
                    for (Direction dir : directions) {
                        if (goal.getValue(FACING) == dir) return blockstate.setValue(FACING, dir);
                    }
                }
            }
            if (directions.length == 0) {
                return blockstate;
            }

            for (Direction dir : directions) {
                if (dir == pContext.getHorizontalDirection().getOpposite()) {
                    return blockstate;
                }

                if (dir == pContext.getHorizontalDirection()) {
                    return (BlockState)blockstate.setValue(FACING, pContext.getHorizontalDirection());
                }
            }

            blockstate = (BlockState)blockstate.setValue(FACING, directions[0]);
        }

        return blockstate;
    }

    public RenderShape getRenderShape(BlockState pState) {
        return RenderShape.MODEL;
    }

    protected void createBlockStateDefinition(Builder<Block, BlockState> pBuilder) {
        pBuilder.add(new Property[]{FACING, WATERLOGGED});
    }

    public FluidState getFluidState(BlockState blockState) {
        return blockState.getValue(WATERLOGGED) ? Fluids.WATER.getSource(false) : super.getFluidState(blockState);
    }

    public boolean useShapeForLightOcclusion(BlockState pState) {
        return true;
    }

    public BlockState updateShape(
        BlockState pState, Direction pFacing, BlockState pFacingState, LevelAccessor pLevel, BlockPos pCurrentPos, BlockPos pFacingPos
    ) {
        return !pState.canSurvive(pLevel, pCurrentPos)
            ? Blocks.AIR.defaultBlockState()
            : super.updateShape(pState, pFacing, pFacingState, pLevel, pCurrentPos, pFacingPos);
    }
}
