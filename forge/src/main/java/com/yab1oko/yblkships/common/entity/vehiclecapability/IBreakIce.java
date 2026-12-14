package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public interface IBreakIce {
    default void tickBreakIce() {
        if (this.breaksIce()) {
            if (((AbstractVehicle)this).isFunctional()) {
                MutableBlockPos blockPos = ((Entity)this).blockPosition().mutable();
                int sizeTemp = (int)Math.ceil(((Entity)this).getBoundingBox().getXsize());
                if (sizeTemp % 2 != 0) {
                    sizeTemp++;
                }

                int size = sizeTemp / 2;
                blockPos.move(-size, 0, -size);
                boolean flag = false;

                for (int x = -size; x <= size; x++) {
                    for (int z = -size; z <= size; z++) {
                        for (int y = 0; y < 2; y++) {
                            BlockState blockState = ((Entity)this).level().getBlockState(blockPos);
                            if (blockState.is(Blocks.ICE)) {
                                flag = true;
                                ((Entity)this).level().destroyBlock(blockPos, false);
                                ((Entity)this).level().setBlock(blockPos, Blocks.WATER.defaultBlockState(), 2);
                            }

                            blockPos.setY(blockPos.getY() - 1);
                        }

                        blockPos.setY(blockPos.getY() + 2);
                        blockPos.setZ(blockPos.getZ() + 1);
                    }

                    blockPos.setZ(blockPos.getZ() - (1 + size * 2));
                    blockPos.setX(blockPos.getX() + 1);
                }

                if (flag) {
                    ((Entity)this).setDeltaMovement(((Entity)this).getDeltaMovement().multiply(0.7, 1.0, 0.7));
                }
            }
        }
    }

    boolean breaksIce();
}
