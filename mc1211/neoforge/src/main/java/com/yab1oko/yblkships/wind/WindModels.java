package com.yab1oko.yblkships.wind;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

public final class WindModels {
    public static final WindModel NOOP = blockPos -> Wind.ZERO;
    private static final Map<ResourceKey<Level>, WindModel.WindModelFactory> WIND_MODELS = new HashMap<>();

    public static void register(ResourceKey<Level> dimension, WindModel.WindModelFactory windModelFactory) {
        WIND_MODELS.put(Objects.requireNonNull(dimension), Objects.requireNonNull(windModelFactory));
    }

    public static WindModel get(Level level) {
        WindModel.WindModelFactory windModel = WIND_MODELS.get(level.dimension());
        return windModel == null ? NOOP : windModel.create(level);
    }
}
