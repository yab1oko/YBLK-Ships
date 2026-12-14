package com.yab1oko.yblkships.events.config;

import java.util.function.Function;
import net.minecraftforge.common.ForgeConfigSpec.BooleanValue;
import net.minecraftforge.common.ForgeConfigSpec.Builder;
import net.minecraftforge.common.ForgeConfigSpec.EnumValue;

public final class ServerConfig {
    public final EnumValue<ClientConfig.RudderSchemes> rudderScheme;
    public BooleanValue windAffectsBoatsWithNoAnchor;

    ServerConfig(Builder innerBuilder) {
        Function<String, Builder> builder = name -> innerBuilder.translation("yblk_ships.config.server." + name);
        this.rudderScheme = innerBuilder.defineEnum("rudderControlScheme", ClientConfig.RudderSchemes.RETURN_TO_CENTER);
        this.windAffectsBoatsWithNoAnchor = builder.apply("windAffectsBoatsWithNoAnchor")
            .comment("When true, boats with no anchor will drift in the wind")
            .define("windAffectsBoatsWithNoAnchor", false);
    }
}
