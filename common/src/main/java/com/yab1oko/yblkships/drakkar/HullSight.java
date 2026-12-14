package com.yab1oko.yblkships.drakkar;

import com.google.gson.Gson;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Two-sided occlusion from the same structural quads on both logical sides. */
public final class HullSight {
    private record Mesh(String part, String texture, float[] vertices) {}
    private record Triangle(Vec3 a, Vec3 u, Vec3 v, Vec3 normal, AABB bounds, boolean door) {
        static Triangle of(Vec3 a, Vec3 b, Vec3 c, boolean door) {
            Vec3 u = b.subtract(a), v = c.subtract(a);
            return new Triangle(a,u,v,u.cross(v),new AABB(a,b).minmax(new AABB(a,c)).inflate(.00001),door);
        }

        double distanceFraction(Vec3 from, Vec3 ray, AABB segment) {
            if (!bounds.intersects(segment)) return Double.POSITIVE_INFINITY;
            double dot = normal.dot(ray);
            if (Math.abs(dot) < 1e-10) return Double.POSITIVE_INFINITY;
            Vec3 origin = from.subtract(a);
            double t = -normal.dot(origin)/dot;
            if (t <= .001 || t >= 1) return Double.POSITIVE_INFINITY;
            Vec3 cross = ray.cross(origin);
            double x = cross.dot(v)/dot, y = -cross.dot(u)/dot;
            return x >= -1e-6 && y >= -1e-6 && x+y <= 1.000001 ? t : Double.POSITIVE_INFINITY;
        }
    }

    private static final Map<String,List<Triangle>> CACHE = new ConcurrentHashMap<>();
    private static List<Triangle> load(String name) {
        var result = new ArrayList<Triangle>();
        double scale = name.equals("drakkar") ? .09375 : .0625;
        double horizontal = name.equals("sailing_sloop") || name.equals("rowing_dinghy") ? -scale : scale;
        double lift = switch(name) {
            case "drakkar" -> .32;
            case "coaster" -> 1.05;
            case "fishing_launch" -> .54;
            default -> 0;
        };
        try (var reader = new InputStreamReader(HullSight.class.getResourceAsStream(
                "/assets/yblk_ships/geometry/" + name + ".json"), StandardCharsets.UTF_8)) {
            for (Mesh mesh : new Gson().fromJson(reader, Mesh[].class)) {
                if (!switch (mesh.part) {
                    case "fixed","lining","outer_hull","cabin_lining","cabin_window","window_frame","clear_pane",
                         "door","cabin_floor","cabin_trim","paintable_hull","launch_deck","floor","hull","hold" -> true;
                    default -> false;
                }) continue;
                if (mesh.texture.endsWith("/3.png") || name.equals("sailing_sloop") && mesh.texture.endsWith("/6.png")) continue;
                float[] v = mesh.vertices;
                for (int i=0; i<v.length; i+=20) {
                    Vec3[] p = new Vec3[4];
                    for (int k=0;k<4;k++) {
                        int n = i+5*k;
                        p[k] = new Vec3(v[n]*horizontal,v[n+1]*scale+lift,v[n+2]*horizontal);
                    }
                    boolean door = mesh.part.equals("door");
                    result.add(Triangle.of(p[0],p[1],p[2],door));
                    result.add(Triangle.of(p[0],p[2],p[3],door));
                }
            }
        } catch (java.io.IOException e) {
            throw new IllegalStateException(name,e);
        }
        return result;
    }

    private static String model(Entity ship) {
        return ship instanceof Brig b ? (b.raider() ? "raider_brig" : "brig")
            : ship instanceof Coaster ? "coaster" : ship instanceof Drakkar ? "drakkar"
            : ship instanceof FishingLaunch ? "fishing_launch"
            : ship instanceof YblkRowboat y ? (y.sloop() ? "sailing_sloop" : "rowing_dinghy") : null;
    }

    public record Surface(Vec3 point, Vec3 normal) {}

    /** Keep only nearby triangles for repeated decal samples. */
    public static final class Patch {
        private final Vec3 origin;
        private final float angle;
        private final List<Triangle> faces = new ArrayList<>();

        public Patch(Entity ship, Vec3 center, double radius) {
            origin = ship.position();
            angle = (float)Math.toRadians(ship.getYRot());
            Vec3 local = center.subtract(origin).yRot(angle);
            AABB area = new AABB(local,local).inflate(radius);
            boolean open = ship instanceof Brig b && b.doorOpen() || ship instanceof Coaster c && c.doorOpen();
            String name = model(ship);
            if (name != null) for (Triangle face : CACHE.computeIfAbsent(name,HullSight::load)) {
                if ((!open || !face.door) && face.bounds.intersects(area)) faces.add(face);
            }
        }

        public Surface trace(Vec3 start, Vec3 end) {
            Vec3 from = start.subtract(origin).yRot(angle);
            Vec3 ray = end.subtract(start).yRot(angle);
            AABB segment = new AABB(from,from.add(ray)).inflate(.0001);
            double best = 1;
            Vec3 normal = null;
            for (Triangle face : faces) {
                double t = face.distanceFraction(from,ray,segment);
                if (t < best) {
                    best = t;
                    normal = face.normal;
                }
            }
            if (normal == null) return null;
            if (normal.dot(ray)>0) normal = normal.scale(-1);
            return new Surface(start.lerp(end,best),normal.normalize().yRot(-angle));
        }
    }

    public static boolean clear(Entity ship, Vec3 eye, Vec3 target, boolean doorTarget) {
        String name = model(ship);
        if (name == null) return true;
        float angle = (float)Math.toRadians(ship.getYRot());
        Vec3 from = eye.subtract(ship.position()).yRot(angle);
        Vec3 ray = target.subtract(eye).yRot(angle);
        double length = ray.length();
        if (length < .08) return true;
        ray = ray.scale(1-.055/length);
        AABB segment = new AABB(from,from.add(ray)).inflate(.0001);
        boolean open = ship instanceof Brig b && b.doorOpen() || ship instanceof Coaster c && c.doorOpen();
        for (Triangle face : CACHE.computeIfAbsent(name,HullSight::load)) {
            if (face.door && (doorTarget || open)) continue;
            if (face.distanceFraction(from,ray,segment)<1) return false;
        }
        if (open && !doorTarget) {
            AABB panel = ship instanceof Brig ? new AABB(1.74,1.75,-6.29,1.9,4.12,-5.15)
                : new AABB(1.31,2.43,-2.88,1.5,4.8,-1.63);
            if (panel.clip(from,from.add(ray)).isPresent()) return false;
        }
        return true;
    }
}
