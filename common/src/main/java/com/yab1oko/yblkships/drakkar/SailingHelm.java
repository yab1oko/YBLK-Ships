package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.SailForces;
import com.yab1oko.yblkships.physics.SailingOptions;
import com.yab1oko.yblkships.physics.WindField;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class SailingHelm {
    private float rudder;
    private float sheet;
    private float yawRate;
    private int emptyTicks = 8;

    private boolean aboard(WoodenShip ship, Player player) {
        if (player.getRootVehicle() == ship) {
            return true;
        } else {
            Vec3 p = player.position().subtract(ship.position()).yRot(ship.getYRot() * (float) (Math.PI / 180.0));
            if (ship instanceof Brig brig) {
                return p.y >= brig.deckHeight(p.z) - 0.5 && p.y <= 6.25 && (brig.onDeck(p) || brig.onCabinRoof(p));
            } else {
                return !(ship instanceof Coaster coaster)
                    ? p.y >= 0.15 && p.y <= 2.6 && Math.abs(p.x) <= ((HullCollision.Vessel)ship).hull().halfWidth() && Math.abs(p.z) <= ((HullCollision.Vessel)ship).hull().halfLength()
                    : p.y >= coaster.floorHeight(p.z) - 0.5 && p.y <= 6.924999952316284 && (coaster.onWalkableDeck(p) || coaster.onCabinRoof(p));
            }
        }
    }

    void advance(WoodenShip ship, boolean rowing, float deployed, boolean anchored, double halfLength) {
        if (!ship.level().isClientSide) {
            if (NavalBattle.steer(ship) || ship.captainHelm().drive(ship, deployed)) {
                emptyTicks = 0;
                rudder = sheet = yawRate = 0;
                return;
            }
            Player pilot = ship.getControllingPassenger() instanceof Player p ? p : null;
            boolean occupied = pilot != null || ship.getPassengers().stream().anyMatch(e -> e instanceof Player)
                || ship.level().players().stream().anyMatch(p -> !p.isSpectator() && p.isAlive()
                    && p.distanceToSqr(ship) < 160 && this.aboard(ship, p));
            if (occupied || ship.anchorCommand()) {
                emptyTicks = 0;
            } else if (++emptyTicks >= 8) {
                emptyTicks = 8;
                ship.furlSails();
                deployed = 0;
            }

            if (anchored || deployed <= 0.001F) {
                ship.setSheetAngle(0.0F);
            }

            if (ship.isInWater() && !anchored) {
                float turn = pilot == null ? 0.0F : -Math.signum(pilot.xxa);
                float forward = pilot == null ? 0.0F : Math.signum(pilot.zza);
                Vec3 velocity = ship.getDeltaMovement();
                Vec3 axis = Vec3.directionFromRotation(0.0F, ship.getYRot());
                SailingOptions options = SailingOptions.current();
                float yaw;
                if (rowing) {
                    double along = velocity.dot(axis);
                    if (forward < 0 || forward == 0 && along < -.03) turn = -turn;
                    Vec3 lateral = velocity.multiply(1.0, 0.0, 1.0).subtract(axis.scale(along));
                    velocity = velocity.subtract(lateral.scale(0.18)).add(axis.scale(forward * (forward < 0.0F ? 0.0214 : 0.047)));
                    double maxTurn = ship instanceof Drakkar ? 1.0 : 1.8;
                    yaw = turn * (float)Math.min(maxTurn, (0.08 + velocity.horizontalDistance()) * 12.0 / halfLength);
                    ship.setPaddleState(forward != 0.0F || turn > 0.0F, forward != 0.0F || turn < 0.0F);
                } else {
                    if (ship instanceof Coaster) {
                        float target = turn == 0 && options.keepRudder() ? rudder : 45 * turn;
                        rudder = Mth.approach(rudder, target, turn == 0 ? 9 : rudder * turn < 0 ? 11 : 5);
                    } else this.rudder = turn == 0.0F
                        ? (options.keepRudder() ? this.rudder : Mth.approach(this.rudder, 0.0F, 0.3F))
                        : Mth.clamp(this.rudder + turn * (this.rudder * turn < 0.0F ? 2 : 1), -45.0F, 45.0F);
                    this.sheet = Mth.clamp(this.sheet + forward, 0.0F, 45.0F);
                    yaw = ship instanceof Coaster
                        ? rudder / 45 * (float)(.85 + Math.min(1, velocity.horizontalDistance() * 2) * 1.25)
                        : options.rudderTurn(this.rudder, velocity.horizontalDistance());
                }

                if (deployed <= 0.001F && (!rowing || forward == 0.0F)) {
                    velocity = velocity.multiply(0.84, 1.0, 0.84);
                    if (velocity.horizontalDistanceSqr() < 4.0E-6) {
                        velocity = new Vec3(0.0, velocity.y, 0.0);
                    }
                }

                // With both sheets released, back clear of a quay or ice at walking pace.
                if (ship instanceof Coaster coaster && !coaster.sailOpen() && !coaster.jibOpen() && forward < 0) {
                    velocity = velocity.multiply(.82, 1, .82).subtract(axis.scale(.032));
                } else if (deployed > 0.0F) {
                    WindField wind = DimensionWind.sample(ship.level(), ship.blockPosition());
                    float trim = !rowing && !options.autoTrim()
                        ? Math.copySign(this.sheet, -Mth.degreesDifference(ship.getYRot(), wind.yaw()))
                        : options.trim(ship.getYRot(), wind.yaw());
                    ship.setSheetAngle(trim);
                    velocity = velocity.add(SailForces.thrust(ship.getYRot(), wind.yaw(), wind.speed(), velocity, trim, true, !rowing).scale(ship instanceof Coaster ? deployed * 1.18 : deployed));
                }

                this.yawRate = Mth.approach(this.yawRate, yaw, rowing ? 0.22F : ship instanceof Coaster ? (turn == 0 ? .48F : .32F) : 0.12F);
                yaw = pilot == null ? 0.0F : this.yawRate;
                if (ship instanceof HullCollision.Vessel vessel) {
                    yaw *= (float)HullCollision.moveFraction(ship, vessel.hull(), Vec3.ZERO, yaw);
                }

                if (ship instanceof Coaster) {
                    // Carry headway into the actual collision-limited turn and damp sideways slip.
                    velocity = velocity.yRot((float)-Math.toRadians(yaw * .8));
                    Vec3 keel = Vec3.directionFromRotation(0, ship.getYRot() + yaw);
                    Vec3 drift = velocity.multiply(1, 0, 1).subtract(keel.scale(velocity.dot(keel)));
                    velocity = velocity.subtract(drift.scale(.18));
                }
                this.yawRate = yaw;
                ship.setYRot(ship.getYRot() + yaw);
                ship.setDeltaMovement(SailForces.limit(velocity, rowing ? (ship instanceof Drakkar ? 8 + deployed : 7 + deployed) : ship instanceof Coaster ? 9.5 : 9));
            } else {
                if (ship instanceof Coaster && !SailingOptions.current().keepRudder()) rudder = 0;
                this.yawRate = 0.0F;
            }
        }
    }
}
