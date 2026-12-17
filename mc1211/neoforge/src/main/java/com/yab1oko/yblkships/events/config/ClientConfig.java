package com.yab1oko.yblkships.events.config;

import java.util.function.Function;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;
import net.neoforged.neoforge.common.ModConfigSpec.Builder;
import net.neoforged.neoforge.common.ModConfigSpec.EnumValue;

public final class ClientConfig {
    public final BooleanValue authenticRowerCamera;
    public EnumValue<ClientConfig.RudderSchemes> rudderControlScheme;

    ClientConfig(Builder innerBuilder) {
        Function<String, Builder> builder = name -> innerBuilder.translation("yblk_ships.config.client." + name);
        this.authenticRowerCamera = innerBuilder.comment("Look toward the stern in first person while rowing.").define("authenticRowerCamera", false);
        this.rudderControlScheme = builder.apply("tillerControlScheme")
            .comment("Change how the rudder behaves on boats that have them")
            .defineEnum("tillerControlScheme", ClientConfig.RudderSchemes.RETURN_TO_CENTER, ClientConfig.RudderSchemes.values());
    }

    public static enum RudderSchemes {
        RETURN_TO_CENTER,
        STAY_IN_PLACE;
    }
}
