package com.yab1oko.yblkships.common.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public interface ProcessedBoatFrame extends BoatFrame {
    static boolean isFullyProcessed(BlockState blockState) {
        return blockState.getBlock() instanceof ProcessedBoatFrame frame
            ? (Integer)blockState.getValue(frame.getProcessingProperty()) == frame.getProcessingLimit()
            : true;
    }

    IntegerProperty getProcessingProperty();

    int getProcessingLimit();
}
