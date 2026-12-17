package com.yab1oko.yblkships.physics;

import com.yab1oko.yblkships.drakkar.HullEquipment;
import com.yab1oko.yblkships.drakkar.HullSight;
import java.util.Optional;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class HullStrike {
    public record Hit(Entity hull, Vec3 point, Vec3 normal) {
    }

    private HullStrike() {
    }

    public static Entity hull(Entity entity) {
        if ((entity instanceof HullTarget || entity instanceof HullEquipment) && entity.isAlive()) {
            return entity;
        }

        Entity root = entity == null ? null : entity.getRootVehicle();
        return root instanceof HullTarget && root.isAlive() ? root : null;
    }

    public static Hit clip(Level level, Vec3 from, Vec3 to, Entity ignore) {
        if (level == null || from.distanceToSqr(to) < 1.0E-8) {
            return null;
        }

        Entity own = ignore == null ? null : ignore.getRootVehicle();
        Hit best = null;
        double bestDistance = Double.MAX_VALUE;

        for (Entity entity : level.getEntities(ignore, new AABB(from, to).inflate(11))) {
            Entity hull = hull(entity);
            if (hull == null || hull == own) {
                continue;
            }

            if (hull instanceof HullEquipment) {
                if (entity != hull) continue;
                var patch = new HullSight.Patch(hull,from.lerp(to,.5),from.distanceTo(to)*.5+.01);
                var contact = patch.trace(from,to);
                if (contact != null && contact.point().distanceToSqr(from)<bestDistance) {
                    bestDistance = contact.point().distanceToSqr(from);
                    best = new Hit(hull,contact.point(),contact.normal());
                }
                continue;
            }

            AABB box = entity == hull ? risen(hull.getBoundingBox()) : entity.getBoundingBox().inflate(0.3);
            Optional<Vec3> point = box.clip(from, to);
            if (point.isEmpty() && box.contains(from)) {
                point = Optional.of(from);
            }

            if (point.isPresent() && point.get().distanceToSqr(from) < bestDistance) {
                bestDistance = point.get().distanceToSqr(from);
                best = new Hit(hull, point.get(),from.subtract(to).normalize());
            }
        }

        return best;
    }

    private static AABB risen(AABB box) {
        return new AABB(box.minX - 0.8, box.minY - 0.3, box.minZ - 0.8, box.maxX + 0.8, box.maxY + 5.5, box.maxZ + 0.8);
    }
}
