package com.yab1oko.yblkships.wind;

import com.yab1oko.yblkships.util.CommonHelper;
import javax.annotation.concurrent.Immutable;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec2;

@Immutable
public final class Wind {
    public static final Wind ZERO = fromComponents(0.0F, 0.0F);
    public final float speed;
    public final float angle;

    public Wind(float speed, float angle) {
        this.speed = speed;
        this.angle = angle;
    }

    public static Wind fromComponents(float x, float z) {
        float speed = Math.abs(Mth.sqrt(x * x + z * z));
        float angle = Mth.wrapDegrees((float)Math.round(CommonHelper.vec2ToWrappedDegrees(x / speed, z / speed)));
        return new Wind(speed, angle);
    }

    public static Wind fromVec(Vec2 vec2) {
        return fromComponents(vec2.x, vec2.y);
    }
}
