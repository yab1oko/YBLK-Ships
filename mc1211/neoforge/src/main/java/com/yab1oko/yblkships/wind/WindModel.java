package com.yab1oko.yblkships.wind;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

public interface WindModel {
    Wind getWind(BlockPos var1);

    @FunctionalInterface
    public interface WindModelFactory {
        WindModel create(Level var1);
    }
}
