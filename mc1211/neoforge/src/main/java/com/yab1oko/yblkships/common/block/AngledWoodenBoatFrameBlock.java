package com.yab1oko.yblkships.common.block;

import com.yab1oko.yblkships.shipyard.LargeShipPlan;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import com.yab1oko.yblkships.util.BoatMaterial;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.BlockBehaviour.Properties;
import net.minecraft.world.level.block.state.StateDefinition.Builder;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.StairsShape;
import net.minecraft.world.phys.BlockHitResult;

public class AngledWoodenBoatFrameBlock extends AngledBoatFrameBlock implements ProcessedBoatFrame {
    public static final IntegerProperty FRAME_PROCESSED = YblkShipsBlockStateProperties.FRAME_PROCESSED;
    public static final int FULLY_PROCESSED = 3;
    public final BoatMaterial boatMaterial;

    public AngledWoodenBoatFrameBlock(BoatMaterial boatMaterial, Properties properties) {
        super(properties);
        this.registerDefaultState(
            (BlockState)((BlockState)((BlockState)((BlockState)((BlockState)this.stateDefinition.any()).setValue(FACING, Direction.NORTH))
                        .setValue(SHAPE, StairsShape.STRAIGHT))
                    .setValue(WATERLOGGED, false))
                .setValue(FRAME_PROCESSED, 0)
        );
        this.boatMaterial = boatMaterial;
    }

    @Override
    protected void createBlockStateDefinition(Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(new Property[]{FRAME_PROCESSED}));
    }

    @Override
    public InteractionResult use(BlockState blockState, Level level, BlockPos blockPos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        } else {
            ItemStack heldStack = ShipAssembly.buildingStack(
                player,
                hand,
                stack -> stack.is(this.boatMaterial.getDeckItem())
            );
            int processState = (Integer)blockState.getValue(FRAME_PROCESSED);
            if (heldStack.isEmpty()) {
                if (level.isClientSide) return InteractionResult.SUCCESS;
                if (FrameProgress.undo(level, blockPos, player)) return InteractionResult.SUCCESS;
                if (!player.getAbilities().instabuild) {
                    player.getInventory().placeItemBackInInventory(new ItemStack(this.boatMaterial.getDeckItem()));
                }

                if (processState == 0) {
                    BlockState newState = (BlockState)((BlockState)FrameBlocks.get("watercraft_frame_angled")
                            .defaultBlockState()
                            .setValue(SHAPE, (StairsShape)blockState.getValue(SHAPE)))
                        .setValue(FACING, (Direction)blockState.getValue(FACING));
                    level.setBlockAndUpdate(blockPos, newState);
                    return InteractionResult.SUCCESS;
                } else {
                    level.setBlockAndUpdate(blockPos, (BlockState)blockState.setValue(FRAME_PROCESSED, processState - 1));
                    return InteractionResult.SUCCESS;
                }
            } else if (heldStack.is(this.boatMaterial.getDeckItem())) {
                if (processState < 3) {
                    if (!FrameProgress.advance(level, blockPos, player, heldStack, true)) {
                        return InteractionResult.SUCCESS;
                    }

                    level.setBlockAndUpdate(blockPos, (BlockState)blockState.cycle(FRAME_PROCESSED));
                    level.playSound(null, blockPos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.5F, level.getRandom().nextFloat() * 0.1F + 0.9F);
                    if (processState + 1 == 3) {
                        if (!level.isClientSide && LargeShipPlan.finishFrame(level, blockPos, player) != InteractionResult.PASS) {
                            return InteractionResult.SUCCESS;
                        }

                        triggerDetection(level, blockPos);
                    }

                    return InteractionResult.SUCCESS;
                } else {
                    if (!level.isClientSide) {
                        LargeShipPlan.finishFrame(level, blockPos, player);
                    }

                    return InteractionResult.CONSUME;
                }
            } else {
                return InteractionResult.PASS;
            }
        }
    }

    public static void triggerDetection(Level level, BlockPos blockPos) {
        BlockPos search = blockPos.above();

        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                BlockPos cur = search.relative(Axis.X, x).relative(Axis.Z, z);
                if (level.getBlockState(cur).getBlock() instanceof CleatBlock cleat) {
                    cleat.validateMultiblock(level, cur, level.getBlockState(cur));
                }

                if (level.getBlockState(cur).getBlock() instanceof OarlockBlock oarlock) {
                    oarlock.validateMultiblock(level, cur, level.getBlockState(cur));
                }
            }
        }
    }

    public ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader blockGetter, BlockPos blockPos, BlockState blockState) {
        return FrameBlocks.get("watercraft_frame_angled").getCloneItemStack(blockGetter, blockPos, blockState);
    }

    @Override
    public IntegerProperty getProcessingProperty() {
        return FRAME_PROCESSED;
    }

    @Override
    public int getProcessingLimit() {
        return 3;
    }

    @Override
    public BoatMaterial getBoatMaterial() {
        return this.boatMaterial;
    }
}
