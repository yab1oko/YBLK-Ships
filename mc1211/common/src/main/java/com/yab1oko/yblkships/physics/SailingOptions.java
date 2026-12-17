package com.yab1oko.yblkships.physics;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.minecraft.util.Mth;
import org.slf4j.LoggerFactory;

public record SailingOptions(
    float windMultiplier,
    boolean gusts,
    boolean biomeWind,
    boolean heightWind,
    int windSyncTicks,
    float noGoDegrees,
    boolean autoTrim,
    boolean weatherHelm,
    boolean keepRudder,
    boolean windAffectsBoatsWithNoAnchor
) {
    private static SailingOptions current = new SailingOptions(1.0F, true, false, false, 60, 40.0F, false, true, false, false);

    public static SailingOptions current() {
        return current;
    }

    public static void load(Path configDir) {
        Path file = configDir.resolve("yblk_ships-sailing.properties");
        Properties values = new Properties();

        try {
            Files.createDirectories(configDir);
            if (Files.notExists(file)) {
                Files.writeString(
                    file,
                    "windMultiplier=1.0\ngusts=true\nbiomeWind=false\nheightWind=false\nwindSyncTicks=60\nnoGoDegrees=40\nautoTrim=false\nweatherHelm=true\nwindAffectsBoatsWithNoAnchor=false\nrudderControlScheme=RETURN_TO_CENTER\n"
                );
            }

            try (BufferedReader reader = Files.newBufferedReader(file)) {
                values.load(reader);
            }

            current = new SailingOptions(
                number(values, "windMultiplier", 1.0F, 0.0F, 8.0F),
                flag(values, "gusts", true),
                flag(values, "biomeWind", false),
                flag(values, "heightWind", false),
                (int)number(values, "windSyncTicks", 60.0F, 1.0F, 1200.0F),
                number(values, "noGoDegrees", 40.0F, 0.0F, 89.0F),
                flag(values, "autoTrim", false),
                flag(values, "weatherHelm", true),
                "STAY_IN_PLACE".equalsIgnoreCase(values.getProperty("rudderControlScheme")),
                flag(values, "windAffectsBoatsWithNoAnchor", false)
            );
        } catch (IllegalArgumentException | IOException var8) {
            LoggerFactory.getLogger("YBLK Ships").warn("Could not read sailing options from {}", file, var8);
        }
    }

    private static float number(Properties p, String key, float fallback, float low, float high) {
        try {
            float value = Float.parseFloat(p.getProperty(key, Float.toString(fallback)));
            return Float.isFinite(value) ? Mth.clamp(value, low, high) : fallback;
        } catch (NumberFormatException var6) {
            return fallback;
        }
    }

    private static boolean flag(Properties values, String key, boolean fallback) {
        return Boolean.parseBoolean(values.getProperty(key, Boolean.toString(fallback)));
    }

    public float trim(float heading, float windYaw) {
        float angle = Mth.degreesDifference(heading, windYaw);
        return this.signedSheet(heading, windYaw, Mth.clamp((180.0F - Math.abs(angle)) * 0.5F, 0.0F, 45.0F));
    }

    public float signedSheet(float heading, float windYaw, float length) {
        return Math.copySign(length, -Mth.degreesDifference(heading, windYaw));
    }

    public float rudderTurn(float rudder, double speed) {
        return Mth.clamp(rudder * (float)Math.max(0.022, speed * 0.32), -1.65F, 1.65F);
    }

    public float helm(float heading, float windYaw, double speed) {
        return this.weatherHelm ? (float)(-Math.sin(Math.toRadians(windYaw - heading)) * Math.min(speed, 0.5) * 0.03) : 0.0F;
    }
}
