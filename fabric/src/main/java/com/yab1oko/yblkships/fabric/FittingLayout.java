package com.yab1oko.yblkships.fabric;

import net.minecraft.world.phys.Vec3;

final class FittingLayout {
    static final Vec3[] ROWBOAT = new Vec3[]{
        new Vec3(-0.375, 0.65, -0.95), new Vec3(0.375, 0.65, -0.95), new Vec3(-0.375, 0.65, -0.1), new Vec3(0.375, 0.65, -0.1)
    };
    static final Vec3[] SLOOP = new Vec3[]{
        new Vec3(-0.6, 1.05, -2.3),
        new Vec3(0.4075, 0.45, -0.6195),
        new Vec3(-0.4075, 0.45, -0.6195),
        new Vec3(0.4075, 0.45, 0.318),
        new Vec3(-0.4075, 0.45, 0.318),
        new Vec3(0.4075, 0.45, 1.2555),
        new Vec3(-0.4075, 0.45, 1.2555),
        new Vec3(1.4, 1.05, 0.3),
        new Vec3(1.33, 1.05, -0.5),
        new Vec3(1.26, 1.05, -1.3),
        new Vec3(-1.4, 1.05, 0.3),
        new Vec3(-1.33, 1.05, -0.5),
        new Vec3(-1.26, 1.05, -1.3)
    };
    static final Vec3[] EMPTY = new Vec3[0];
}
