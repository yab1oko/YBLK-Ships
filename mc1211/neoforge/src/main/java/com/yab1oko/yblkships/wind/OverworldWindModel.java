package com.yab1oko.yblkships.wind;

import com.yab1oko.yblkships.physics.WindField;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

public final class OverworldWindModel implements WindModel {
    private final Level level;

    public OverworldWindModel(Level level) {
        this.level = level;
    }

    @Override
    public Wind getWind(BlockPos position) {
        if (this.level instanceof ServerLevel server) {
            WindField var4 = WindField.at(server.getSeed(), server.getGameTime(), server.getRainLevel(1.0F), server.getThunderLevel(1.0F));
            return new Wind(var4.speed(), var4.yaw());
        } else {
            return Wind.ZERO;
        }
    }
}
