package com.yab1oko.yblkships.physics;

import net.minecraft.util.Mth;

public record WindField(float speed, float yaw) {
    private static double sample(long seed, long point) {
        long bits = seed + point * -7046029254386353131L;
        bits = (bits ^ bits >>> 30) * -4658895280553007687L;
        bits = (bits ^ bits >>> 27) * -7723592293110705685L;
        return ((bits ^ bits >>> 31) >>> 11) * 1.110223E-16F;
    }

    private static double noise(long seed, long ticks, int period) {
        long point = Math.floorDiv(ticks, period);
        double t = (double)Math.floorMod(ticks, period) / period;
        return Mth.lerp(t * t * (3.0 - 2.0 * t), sample(seed, point), sample(seed, point + 1L));
    }

    public static WindField at(long seed, long ticks, float rain, float thunder) {
        float yaw = Mth.wrapDegrees((float)(360.0 * sample(seed, 0L) + 150.0 * noise(~seed, ticks, 12000) + 20.0 * noise(seed, ticks, 2400)));
        float speed = (float)(0.25 + 0.4 * (SailingOptions.current().gusts() ? noise(seed, ticks, 1600) : 0.5) + 0.25 * rain + 0.2 * thunder);
        return new WindField(speed * SailingOptions.current().windMultiplier(), yaw);
    }
}
