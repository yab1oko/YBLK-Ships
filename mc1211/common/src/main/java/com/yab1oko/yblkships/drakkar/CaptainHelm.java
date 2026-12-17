package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.SailForces;
import com.yab1oko.yblkships.physics.SailingOptions;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;

/** Transient steering state. The NPC owns the saved order, never the hull. */
public final class CaptainHelm {
    private FleetCourse route;
    private FleetCourse.Target escort;
    private Mob pilot;

    FleetCourse route() {
        if (route == null) route = new FleetCourse();
        return route;
    }

    String track(Mob mob, FleetCourse.Target target) {
        if (escort == null || pilot != mob) {
            accept(mob,BlockPos.containing(target.position()));
            starting = true;
        }
        renewed = mob.level().getGameTime();
        escort = target;
        goal = BlockPos.containing(target.position());
        return state.equals("blocked") || state.equals("idle") ? state : target.phase();
    }

    private BlockPos goal;
    private long renewed, nextScan;
    private double bestDistance;
    private int stalled, detour;
    private float heading, yawRate;
    private String state = "idle";
    private boolean starting, left, right;

    // Vanilla clears the paddles during Boat.tick when the first rider isn't a player.
    public boolean left(boolean manual) { return pilot == null ? manual : left; }
    public boolean right(boolean manual) { return pilot == null ? manual : right; }

    String accept(Mob mob, BlockPos target) {
        renewed = mob.level().getGameTime();
        if (escort != null || pilot != mob || !Objects.equals(goal, target)) {
            escort = null;
            pilot = mob;
            goal = target;
            starting = true;
            nextScan = 0;
            stalled = detour = 0;
            yawRate = 0;
            bestDistance = Double.POSITIVE_INFINITY;
            state = target == null ? "idle" : "sailing";
        }
        return state;
    }

    void resume() {
        starting=true;
        nextScan=stalled=detour=0;
        bestDistance=Double.POSITIVE_INFINITY;
        yawRate=0;
    }

    public void release(Boat boat) {
        escort = null;
        pilot = null;
        goal = null;
        state = "idle";
        boat.setPaddleState(false, false);
    }

    private void hold(Boat boat) {
        left = right = false;
        boat.setPaddleState(false,false);
        boat.setDeltaMovement(0,boat.getDeltaMovement().y,0);
        yawRate = 0;
        stalled = 0;
        nextScan = 0;
    }

    private void stop(Boat boat, CaptainApi.Vessel vessel, String status) {
        state = status;
        hold(boat);
        vessel.setCaptainRig(false, true);
        if (boat instanceof WoodenShip wood) wood.setSheetAngle(0);
    }

    /** Runs before vanilla movement. Return false to leave player physics untouched. */
    public boolean drive(Boat boat, float deployed) {
        if (pilot == null || !(boat.level() instanceof ServerLevel sea)) return false;
        CaptainApi.Vessel vessel = (CaptainApi.Vessel)boat;
        long now = sea.getGameTime();
        if (!pilot.isAlive() || boat.getControllingPassenger() != pilot || now - renewed > 1) {
            if (boat.getControllingPassenger() == pilot || boat.getControllingPassenger() == null)
                stop(boat, vessel, "lost");
            release(boat);
            return false;
        }
        if (goal == null) {
            stop(boat, vessel, "idle");
            return true;
        }
        if (starting) {
            vessel.setCaptainRig(true, false);
            starting = false;
        }
        if (vessel.captainAnchor() || vessel.hardware().post().isPresent()) {
            stop(boat, vessel, "idle");
            return true;
        }
        double dx = goal.getX()+.5-boat.getX(), dz = goal.getZ()+.5-boat.getZ();
        double pace = Double.POSITIVE_INFINITY;
        if (escort != null) {
            Vec3 delta = escort.position().subtract(boat.position()).multiply(1,0,1);
            Vec3 tangent = escort.forward();
            double lag = delta.dot(tangent);
            double forwardSpeed = escort.speed();
            boolean stopped = forwardSpeed < .012;
            if (escort.yield() || (stopped && delta.length() < 1.65)) {
                hold(boat);
                return true;
            }
            if (!stopped) {
                // A moving station needs a lead point. When ahead of it, let it catch up
                // instead of turning back into the next vessel.
                double lateral = Math.abs(delta.x*tangent.z-delta.z*tangent.x);
                pace = Math.max(0,forwardSpeed+.058*lag+Math.min(.10,lateral*.013));
                if (pace < .012) {
                    // A long column can take minutes to unfold at a low flagship speed.
                    hold(boat);
                    return true;
                }
                delta = delta.add(tangent.scale(Math.max(0,5.5-lag)));
            }
            dx = delta.x;
            dz = delta.z;
        }
        double distance = Math.hypot(dx, dz);
        HullCollision.Hull hull = vessel.hull();
        if (escort == null && distance <= Math.max(1.75, hull.halfWidth())) {
            stop(boat, vessel, "arrived");
            return true;
        }
        if (distance < bestDistance - .45) {
            bestDistance = distance;
            stalled = 0;
        }
        if (escort != null && boat.getDeltaMovement().horizontalDistance() > .025) stalled = 0;
        if (++stalled > 360 || boat.onGround() || boat.isUnderWater()
                || !sea.getWorldBorder().isWithinBounds(goal)) {
            stop(boat, vessel, "blocked");
            return true;
        }
        if (now >= nextScan) {
            nextScan = now + (escort != null ? 5 : 8);
            float bearing = (float)Math.toDegrees(Math.atan2(-dx,dz));
            if (!course(sea, boat, hull, bearing, distance)) {
                stop(boat, vessel, "blocked");
                return true;
            }
        }
        if (!boat.isInWater()) return true;
        boolean dinghy = boat instanceof YblkRowboat small && !small.sloop();
        boolean rowing = dinghy || boat instanceof FishingLaunch || boat instanceof Drakkar;
        float maxTurn = boat instanceof Brig ? 1.15f : boat instanceof Drakkar ? 1f
                : boat instanceof Coaster ? 1.45f : dinghy ? 2.45f : 1.55f;
        float error = Mth.wrapDegrees(heading-boat.getYRot());
        yawRate = Mth.approach(yawRate, Mth.clamp(error*.14f,-maxTurn,maxTurn), .18f);
        float turn = yawRate * (float)HullCollision.moveFraction(boat,hull,Vec3.ZERO,yawRate);
        boat.setYRot(boat.getYRot()+turn);
        if (pilot.getTarget()==null) {
            pilot.setYHeadRot(boat.getYRot());
            pilot.setYBodyRot(boat.getYRot());
        }
        Vec3 axis = Vec3.directionFromRotation(0,boat.getYRot());
        Vec3 velocity = boat.getDeltaMovement();
        double limit = escort == null ? Math.min(dinghy ? .25 : .35, distance*.052)
                : Math.min(dinghy ? .32 : .45, pace);
        if (escort != null && escort.speed() < .012) limit = Math.min(limit,distance*.06);
        double speed = limit * Mth.clamp(1-Math.abs(error)/65,0,1);
        boolean ahead = speed > .025;
        left = rowing && (ahead || turn > .1);
        right = rowing && (ahead || turn < -.1);
        boat.setPaddleState(left,right);
        if (ahead && !dinghy) {
            boolean main = !(boat instanceof YblkRowboat s) || s.sailSet();
            boolean jib = !rowing && (!(boat instanceof YblkRowboat s) || s.jibSet());
            var wind = DimensionWind.sample(sea, boat.blockPosition());
            float trim = SailingOptions.current().trim(boat.getYRot(), wind.yaw());
            if (boat instanceof WoodenShip wood) wood.setSheetAngle(trim);
            Vec3 drive = SailForces.thrust(boat.getYRot(),wind.yaw(),wind.speed(),velocity,trim,main,jib);
            velocity = velocity.add(drive.scale(deployed));
        }
        if (rowing && ahead) velocity = velocity.add(axis.scale(dinghy ? .028 : .04));
        if (escort != null && ahead) {
            // Reserve propulsion for recovering a slot in a headwind, within the hull's speed cap.
            double missing = speed - velocity.dot(axis);
            if (missing > 0) velocity = velocity.add(axis.scale(Math.min(.035,missing*.35)));
        }
        Vec3 drift = velocity.multiply(1,0,1).subtract(axis.scale(velocity.dot(axis)));
        boat.setDeltaMovement(SailForces.limit(velocity.subtract(drift.scale(.38)),speed*20));
        return true;
    }

    // Local water corridor, sampled across the beam. Never force-load a chunk.
    private boolean course(ServerLevel sea, Boat boat, HullCollision.Hull hull, float bearing, double distance) {
        double look = Math.min(12,distance);
        if (clear(sea, boat, hull, bearing, look)) {
            detour = 0;
            heading = bearing;
            return true;
        }
        int first = detour == 0 ? 1 : detour;
        for (int step=1;step<=5;step++) {
            for (int attempt=0;attempt<2;attempt++) {
                int side = attempt==0 ? first : -first;
                float candidate = bearing+side*step*20;
                if (clear(sea,boat,hull,candidate,look)) {
                    detour = side;
                    heading = candidate;
                    return true;
                }
            }
        }
        return false;
    }

    private boolean clear(ServerLevel sea, Boat boat, HullCollision.Hull hull, float yaw, double look) {
        Vec3 forward = Vec3.directionFromRotation(0,yaw);
        double width = hull.halfWidth();
        int across = Mth.ceil(width*2);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        double end = look+hull.halfLength();
        for (double d=.5; d<=end+.5; d+=.9) {
            for (int i=0;i<=across;i++) {
                double offset=width*(2.0*i/across-1);
                pos.set(boat.getX()+forward.x*d+forward.z*offset,boat.getY()-.35,
                        boat.getZ()+forward.z*d-forward.x*offset);
                if (!sea.hasChunkAt(pos) || !sea.getWorldBorder().isWithinBounds(pos)) return false;
                if (!sea.getFluidState(pos).is(FluidTags.WATER)) pos.move(0,-1,0);
                if (!sea.getFluidState(pos).is(FluidTags.WATER)) return false;
                if (hull.halfLength() > 4 && !sea.getFluidState(pos.below()).is(FluidTags.WATER)) return false;
                pos.move(0,1,0);
                if (!sea.getBlockState(pos).getCollisionShape(sea,pos).isEmpty()) return false;
            }
        }
        return true;
    }
}
