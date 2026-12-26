package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.WreckChest;
import com.yab1oko.yblkships.physics.HullCollision;
import java.util.Random;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/** Local, tick-based water motion. One sample of each passing hull is shared by the whole wreck. */
final class DebrisDrift {
    final Fragment[] pieces;
    private int lastTick = -1;

    DebrisDrift(WreckChest field) {
        pieces = new Fragment[field.fragments()];
        Random random = new Random(field.getUUID().hashCode());
        double heading = random.nextDouble() * Math.PI * 2;
        double radius = 4.25 * Math.sqrt(pieces.length / 96.0);
        for (int i = 0; i < pieces.length; i++) {
            double angle = heading + i * 2.39996 + (random.nextDouble() - .5) * .19;
            double distance = radius * Math.sqrt((i + random.nextDouble()) / pieces.length);
            pieces[i] = new Fragment(angle, distance);
        }
    }

    static double spread(double age) { return 1 - .22 * Math.exp(-age / 8); }

    void update(WreckChest field, double age) {
        if (lastTick == field.tickCount) return;
        lastTick = field.tickCount;
        var actors = field.level().getEntities(field, field.getBoundingBox().inflate(18, 1, 18),
            WreckChest::displacesWater);
        double spread = spread(age);
        for (int i = 0; i < pieces.length; i++) {
            Fragment piece = pieces[i];
            piece.prevX = piece.x;
            piece.prevZ = piece.z;
            // Drag removes the impulse before a weak restoring force closes the wake.
            piece.vx = piece.vx * .79 - piece.x * .0014;
            piece.vz = piece.vz * .79 - piece.z * .0014;
            if (!actors.isEmpty()) {
                double angle = piece.angle(age, i);
                piece.localX = piece.x + Math.cos(angle) * piece.radius * spread;
                piece.localZ = piece.z + Math.sin(angle) * piece.radius * spread;
            }
        }
        for (Entity actor : actors) {
            double width = actor.getBbWidth() * .5, length = 1;
            boolean swimmer = actor instanceof Player;
            if (actor instanceof HullCollision.Vessel vessel) {
                width = vessel.hull().halfWidth();
                length = vessel.hull().halfLength();
            } else if (swimmer) {
                length = width;
            }
            double dx = actor.getX() - field.getX(), dz = actor.getZ() - field.getZ();
            // A swimmer displaces water radially, independent of where the camera looks.
            double yaw = swimmer ? 0 : Math.toRadians(actor.getYRot());
            double cos = Math.cos(yaw), sin = Math.sin(yaw);
            double reach = swimmer ? 1.05 : Math.min(3.2, 1.25 + .22 * length);
            for (Fragment piece : pieces) {
                double x = piece.localX - dx, z = piece.localZ - dz;
                double side = x * cos + z * sin, along = z * cos - x * sin;
                double gap = Math.abs(along) - length;
                if (gap >= reach || Math.abs(side) >= width + 1.1) continue;
                if (swimmer) {
                    double distance = Math.sqrt(x*x + z*z);
                    double force = .038 * smooth((width + reach - distance) / reach);
                    if (distance > .001) {
                        piece.vx += force * x / distance;
                        piece.vz += force * z / distance;
                    } else {
                        piece.vx += Math.copySign(force, piece.heading);
                    }
                } else {
                    // Start parting ahead of the bow and ease out along the sides and stern.
                    double force = (.043 + .014 * width) * smooth(1 - gap / reach)
                        * smooth((width + 1.1 - Math.abs(side)) / 1.15);
                    double push = Math.copySign(force, side);
                    piece.vx += cos * push;
                    piece.vz += sin * push;
                }
            }
        }
        for (Fragment piece : pieces) {
            double speedSq = piece.vx * piece.vx + piece.vz * piece.vz;
            if (speedSq > .04) {
                double cap = .2 / Math.sqrt(speedSq);
                piece.vx *= cap;
                piece.vz *= cap;
            }
            piece.x += piece.vx;
            piece.z += piece.vz;
        }
    }

    private static double smooth(double t) {
        t = Math.max(0, Math.min(1, t));
        return t * t * (3 - 2 * t);
    }

    static final class Fragment {
        final double heading, radius;
        double x, z, prevX, prevZ;
        private double vx, vz, localX, localZ;

        Fragment(double heading, double radius) {
            this.heading = heading;
            this.radius = radius;
        }

        double angle(double age, int i) {
            return heading + .045 * Math.sin(age * .012 + i);
        }
    }
}
