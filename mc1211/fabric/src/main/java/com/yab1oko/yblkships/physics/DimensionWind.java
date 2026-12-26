package com.yab1oko.yblkships.physics;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.saveddata.SavedData;

public final class DimensionWind extends SavedData {
    private static final WindField CALM = new WindField(0.0F, 0.0F);
    private static final Map<Level, DimensionWind.Transition> CLIENT = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<Level, Integer> CLIENT_FLAGS = Collections.synchronizedMap(new WeakHashMap<>());
    private final long seed;
    private WindField sample = CALM;
    private long sampledAt = Long.MIN_VALUE;

    public static int flags() {
        SailingOptions options = SailingOptions.current();
        return (options.biomeWind() ? 1 : 0) | (options.heightWind() ? 2 : 0);
    }

    public static WindField sample(Level level, BlockPos pos) {
        WindField field = sample(level);
        int flags = level.isClientSide ? CLIENT_FLAGS.getOrDefault(level, 0) : flags();
        float scale = 1.0F;
        if ((flags & 1) != 0) {
            Holder<Biome> biome = level.getBiome(pos);
            if (biome.is(BiomeTags.IS_OCEAN)) {
                scale *= 1.2F;
            } else if (biome.is(BiomeTags.IS_FOREST)) {
                scale *= 0.8F;
            }
        }

        if ((flags & 2) != 0) {
            scale *= Mth.clamp(1.0F + (pos.getY() - level.getSeaLevel()) * 0.003F, 0.8F, 1.4F);
        }

        return new WindField(field.speed() * scale, field.yaw());
    }

    private DimensionWind(long seed) {
        this.seed = seed;
    }

    public CompoundTag save(CompoundTag compoundTag, net.minecraft.core.HolderLookup.Provider registries) {
        compoundTag.putLong("seed", this.seed);
        return compoundTag;
    }

    public static WindField sample(Level level) {
        if (level instanceof ServerLevel server) {
            if (server.dimension() != Level.OVERWORLD) {
                return CALM;
            } else {
                DimensionWind state = (DimensionWind)server.getDataStorage().computeIfAbsent(new SavedData.Factory<>(() -> {
                    DimensionWind wind = new DimensionWind(server.getSeed());
                    wind.setDirty();
                    return wind;
                }, (tag,registry)->new DimensionWind(tag.getLong("seed")),null), "yblk_ships_wind");
                long tick = server.getGameTime();
                if (tick != state.sampledAt) {
                    state.sample = LivingWind.sample(server, WindField.at(state.seed, tick, server.getRainLevel(1.0F), server.getThunderLevel(1.0F)));
                    state.sampledAt = tick;
                }

                return state.sample;
            }
        } else {
            DimensionWind.Transition blend = CLIENT.get(level);
            if (blend == null) {
                return CALM;
            } else {
                float amount = Mth.clamp((float)(level.getGameTime() - blend.tick) / blend.interval, 0.0F, 1.0F);
                return new WindField(Mth.lerp(amount, blend.from.speed(), blend.to.speed()), Mth.rotLerp(amount, blend.from.yaw(), blend.to.yaw()));
            }
        }
    }

    public static void receive(Level level, WindField sample, int flags, int interval) {
        CLIENT_FLAGS.put(level, flags);
        CLIENT.put(level, new DimensionWind.Transition(CLIENT.containsKey(level) ? sample(level) : sample, sample, level.getGameTime(), Math.max(1, interval)));
    }

    private record Transition(WindField from, WindField to, long tick, int interval) {
    }
}
