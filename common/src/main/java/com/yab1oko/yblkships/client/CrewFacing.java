package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.DamageControl;
import com.yab1oko.yblkships.drakkar.CrewDiplomacy;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import com.yab1oko.yblkships.drakkar.CrewPost;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.rowboat.RaiderSloop;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;

/** Finish the visual pose after vanilla passenger positioning and body control.
 * Never use a ship's translation as the direction of a sailor's own stride. */
final class CrewFacing {
    private final Map<Mob, Pose> poses = new HashMap<>();

    static boolean sailor(Mob mob) {
        return mob.isAlive() && CrewPost.standing(mob);
    }

    void clear() {
        poses.clear();
    }

    Vec3 lastPost(Mob mob) {
        Pose pose = poses.get(mob);
        return pose == null ? null : pose.post;
    }

    void walk(Mob mob, Entity ship, Vec3 step) {
        if (!mob.isAlive()) return;
        Pose pose = poses.computeIfAbsent(mob, m -> new Pose(m.yBodyRotO));
        pose.post = null;
        // Only crew members have replicated combat orders. Ordinary walkers
        // get their direction from the same deck contact as their footfalls.
        var target = !sailor(mob) ? null : ship instanceof Brig brig && brig.raider()
                ? CrewPost.opponent(brig, mob) : CrewDiplomacy.focus(mob);
        if (target != null) {
            Vec3 delta = target.position().subtract(mob.position());
            // Recoil is not a request to face away from the opponent. At
            // contact range the bearing itself becomes ill-conditioned.
            float focus = delta.horizontalDistanceSqr() > .36 ? bearing(delta) : pose.body;
            float facing = Math.abs(Mth.wrapDegrees(focus - pose.body)) > 12 ? focus : pose.body;
            pose.hasCourse = false;
            pose.apply(mob, ship, facing, focus, 7, 42);
            return;
        }
        pose.walk(mob, ship, step);
    }

    void tick(ClientLevel level) {
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof Boat boat && boat instanceof HullCollision.Vessel)) continue;
            for (Entity passenger : boat.getPassengers()) {
                if (!(passenger instanceof Mob mob) || !sailor(mob)) continue;
                if(boat instanceof WoodenShip hull) {
                    var job=DamageControl.assignment(hull,mob);
                    if(job!=null) {
                        float yaw=DamageControl.heading(hull,job);
                        Pose pose=poses.computeIfAbsent(mob, m -> new Pose(m.yBodyRot));
                        pose.post=mob.position();
                        pose.apply(mob,boat,yaw,yaw,11,16);
                        continue;
                    }
                }
                float course = boat.getYRot();
                float station = course;
                boolean helm = boat.getControllingPassenger() == mob;
                boolean crossing = false;
                float look = mob.yHeadRot;
                if (boat instanceof WoodenShip vessel && (vessel instanceof Brig || CrewPost.crossing(vessel, mob))) {
                    station = CrewPost.stationYaw(vessel, mob);
                    crossing = CrewPost.crossing(vessel, mob);
                    if (crossing) CrewAnimation.jump(mob, vessel);
                    // On a post vanilla alternates its navigation and look goals.
                    // Keep the eyes near the station unless a defender has a target.
                    look = station + Mth.clamp(Mth.wrapDegrees(look - station), -18, 18);
                    if (boat instanceof Brig brig && brig.raider()) {
                        Mob target = CrewPost.opponent(brig, mob);
                        if (target != null) {
                            look = bearing(target.position().subtract(mob.position()));
                            station = look;
                        }
                    }
                } else if (boat instanceof YblkRowboat small) {
                    if (!small.sloop()) station += 180;
                    if (boat instanceof RaiderSloop) station = mob.yBodyRot;
                }
                Pose pose = poses.computeIfAbsent(mob, m -> new Pose(m.yBodyRot));
                if (boat instanceof WoodenShip) pose.post = mob.position();
                var target = CrewDiplomacy.focus(mob);
                if (!crossing && target != null && target.getVehicle()!=boat) {
                    var delta=target.getEyePosition().subtract(mob.getEyePosition());
                    float aim=delta.horizontalDistanceSqr()>.16 ? bearing(delta) : pose.body;
                    mob.setXRot((float)-Math.toDegrees(Math.atan2(delta.y,delta.horizontalDistance())));
                    pose.apply(mob,boat,aim,aim,12,43);
                    continue;
                }
                // Seated bodies follow the post, not the AI navigation target.
                // The head may glance independently without dragging the feet.
                pose.apply(mob, boat, station, crossing ? station : look,
                        crossing ? 9 : 4, crossing ? 18 : helm ? 18 : 28);
            }
        }
        poses.entrySet().removeIf(entry -> {
            Mob mob = entry.getKey();
            Pose pose = entry.getValue();
            if (mob.isRemoved() || mob.level() != level || !mob.isAlive()) return true;
            if (pose.tick == mob.tickCount) return false;
            // A dismount and the first deck position can arrive on different ticks.
            if (!sailor(mob) || mob.isPassenger() || mob.tickCount - pose.tick > 3) return true;
            pose.hold(mob);
            return false;
        });
    }

    private static float bearing(Vec3 step) {
        return (float)Math.toDegrees(Math.atan2(-step.x, step.z));
    }

    private static final class Pose {
        int tick = -1, vessel = -1;
        float body, head, pitch, heading, rate;
        Vec3 post;
        Pose(float facing) { body = head = facing; }

        // Preserve the last heading relative to the deck between packets.
        // Do not feed a vanilla look goal back into the direction of travel.
        float course;
        int lastStep;
        boolean hasCourse;

        void walk(Mob mob, Entity ship, Vec3 step) {
            float yaw = ship.getYRot();
            if (vessel != ship.getId() || !hasCourse) {
                course = Mth.wrapDegrees(body - yaw);
                lastStep = mob.tickCount - 4;
                hasCourse = true;
            }
            if (step.horizontalDistanceSqr() >= .0004) {
                course = Mth.wrapDegrees(bearing(step) - yaw);
                lastStep = mob.tickCount;
            }
            float desired = yaw + course;
            // Suppress short-lived AI corrections while braking. Ease back into
            // vanilla glances only after the contact has actually settled.
            int idle = mob.tickCount - lastStep;
            float look = desired;
            if (idle > 5) {
                float offset = Mth.wrapDegrees(mob.yHeadRot - desired);
                if (Math.abs(offset) < 135)
                    look += Mth.clamp(offset, -35, 35) * Math.min(1F, (idle - 5) / 10F);
                float diff = Mth.wrapDegrees(look - head);
                look = Math.abs(diff) <= 2 ? head : head + diff * .18F;
            }
            apply(mob, ship, desired, look, 12, 35);
        }

        void hold(Mob mob) {
            // Vanilla starts interpolating the dismount up to three ticks
            // before a deck contact arrives. Hand the last displayed position
            // to the contact so it never restarts from the old seat.
            if (post != null && post.distanceToSqr(mob.position()) < 36) {
                Vec3 toward = mob.position().subtract(post);
                double distance = toward.length();
                if (distance > .4) toward = toward.scale(.4 / distance);
                mob.xo = mob.xOld = post.x;
                mob.yo = mob.yOld = post.y;
                mob.zo = mob.zOld = post.z;
                post = post.add(toward);
                mob.setPos(post);
            }
            mob.yBodyRotO = mob.yBodyRot = body;
            mob.yHeadRotO = mob.yHeadRot = head;
            mob.xRotO = pitch;
            mob.setXRot(pitch);
        }

        void apply(Mob mob, Entity ship, float desired, float gaze, float limit, float neck) {
            if (tick == mob.tickCount) return;
            float drift = vessel == ship.getId() ? Mth.clamp(Mth.wrapDegrees(ship.getYRot() - heading), -3, 3) : 0;
            heading = ship.getYRot();
            vessel = ship.getId();
            if (!hasCourse && tick < 0 && mob.tickCount < 4) body = head = desired;
            tick = mob.tickCount;
            float oldBody = body, oldHead = head, oldPitch = pitch;
            body += drift;
            float delta = Mth.wrapDegrees(desired - body);
            // At the 180-degree seam, tiny network corrections must not reverse the turn.
            if (Math.abs(delta) > 155 && rate * delta < 0) delta = Math.copySign(360 - Math.abs(delta), rate);
            if (mob.isPassenger()) hasCourse = false;
            if (hasCourse && rate * delta < 0) rate = 0;
            rate = Mth.approach(rate, Mth.clamp(delta * .3F, -limit, limit), 1.8F);
            if (rate * delta >= 0 && Math.abs(rate) > Math.abs(delta)) rate = delta;
            body += rate;
            float glance = Mth.clamp(Mth.wrapDegrees(gaze - body), -neck, neck);
            if (Math.abs(Mth.wrapDegrees(gaze - body)) > 145) glance = 0;
            boolean posted = mob.isPassenger() && ship instanceof Brig && limit == 4;
            if (posted) {
                float old = Mth.wrapDegrees(head + drift - body);
                float diff = Mth.wrapDegrees(glance - old);
                glance = Math.abs(diff) <= 4 ? old : old + diff * .15F;
            }
            boolean resting = hasCourse && mob.tickCount - lastStep > 5;
            head = Mth.approachDegrees(head + drift, body + glance, posted || resting ? 3 : 9);
            int maxNeck = hasCourse ? 45 : 54;
            head = body + Mth.clamp(Mth.wrapDegrees(head - body), -maxNeck, maxNeck);
            float aim = posted ? Mth.clamp(mob.getXRot(), -12, 16) : Mth.clamp(mob.getXRot(), -35, 38);
            pitch = Mth.approach(pitch, aim, posted ? 1 : 4);
            mob.yBodyRotO = oldBody;
            mob.yBodyRot = body;
            mob.yHeadRotO = oldHead;
            mob.yHeadRot = head;
            mob.xRotO = oldPitch;
            mob.setXRot(pitch);
        }
    }
}
