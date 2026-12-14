package com.yab1oko.yblkships.common.block;

import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.util.BoatMaterial;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.Vec3;

public enum SmallShipKeel {
    ROWBOAT("oarlock", "anb", "WfE", "gsh"),
    SLOOP("cleat", " ab ", " we ", "AcdB", "wffe", "wffe", "WffE", "gijh", " gh ");

    private final String fitting;
    private final String[] rows;

    private SmallShipKeel(String fitting, String... rows) {
        this.fitting = fitting;
        this.rows = rows;
    }

    public String[] pattern() {
        return java.util.Arrays.stream(rows).map(row -> row.toLowerCase(java.util.Locale.ROOT)).toArray(String[]::new);
    }

    public boolean needsFitting(int row, int column) {
        return Character.isUpperCase(rows[row].charAt(column));
    }

    public static BlockState orient(BlockState frame, char piece, Direction bow) {
        // Facing the two outer corners forward makes them straighten on neighbour updates.
        Direction facing = switch (piece) {
            case 'e', 'd', 'j' -> bow.getClockWise();
            case 'g', 'h', 's' -> bow.getOpposite();
            case 'w', 'c', 'i' -> bow.getCounterClockWise();
            default -> bow;
        };
        StairsShape shape = switch (piece) {
            case 'a', 'h' -> StairsShape.INNER_LEFT;
            case 'b', 'g' -> StairsShape.INNER_RIGHT;
            case 'c', 'j' -> StairsShape.OUTER_RIGHT;
            case 'd', 'i' -> StairsShape.OUTER_LEFT;
            default -> StairsShape.STRAIGHT;
        };
        return frame.setValue(AngledBoatFrameBlock.FACING, facing).setValue(AngledBoatFrameBlock.SHAPE, shape);
    }

    void assemble(ServerLevel level, BlockPos fittingPos, BlockState state) {
        if (level.getBlockState(fittingPos).equals(state)) {
            if (BoatFrame.fromBlockstate(level.getBlockState(fittingPos.below())) instanceof VanillaWood wood && !wood.withstandsLava()) {
                Direction outward = (Direction)state.getValue(AbstractHullSideBlock.FACING);

                for (Direction bow : List.of(outward.getClockWise(), outward.getCounterClockWise())) {
                    Direction right = bow.getClockWise();
                    int col = outward == right ? this.rows[0].length() - 1 : 0;

                    for (int row = 0; row < this.rows.length; row++) {
                        if (needsFitting(row, col)) {
                            BlockPos origin = fittingPos.below().relative(bow, row).relative(right, -col);
                            List<BlockPos> blocks = this.match(level, origin, bow, wood);
                            if (!blocks.isEmpty()) {
                                Entity ship = this.create(level, origin, bow, wood);
                                if (ship != null && level.addFreshEntity(ship)) {
                                    for (BlockPos pos : blocks) {
                                        level.destroyBlock(pos, false);
                                    }


                                }

                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    private List<BlockPos> match(ServerLevel level, BlockPos origin, Direction bow, VanillaWood wood) {
        ArrayList<BlockPos> blocks = new ArrayList<>();
        Direction right = bow.getClockWise();

        for (int row = 0; row < this.rows.length; row++) {
            for (int col = 0; col < this.rows[row].length(); col++) {
                char cell = this.rows[row].charAt(col);
                if (cell != ' ') {
                    BlockPos pos = origin.relative(bow, -row).relative(right, col);
                    BlockState frame = level.getBlockState(pos);
                    if (BoatFrame.fromBlockstate(frame) != wood
                        || !ProcessedBoatFrame.isFullyProcessed(frame)
                        || !matchesShape(frame, Character.toLowerCase(cell), bow)) {
                        return List.of();
                    }

                    if (needsFitting(row, col)) {
                        BlockState top = level.getBlockState(pos.above());
                        Direction facing = col == 0 ? right.getOpposite() : right;
                        if (!top.is(FrameBlocks.get(this.fitting)) || top.getValue(AbstractHullSideBlock.FACING) != facing) {
                            return List.of();
                        }

                        blocks.add(pos.above());
                    }

                    blocks.add(pos);
                }
            }
        }

        return blocks;
    }

    private static boolean matchesShape(BlockState frame, char cell, Direction bow) {
        if (cell == 'f') {
            return frame.getBlock() instanceof FlatBoatFrameBlock;
        } else if (!(frame.getBlock() instanceof AngledBoatFrameBlock)) {
            return false;
        } else {
            BlockState expected = orient(frame, cell, bow);
            if (AngledBoatFrameBlock.ConstantShape.getConstantShape(frame)
                    != AngledBoatFrameBlock.ConstantShape.getConstantShape(expected)) return false;
            if (expected.getValue(AngledBoatFrameBlock.SHAPE) == StairsShape.STRAIGHT)
                return frame.getValue(AngledBoatFrameBlock.FACING) == expected.getValue(AngledBoatFrameBlock.FACING);
            return AngledBoatFrameBlock.ConstantDirection.getConstantDirection(frame)
                == AngledBoatFrameBlock.ConstantDirection.getConstantDirection(expected);
        }
    }

    private Entity create(ServerLevel level, BlockPos origin, Direction bow, VanillaWood wood) {
        Vec3 center = Vec3.atBottomCenterOf(origin);
        if (this == ROWBOAT) {
            if (((EntityType)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.ID)).create(level) instanceof YblkRowboat boat) {
                boat.finishRig(wood.getSerializedName(), 0, 0);
                boat.setPos(center.relative(bow.getOpposite(), 1.0).relative(bow.getClockWise(), 1.0).add(0.0, 0.5, 0.0));
                boat.setYRot(bow.toYRot());
                return boat;
            } else {
                return null;
            }
        } else {
            Optional<EntityType<?>> type = wood.getEntityType(BoatMaterial.BoatType.CONSTRUCTION_SLOOP);
            Entity build = type.isPresent() ? type.get().create(level) : null;
            if (build != null) {
                build.setPos(center.relative(bow.getOpposite(), 3.5).relative(bow.getClockWise(), 1.5));
                build.setYRot(bow.toYRot());
            }

            return build;
        }
    }
}
