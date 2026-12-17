package com.yab1oko.yblkships.common.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class FrameTimber extends Block {
    public FrameTimber(Properties properties) { super(properties); }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return FULL[0];
    }

    private static VoxelShape[] frame(int... beams) {
        VoxelShape[] result = new VoxelShape[4];
        for (int i = 0; i < 4; i++) {
            VoxelShape shape = Shapes.empty();
            for (int k = 0; k < beams.length; k += 6) {
                int x = beams[k], z = beams[k+2], X = beams[k+3], Z = beams[k+5];
                shape = Shapes.or(shape, Block.box(x, beams[k+1], z, X, beams[k+4], Z));
                beams[k] = 16 - Z;
                beams[k+2] = x;
                beams[k+3] = 16 - z;
                beams[k+5] = X;
            }
            result[i] = shape.optimize();
        }
        return result;
    }

    static final VoxelShape[] FLAT = frame(
        0, 0, 0, 3, 8, 3,
        0, 0, 13, 3, 8, 16,
        13, 0, 0, 16, 8, 3,
        13, 0, 13, 16, 8, 16,
        3, 0, 0, 13, 2, 2,
        3, 0, 14, 13, 2, 16,
        0, 0, 3, 2, 2, 13,
        14, 0, 3, 16, 2, 13,
        3, 6, 0, 13, 8, 2,
        3, 6, 14, 13, 8, 16,
        0, 6, 3, 2, 8, 13,
        14, 6, 3, 16, 8, 13);
    static final VoxelShape[] FULL = frame(
        1, 0, 1, 4, 16, 4,
        1, 0, 12, 4, 16, 15,
        12, 0, 1, 15, 16, 4,
        12, 0, 12, 15, 16, 15,
        4, 1, 1, 12, 4, 4,
        4, 1, 12, 12, 4, 15,
        1, 1, 4, 4, 4, 12,
        12, 1, 4, 15, 4, 12,
        4, 12, 1, 12, 15, 4,
        4, 12, 12, 12, 15, 15,
        1, 12, 4, 4, 15, 12,
        12, 12, 4, 15, 15, 12);
    static final VoxelShape[] STRAIGHT = frame(
        0, 0, 0, 3, 8, 3,
        13, 0, 0, 16, 8, 3,
        0, 0, 13, 3, 16, 16,
        13, 0, 13, 16, 16, 16,
        3, 0, 0, 13, 2, 2,
        3, 6, 0, 13, 8, 2,
        3, 0, 14, 13, 2, 16,
        3, 6, 14, 13, 8, 16,
        0, 0, 3, 2, 2, 13,
        0, 6, 3, 2, 8, 13,
        14, 0, 3, 16, 2, 13,
        14, 6, 3, 16, 8, 13,
        3, 14, 13, 13, 16, 16);
    static final VoxelShape[] INNER = frame(
        0, 0, 0, 3, 16, 3,
        13, 0, 0, 16, 8, 3,
        0, 0, 13, 3, 16, 16,
        13, 0, 13, 16, 16, 16,
        3, 0, 0, 13, 2, 2,
        3, 6, 0, 13, 8, 2,
        3, 0, 14, 13, 2, 16,
        3, 6, 14, 13, 8, 16,
        0, 0, 3, 2, 2, 13,
        0, 6, 3, 2, 8, 13,
        14, 0, 3, 16, 2, 13,
        14, 6, 3, 16, 8, 13,
        3, 14, 13, 13, 16, 16,
        0, 14, 3, 3, 16, 13);
    static final VoxelShape[] OUTER = frame(
        0, 0, 0, 3, 8, 3,
        13, 0, 0, 16, 8, 3,
        0, 0, 13, 3, 8, 16,
        13, 0, 13, 16, 16, 16,
        3, 0, 0, 13, 2, 2,
        3, 6, 0, 13, 8, 2,
        3, 0, 14, 13, 2, 16,
        3, 6, 14, 13, 8, 16,
        0, 0, 3, 2, 2, 13,
        0, 6, 3, 2, 8, 13,
        14, 0, 3, 16, 2, 13,
        14, 6, 3, 16, 8, 13,
        8, 14, 13, 13, 16, 16,
        13, 14, 8, 16, 16, 13,
        8, 7, 13, 10, 14, 16,
        13, 7, 8, 16, 14, 10);

    /** The same inside corner can be built from either side. Match the actual rails. */
    public static boolean joins(BlockState frame, BlockState expected) {
        return frame.getBlock() instanceof AngledBoatFrameBlock && angled(frame) == angled(expected);
    }

    // Two perpendicular runs meeting at a free end always close the upper rim.
    // Leave the standard stair rules in charge of transitions alongside the floor.
    static BlockState connect(BlockState state, BlockGetter level, BlockPos pos,
                              StairsShape conventional) {
        var facing = state.getValue(AngledBoatFrameBlock.FACING);
        var left = facing.getCounterClockWise();
        var right = facing.getClockWise();
        var front = level.getBlockState(pos.relative(facing)).getBlock();
        var back = level.getBlockState(pos.relative(facing.getOpposite())).getBlock();
        var a = level.getBlockState(pos.relative(left)).getBlock();
        var b = level.getBlockState(pos.relative(right)).getBlock();
        if (!(front instanceof FlatBoatFrameBlock || back instanceof FlatBoatFrameBlock
                || a instanceof FlatBoatFrameBlock || b instanceof FlatBoatFrameBlock)
                && !(front instanceof AngledBoatFrameBlock) && back instanceof AngledBoatFrameBlock
                && (a instanceof AngledBoatFrameBlock) != (b instanceof AngledBoatFrameBlock)) {
            var other = a instanceof AngledBoatFrameBlock ? right : left;
            return state.setValue(AngledBoatFrameBlock.SHAPE,
                other == left ? StairsShape.INNER_LEFT
                    : StairsShape.INNER_RIGHT);
        }
        return state.setValue(AngledBoatFrameBlock.SHAPE,conventional);
    }

    static VoxelShape angled(BlockState state) {
        return switch (state.getValue(AngledBoatFrameBlock.FACING).getSerializedName() + "/" +
                       state.getValue(AngledBoatFrameBlock.SHAPE).getSerializedName()) {
            case "east/inner_left" -> INNER[2];
            case "east/inner_right" -> INNER[3];
            case "east/outer_left" -> OUTER[3];
            case "east/outer_right" -> OUTER[0];
            case "east/straight" -> STRAIGHT[3];
            case "north/inner_left" -> INNER[1];
            case "north/inner_right" -> INNER[2];
            case "north/outer_left" -> OUTER[2];
            case "north/outer_right" -> OUTER[3];
            case "north/straight" -> STRAIGHT[2];
            case "south/inner_left" -> INNER[3];
            case "south/inner_right" -> INNER[0];
            case "south/outer_left" -> OUTER[0];
            case "south/outer_right" -> OUTER[1];
            case "south/straight" -> STRAIGHT[0];
            case "west/inner_left" -> INNER[0];
            case "west/inner_right" -> INNER[1];
            case "west/outer_left" -> OUTER[1];
            case "west/outer_right" -> OUTER[2];
            case "west/straight" -> STRAIGHT[1];
            default -> throw new IllegalArgumentException(state.toString());
        };
    }
}
