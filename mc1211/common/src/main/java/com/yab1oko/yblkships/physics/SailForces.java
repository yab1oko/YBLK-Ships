package com.yab1oko.yblkships.physics;

import net.minecraft.world.phys.Vec3;

public final class SailForces {
    public static Vec3 limit(Vec3 velocity) {
        return limit(velocity, 12);
    }

    public static Vec3 limit(Vec3 velocity, double blocksPerSecond) {
        double speed = velocity.horizontalDistance();
        double maximum = blocksPerSecond / 20;
        return speed > maximum ? velocity.multiply(maximum/speed, 1, maximum/speed) : velocity;
    }

    private SailForces() {
    }

    public static Vec3 thrust(float heading, float windAngle, float speed, Vec3 motion, float boom, boolean mainsail, boolean jibsail) {
        double yaw = Math.toRadians(heading);
        Vec3 forward = new Vec3(-Math.sin(yaw), 0.0, Math.cos(yaw));
        double windYaw = Math.toRadians(windAngle);
        Vec3 wind = new Vec3(-Math.sin(windYaw), 0.0, Math.cos(windYaw)).scale(speed);
        if (!mainsail && !jibsail) {
            return Vec3.ZERO;
        } else {
            Vec3 velocity = motion.multiply(1.0, 0.0, 1.0);
            Vec3 apparent = wind.subtract(velocity);
            double incidence = Math.toRadians(boom);
            Vec3 main = mainsail ? sailPressure(apparent, forward, incidence, 0.26) : Vec3.ZERO;
            double tack = Math.signum(forward.cross(apparent).y);
            Vec3 jib = jibsail ? sailPressure(apparent, forward, tack * Math.toRadians(20.0), 0.11) : Vec3.ZERO;
            Vec3 force = main.add(jib);
            double windDrive = force.dot(forward);
            double cruise = (mainsail ? 0.29 : 0.0) + (jibsail ? 0.105 : 0.0);
            double assist = Math.max(0.0, cruise - velocity.dot(forward)) * 0.12;
            Vec3 axial = forward.scale(Math.max(windDrive, assist));
            Vec3 drive = axial.add(force.subtract(forward.scale(windDrive)).scale(0.12));
            double length = drive.length();
            double following = Math.max(0, forward.dot(wind));
            double boost = Math.min(.037, following * .054) * (mainsail ? 1 : .35);
            return drive.scale(.77 * (length > 0.09 ? 0.09 / length : 1.0)).add(forward.scale(boost));
        }
    }

    private static Vec3 sailPressure(Vec3 wind, Vec3 forward, double trim, double area) {
        Vec3 normal = forward.yRot((float)(-trim + (Math.PI / 2)));
        double across = wind.dot(normal);
        Vec3 pressure = normal.scale(across * Math.abs(across));
        return pressure.add(wind.scale(0.18 * wind.length())).scale(area);
    }
}
