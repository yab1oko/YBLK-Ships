package com.yab1oko.yblkships.common.block;

import com.yab1oko.yblkships.util.BoatMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public interface BoatFrame {
    @Nullable
    static BoatMaterial fromBlockstate(BlockState blockState) {
        return blockState.getBlock() instanceof BoatFrame boatFrame ? boatFrame.getBoatMaterial() : null;
    }

    BoatMaterial getBoatMaterial();

    default BlockState inheritFrameProperties(BlockState blockState) {
        return ((Block)this).withPropertiesOf(blockState);
    }
}
