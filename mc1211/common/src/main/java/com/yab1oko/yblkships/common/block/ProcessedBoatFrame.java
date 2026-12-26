package com.yab1oko.yblkships.common.block;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

public interface ProcessedBoatFrame extends BoatFrame {
    int MAX_PROCESSING = 3;
    IntegerProperty FRAME_PROCESSED = IntegerProperty.create("frame_processed", 0, MAX_PROCESSING);

    static boolean isFullyProcessed(BlockState state) {
        return !(state.getBlock() instanceof ProcessedBoatFrame frame)
            || state.getValue(frame.getProcessingProperty()) == frame.getProcessingLimit();
    }

    default IntegerProperty getProcessingProperty() {
        return FRAME_PROCESSED;
    }

    default int getProcessingLimit() {
        return MAX_PROCESSING;
    }
}
