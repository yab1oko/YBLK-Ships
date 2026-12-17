package com.yab1oko.yblkships.physics;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HullCollision {
    private HullCollision() {
    }

    public static double safeFraction(Entity ship, HullCollision.Hull hull, Vec3 motion, float yawChange) {
        double travel = motion.horizontalDistance() + Math.abs(Math.toRadians(yawChange)) * hull.halfLength;
        return travel < 1.0E-7 ? 1.0 : clip(ship, hull, motion, yawChange, Mth.ceil(travel / 0.2));
    }

    public static double moveFraction(Entity ship, Hull hull, Vec3 motion, float yawChange) {
        return moveFraction(ship,hull,motion,yawChange,null);
    }

    private static final class Contact { Vec3 normal; }

    /** Keep the tangential component of a glancing hit, then sweep the adjusted path
     * again so sliding off one hull cannot carry the boat into a block or a third hull. */
    public static Vec3 slide(Entity ship, Hull hull, Vec3 motion) {
        if (motion.horizontalDistanceSqr() < 1E-14) return motion;
        Contact contact = new Contact();
        double fraction = moveFraction(ship, hull, motion, 0, contact);
        if (fraction == 1) return motion;
        Vec3 clipped = motion.multiply(fraction,1,fraction);
        Vec3 normal = contact.normal;
        if (normal == null) return clipped;
        double into = motion.dot(normal);
        if (into <= 0) return clipped;
        Vec3 tangent = motion.subtract(normal.scale(into));
        Vec3 candidate = clipped.add(tangent.multiply(1-fraction,0,1-fraction));
        double safe = safeFraction(ship,hull,candidate,0);
        Vec3 result = candidate.multiply(safe,1,safe);
        return result.horizontalDistanceSqr() > clipped.horizontalDistanceSqr() ? result : clipped;
    }

    private static double moveFraction(Entity ship, Hull hull, Vec3 motion, float yawChange, Contact contact) {
        if (!ship.level().isClientSide || ship.isControlledByLocalInstance()) {
            boolean plated = ship instanceof com.yab1oko.yblkships.drakkar.HullEquipment gear && gear.ironBow();
            if (plated && (yawChange != 0 || motion.horizontalDistanceSqr() > 1E-10)) {
                // Use the same intermediate poses as clip(), including a turn in place.
                int samples = Mth.ceil((motion.horizontalDistance() + Math.abs(Math.toRadians(yawChange))*hull.halfLength)/.2);
                for (int step=1;step<=samples;step++) {
                    double t=(double)step/samples;
                    breakSurfaceIce(ship.level(),ship,hull,motion.scale(t),yawChange*t);
                }
            } else if (!plated && motion.horizontalDistanceSqr()>1E-8) {
                breakSurfaceIce(ship.level(),ship,hull,motion,0);
            }
        }
        double fraction = contact == null ? safeFraction(ship,hull,motion,yawChange)
            : clip(ship,hull,motion,0,Mth.ceil(motion.horizontalDistance()/.2),contact);
        com.yab1oko.yblkships.drakkar.HullEquipment.strike(ship,hull,motion.scale(fraction));
        return fraction;
    }

    private static void breakSurfaceIce(Level level, Entity ship, Hull hull, Vec3 motion, double turn) {
        boolean plated=ship instanceof com.yab1oko.yblkships.drakkar.HullEquipment gear && gear.ironBow();
        boolean light = !plated && (hull == Hull.ROWBOAT || ship instanceof com.yab1oko.yblkships.drakkar.FishingLaunch);
        // Only a sustained run can chip one block. Never predict a random break on the client.
        if (light && (level.isClientSide || motion.horizontalDistance() < .13 || ship.tickCount % 10 != 0)) return;
        double yaw = Math.toRadians(ship.getYRot()+turn);
        Vec3 end = ship.position().add(motion);
        double width = Math.abs(Math.cos(yaw))*hull.halfWidth + Math.abs(Math.sin(yaw))*hull.halfLength;
        double length = Math.abs(Math.cos(yaw))*hull.halfLength + Math.abs(Math.sin(yaw))*hull.halfWidth;
        int y = Mth.floor(end.y - .15);
        for (var pos : net.minecraft.core.BlockPos.betweenClosed(Mth.floor(end.x-width), y, Mth.floor(end.z-length),
                Mth.floor(end.x+width), Mth.floor(end.y+(plated?hull.height:.25)), Mth.floor(end.z+length))) {
            var state = level.getBlockState(pos);
            if ((state.is(net.minecraft.world.level.block.Blocks.ICE) || state.is(net.minecraft.world.level.block.Blocks.FROSTED_ICE)
                    || plated && state.is(net.minecraft.tags.BlockTags.ICE))
                && hullDepth(end, yaw, hull, Vec3.atCenterOf(pos), 0, .5, .5) > 0) {
                if (level.isClientSide) {
                    level.removeBlock(pos, false);
                } else {
                    if (light && level.random.nextInt(8) != 0) return;
                    if (!level.destroyBlock(pos, false, ship)) continue;
                    if (level.getFluidState(pos.below()).is(net.minecraft.tags.FluidTags.WATER))
                        level.setBlockAndUpdate(pos, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
                    if (light) return;
                }
            }
        }
    }

    public static boolean fitsAtCurrentPose(Entity ship, HullCollision.Hull hull) {
        return clip(ship, hull, Vec3.ZERO, 0.0F, 1) == 1.0;
    }

    private static double clip(Entity ship, HullCollision.Hull hull, Vec3 motion, float yawChange, int steps) {
        return clip(ship,hull,motion,yawChange,steps,null);
    }

    private static double clip(Entity ship, Hull hull, Vec3 motion, float yawChange, int steps, Contact contact) {
        double radius = Math.hypot(hull.halfWidth, hull.halfLength);
        AABB broad = new AABB(
                ship.getX() - radius, ship.getY() + 0.05, ship.getZ() - radius, ship.getX() + radius, ship.getY() + hull.height, ship.getZ() + radius
            )
            .expandTowards(motion);
        Level level = ship.level();
        ArrayList<AABB> blocks = new ArrayList<>();

        for (VoxelShape shape : level.getBlockCollisions(ship, broad)) {
            blocks.addAll(shape.toAabbs());
        }

        List<Entity> vessels = level.getEntities(ship, broad.inflate(11.0), e -> e instanceof HullCollision.Vessel && e.isAlive());
        if (blocks.isEmpty() && vessels.isEmpty()) {
            return 1.0;
        } else {
            Predicate<Double> blocked = fraction -> {
                Vec3 center = ship.position().add(motion.scale(fraction));
                double yaw = Math.toRadians(ship.getYRot() + yawChange * fraction);

                for (AABB block : blocks) {
                    if (!(block.maxY <= center.y + 0.05)
                        && !(block.minY >= center.y + hull.height)
                        && blocksMotion(ship, center, yaw, hull, block.getCenter(), 0.0, block.getXsize() / 2.0, block.getZsize() / 2.0)) {
                        if (contact != null) contact.normal = null;
                        return true;
                    }
                }

                for (Entity other : vessels) {
                    HullCollision.Hull otherHull = ((HullCollision.Vessel)other).hull();
                    if (!(other.getY() + otherHull.height <= center.y)
                        && !(other.getY() >= center.y + hull.height)
                        && blocksVessel(ship, center, yaw, hull, other, otherHull, motion == Vec3.ZERO && yawChange == 0, contact)) {
                        return true;
                    }
                }

                return false;
            };

            for (int i = 1; i <= steps; i++) {
                if (blocked.test((double)i / steps)) {
                    double low=(double)(i-1)/steps, high=(double)i/steps;
                    for (int n=0; n<7; n++) {
                        double mid=(low+high)*.5;
                        if (blocked.test(mid)) high=mid;
                        else low=mid;
                    }
                    return low;
                }
            }

            return 1.0;
        }
    }

    private static boolean blocksVessel(Entity ship, Vec3 center, double yaw, Hull hull, Entity other, Hull target, boolean placement, Contact contact) {
        double heading = Math.toRadians(other.getYRot());
        if (penetration(center,yaw,hull.halfWidth,hull.halfLength,other.position(),heading,target.halfWidth,target.halfLength)<=0) return false;
        Vec3[] fixed = outline(other.position(),heading,target);
        double next = overlap(outline(center,yaw,hull),fixed);
        if (next <= 1e-7) return false;
        if (!placement && next <= overlap(outline(ship.position(),Math.toRadians(ship.getYRot()),hull),fixed)+1e-8) return false;
        if (contact != null) overlap(outline(center,yaw,hull),fixed,contact);
        return true;
    }

    private static Vec3[] outline(Vec3 p, double yaw, Hull h) {
        double w=h.halfWidth, l=h.halfLength, c=Math.cos(yaw), s=Math.sin(yaw);
        Vec3[] points=new Vec3[8];
        for (int i=0;i<8;i++) {
            int k=i<4?i:7-i;
            double x=(i<4?w:-w)*(k==0?.52:k==3?.24:1);
            double z=l*switch(k) {case 0 -> -1; case 1 -> -.66; case 2 -> .50; default -> 1;};
            points[i]=p.add(x*c-z*s,0,x*s+z*c);
        }
        return points;
    }

    // Test every outward face of both tapered hulls. Contact allows sliding along the face.
    private static double overlap(Vec3[] a, Vec3[] b) {
        return overlap(a,b,null);
    }

    private static double overlap(Vec3[] a, Vec3[] b, Contact contact) {
        double depth=Double.POSITIVE_INFINITY;
        for (int pass=0;pass<2;pass++) {
            for (int i=0;i<8;i++) {
                Vec3 start=a[i], end=a[(i+1)%8];
                double nx=end.z-start.z, nz=start.x-end.x, gap=Double.NEGATIVE_INFINITY;
                for (Vec3 v:b) gap=Math.max(gap,(start.x-v.x)*nx+(start.z-v.z)*nz);
                if (gap<=0) return 0;
                double length = Math.hypot(nx,nz);
                if (gap/length < depth) {
                    depth = gap/length;
                    if (contact != null) {
                        double scale = (pass == 0 ? 1 : -1)/length;
                        contact.normal = new Vec3(nx*scale,0,nz*scale);
                    }
                }
            }
            Vec3[] tmp=a; a=b; b=tmp;
        }
        return depth;
    }

    private static boolean blocksMotion(Entity ship, Vec3 center, double yaw, HullCollision.Hull hull, Vec3 obstacle, double otherYaw, double w, double l) {
        double next = hullDepth(center, yaw, hull, obstacle, otherYaw, w, l);
        if (next <= 0.0) {
            return false;
        } else {
            double initial = hullDepth(ship.position(), Math.toRadians(ship.getYRot()), hull, obstacle, otherYaw, w, l);
            return next >= initial - 1.0E-8;
        }
    }

    // Add the four sloping sides of the bow and stern to the separating-axis test.
    private static double hullDepth(Vec3 center, double yaw, Hull hull, Vec3 obstacle, double otherYaw, double w, double l) {
        double depth = penetration(center,yaw,hull.halfWidth,hull.halfLength,obstacle,otherYaw,w,l);
        if (depth <= 0) return depth;
        Vec3 local = obstacle.subtract(center).yRot((float)yaw);
        double c = Math.cos(otherYaw-yaw), s = Math.sin(otherYaw-yaw);
        for (int end = -1; end <= 1; end += 2) {
            double run = hull.halfLength * (end > 0 ? .50 : .34);
            double taper = hull.halfWidth * (end > 0 ? .76 : .48) / run;
            for (int side = -1; side <= 1; side += 2) {
                double radius = w*Math.abs(side*c + end*taper*s) + l*Math.abs(end*taper*c - side*s);
                double separation = hull.halfWidth + taper*(hull.halfLength-run-end*local.z) + radius - side*local.x;
                depth = Math.min(depth, separation / Math.sqrt(1+taper*taper));
            }
        }
        return depth;
    }

    private static double penetration(Vec3 a, double angleA, double wA, double lA, Vec3 b, double angleB, double wB, double lB) {
        double dx = b.x - a.x;
        double dz = b.z - a.z;
        double c = Math.abs(Math.cos(angleA - angleB));
        double s = Math.abs(Math.sin(angleA - angleB));
        double sideA = wA + wB * c + lB * s - Math.abs(dx * Math.cos(angleA) + dz * Math.sin(angleA));
        double bowA = lA + wB * s + lB * c - Math.abs(-dx * Math.sin(angleA) + dz * Math.cos(angleA));
        double sideB = wB + wA * c + lA * s - Math.abs(dx * Math.cos(angleB) + dz * Math.sin(angleB));
        double bowB = lB + wA * s + lA * c - Math.abs(-dx * Math.sin(angleB) + dz * Math.cos(angleB));
        return Math.min(Math.min(sideA, bowA), Math.min(sideB, bowB));
    }

    public record Hull(double halfWidth, double halfLength, double height) {
        public static final HullCollision.Hull ROWBOAT = new HullCollision.Hull(0.92, 2.1, 0.55);
        public static final HullCollision.Hull SLOOP = new HullCollision.Hull(1.45, 4.5, 0.7);
    }

    public interface Vessel {
        HullCollision.Hull hull();
    }
}
