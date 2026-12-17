package com.yab1oko.yblkships.events.config;

import java.util.function.Function;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.fml.ModLoadingContext;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig.Type;
import org.apache.commons.lang3.tuple.Pair;

public final class YblkShipsConfig {
    public static final ServerConfig SERVER = register(Type.SERVER, ServerConfig::new);
    public static final ClientConfig CLIENT = register(Type.CLIENT, ClientConfig::new);

    public static void init() {
    }

    private static <C> C register(Type type, Function<Builder, C> factory) {
        Pair<C, ModConfigSpec> specPair = new Builder().configure(factory);
        ModLoadingContext.get().getActiveContainer().registerConfig(type, (IConfigSpec)specPair.getRight());
        return (C)specPair.getLeft();
    }
}
