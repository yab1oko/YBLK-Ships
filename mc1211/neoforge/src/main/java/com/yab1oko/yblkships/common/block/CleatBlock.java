package com.yab1oko.yblkships.common.block;

import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class CleatBlock extends AbstractHullSideBlock {
    private static final VoxelShape SHAPE_NORTH = Stream.of(Block.box(5.0, 0.0, 2.0, 11.0, 2.0, 4.0))
        .reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR))
        .get();
    private static final VoxelShape SHAPE_SOUTH = Stream.of(Block.box(5.0, 0.0, 12.0, 11.0, 2.0, 14.0))
        .reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR))
        .get();
    private static final VoxelShape SHAPE_WEST = Stream.of(Block.box(2.0, 0.0, 5.0, 4.0, 2.0, 11.0))
        .reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR))
        .get();
    private static final VoxelShape SHAPE_EAST = Stream.of(Block.box(12.0, 0.0, 5.0, 14.0, 2.0, 11.0))
        .reduce((v1, v2) -> Shapes.join(v1, v2, BooleanOp.OR))
        .get();

    @Override protected com.mojang.serialization.MapCodec<CleatBlock> codec() { return simpleCodec(CleatBlock::new); }

    public CleatBlock(Properties pProperties) {
        super(pProperties);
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

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity user,
                            net.minecraft.world.item.ItemStack stack) {
        super.setPlacedBy(level, pos, state, user, stack);
        if (user instanceof net.minecraft.world.entity.player.Player player && level.getBlockState(pos).is(this))
            com.yab1oko.yblkships.shipyard.LargeShipPlan.finishFrame(level, pos.below(), player);
    }

    public void onPlace(BlockState pState, Level pLevel, BlockPos pPos, BlockState pOldState, boolean pIsMoving) {
        if (!pOldState.is(pState.getBlock())) {
            this.validateMultiblock(pLevel, pPos, pState);
        }

        super.onPlace(pState, pLevel, pPos, pOldState, pIsMoving);
    }

    public void validateMultiblock(Level level, BlockPos pos, BlockState state) {
        if (level instanceof ServerLevel server) {
            SmallShipKeel.SLOOP.assemble(server, pos, state);
        }
    }
}
