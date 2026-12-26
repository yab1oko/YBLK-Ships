package com.yab1oko.yblkships.physics;

import java.lang.reflect.Method;
import net.minecraft.server.level.ServerLevel;

/** Sample the dimension once per tick. The usual ship packet also serves unmodded wind clients. */
final class LivingWind {
    private record Api(Method get, Method x, Method z) {}
    private static volatile Api api = find();

    private static Api find() {
        try {
            var get = Class.forName("com.macatmovie.livingwind.api.WindApi").getMethod("get", ServerLevel.class);
            return new Api(get, get.getReturnType().getMethod("windX"), get.getReturnType().getMethod("windZ"));
        } catch (ClassNotFoundException absent) {
            return null;
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            com.mojang.logging.LogUtils.getLogger().warn("Unsupported Living Wind API", incompatible);
            return null;
        }
    }

    static WindField sample(ServerLevel sea, WindField fallback) {
        Api a = api;
        if (a == null) return fallback;
        try {
            Object state = a.get.invoke(null, sea);
            double x = ((Number)a.x.invoke(state)).doubleValue();
            double z = ((Number)a.z.invoke(state)).doubleValue();
            if (!Double.isFinite(x) || !Double.isFinite(z)) return fallback;
            float speed = (float)Math.min(1.5, Math.hypot(x, z)) * SailingOptions.current().windMultiplier();
            return new WindField(speed, speed == 0 ? 0 : (float)Math.toDegrees(Math.atan2(-x, z)));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
            api = null;
            com.mojang.logging.LogUtils.getLogger().warn("Using built-in ship wind", error);
            return fallback;
        }
    }
}
