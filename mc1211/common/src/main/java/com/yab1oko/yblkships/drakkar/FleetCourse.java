package com.yab1oko.yblkships.drakkar;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;

/** One distance-indexed wake per flagship, shared by every captain. No chunk tickets. */
final class FleetCourse {
    record Target(Vec3 position, Vec3 forward, double speed, String phase, boolean yield) {}
    private record Point(Vec3 pos, Vec3 forward, double distance) {}
    private record Offset(double aft, double side) {}

    private final Deque<Point> wake = new ArrayDeque<>();
    private final double[] progress = new double[6];
    private final long[] seen = new long[6];
    private final Vec3[] positions = new Vec3[6];
    private final double[] lengths = new double[6];
    private final Offset[] offsets = new Offset[6];
    private long tick = Long.MIN_VALUE;
    private double distance, speed, compression, lastNarrow = Double.NEGATIVE_INFINITY;
    private boolean narrow;
    private int clearScans;
    private Vec3 previous, forward;

    private static Offset layout(int slot, String shape, double gap) {
        int row = (slot+1)/2;
        double side = slot%2==1 ? -1 : 1;
        return switch (shape) {
            case "pairs" -> new Offset(row*gap, side*gap*.62);
            case "line" -> new Offset(0,side*row*gap);
            case "column" -> new Offset(slot*gap,0);
            default -> new Offset(row*gap,side*row*gap*.83);
        };
    }

    private Point behind(double back) {
        double wanted = distance-back;
        Point front = new Point(previous,forward,distance);
        for (Point aft : wake) {
            if (aft.distance <= wanted) {
                double t = Mth.clamp((wanted-aft.distance)/Math.max(.001,front.distance-aft.distance),0,1);
                return new Point(aft.pos.lerp(front.pos,t),aft.forward.lerp(front.forward,t).normalize(),wanted);
            }
            front = aft;
        }
        return new Point(front.pos.add(front.forward.scale(wanted-front.distance)),front.forward,wanted);
    }

    private void update(ServerLevel sea, Boat flag, int count, String shape, double gap) {
        long now = sea.getGameTime();
        if (now == tick) return;
        Vec3 pos = flag.position().multiply(1,0,1);
        Vec3 dir = Vec3.directionFromRotation(0,flag.getYRot());
        boolean reset = previous == null || previous.distanceToSqr(pos) > 36;
        if (reset) {
            wake.clear();
            Arrays.fill(positions,null);
            Arrays.fill(offsets,null);
            Arrays.fill(seen,-100L);
            lastNarrow = Double.NEGATIVE_INFINITY;
            distance = compression = speed = 0;
            narrow = false;
            clearScans = 0;
            previous = pos;
            forward = dir;
        }
        tick = now;
        Vec3 motion = pos.subtract(previous);
        double moved = motion.length();
        speed += .13*(moved-speed);
        forward = moved > .015 ? forward.lerp(motion.normalize(),.18).normalize() : dir;
        previous = pos;
        distance += moved;
        if (wake.isEmpty() || distance-wake.getFirst().distance >= .55)
            wake.addFirst(new Point(pos,forward,distance));
        while (wake.size()>2 && wake.getLast().distance < distance-220) wake.removeLast();

        if (now%6 == 0 || reset) {
            double width = Math.abs(layout(count,shape,gap).side);
            double clearance = width + Math.max(2,gap*.16);
            double to = Math.max(36,2.7*gap);
            boolean restricted = false;
            for (double d=0; d<=to; d+=3) {
                if (!wide(sea,flag,pos.add(forward.scale(d)),forward,clearance)) {
                    restricted = true;
                    lastNarrow = Math.max(lastNarrow,distance+d);
                }
            }
            if (restricted) {
                narrow = true;
                clearScans = 0;
            } else if (narrow) {
                boolean clear = distance > lastNarrow+count*gap+gap*.5;
                for (int i=0;i<count && clear;i++)
                    if (now-seen[i] <= 20 && progress[i] < lastNarrow+lengths[i]+2) clear=false;
                clearScans = clear ? clearScans+1 : 0;
                if (clearScans>=3) narrow=false;
            }
        }
        compression = Mth.clamp(compression+(narrow ? .0125 : -.008),0,1);
    }

    private boolean wide(ServerLevel sea, Boat flag, Vec3 center, Vec3 axis, double half) {
        var pos = new BlockPos.MutableBlockPos();
        int n = (int)Math.ceil(half/2.0);
        for (int i=-n;i<=n;i++) {
            double offset = half*i/n;
            pos.set(center.x+axis.z*offset,flag.getY()-.2,center.z-axis.x*offset);
            if (!sea.hasChunkAt(pos) || !sea.getWorldBorder().isWithinBounds(pos)) return false;
            if (!sea.getFluidState(pos).is(FluidTags.WATER)) pos.move(0,-1,0);
            if (!sea.getFluidState(pos).is(FluidTags.WATER)
                    || !sea.getFluidState(pos.below()).is(FluidTags.WATER)) return false;
            pos.move(0,1,0);
            if (!sea.getBlockState(pos).getCollisionShape(sea,pos).isEmpty()) return false;
        }
        return true;
    }

    Target target(ServerLevel sea, Boat flag, Boat follower, int slot, int count, String shape, int spacing) {
        update(sea,flag,count,shape,spacing);
        int index = slot-1;
        Offset wide = layout(slot,shape,spacing);
        double t = compression*compression*(3-2*compression);
        double aft = Mth.lerp(t,wide.aft,slot*spacing);
        double side = wide.side*(1-t*t);
        Offset last = offsets[index];
        if (last!=null && tick-seen[index]<=2) {
            // Interpolate manual shape changes as well as automatic compression.
            double step = Math.max(.25,spacing*.024);
            aft = last.aft + Mth.clamp(aft-last.aft,-step,step);
            side = last.side + Mth.clamp(side-last.side,-step,step);
        }
        offsets[index] = new Offset(aft,side);
        Point point = behind(aft);
        Vec3 axis = point.forward;
        Vec3 aim = point.pos.add(axis.z*side,0,-axis.x*side);
        Vec3 current = follower.position().multiply(1,0,1);
        progress[index] = point.distance + current.subtract(point.pos).dot(axis);
        seen[index] = tick;
        positions[index] = current;
        lengths[index] = ((CaptainApi.Vessel)follower).hull().halfLength();
        boolean wait = close(current,previous,axis,lengths[index]+((CaptainApi.Vessel)flag).hull().halfLength()+2);
        for (int i=0;i<index && !wait;i++) {
            if (positions[i]!=null && tick-seen[i]<=3)
                wait = close(current,positions[i],axis,lengths[index]+lengths[i]+2);
        }
        String phase = shape.equals("column") ? "following" : narrow ? (compression >= .999 ? "narrow" : "merging")
            : compression > 0 ? "opening" : "following";
        return new Target(aim,axis,speed,phase,wait);
    }

    private static boolean close(Vec3 here, Vec3 other, Vec3 axis, double limit) {
        Vec3 delta = other.subtract(here);
        return delta.dot(axis)>0 && delta.lengthSqr()<limit*limit;
    }
}
