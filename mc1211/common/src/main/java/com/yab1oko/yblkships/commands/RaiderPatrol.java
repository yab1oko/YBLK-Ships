package com.yab1oko.yblkships.commands;

import com.yab1oko.yblkships.drakkar.Brig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class RaiderPatrol {
    private float course;
    private boolean clear, openWater;
    private float cruise;
    private int nextCheck;
    public float turn;

    // Steering has its own speed accumulator. Feed the clipped movement back
    // into it so an obstructed vessel cannot build up speed while stationary.
    public void travelled(double fraction) {
        if (fraction < 1) {
            cruise *= (float)Math.max(0, fraction);
            turn *= (float)Math.max(0, fraction);
            if (fraction < .2) nextCheck = 0;
        }
    }

    public Vec3 steer(ServerLevel level, Entity ship, double vertical) {
        boolean captain = false;

        for (Entity rider : ship.getIndirectPassengers()) {
            if (rider.isAlive() && rider.getTags().contains("yblk_ships.captain")) {
                captain = true;
                break;
            }
        }

        if (!captain) {
            clearEngagement();
            this.turn = 0;
            cruise = 0;
            return new Vec3(0.0, vertical, 0.0);
        } else {
            if(ship instanceof Brig brig && level.getDifficulty()!=net.minecraft.world.Difficulty.PEACEFUL) {
                var pilot=level.players().stream().filter(p->p.isAlive() && !p.isCreative() && !p.isSpectator()
                    && p.getRootVehicle() instanceof Brig other && !other.raider() && p.distanceToSqr(ship)<50*50)
                    .min(java.util.Comparator.comparingDouble(p->p.distanceToSqr(ship))).orElse(null);
                if(pilot!=null) {
                    var course=engage(level,brig,(Brig)pilot.getRootVehicle(),vertical);
                    if(course!=null)return course;
                } else clearEngagement();
            } else clearEngagement();
            if (ship.tickCount >= this.nextCheck) {
                this.nextCheck = ship.tickCount + 10;
                float heading = clear && Math.abs(Mth.wrapDegrees(course - ship.getYRot())) > 3 ? course : ship.getYRot();
                var player = level.players().stream()
                    .filter(p -> p.isAlive() && !p.isCreative() && !p.isSpectator() && p.getRootVehicle() != ship
                        && p.distanceToSqr(ship) < 72*72 && Math.abs(p.getY()-ship.getY()) < 12)
                    .min(java.util.Comparator.comparingDouble(p -> p.distanceToSqr(ship))).orElse(null);
                if (player != null && level.getDifficulty() != net.minecraft.world.Difficulty.PEACEFUL) {
                    Vec3 direction = player.position().subtract(ship.position());
                    heading = (float)Math.toDegrees(Math.atan2(-direction.x, direction.z));
                    if (direction.horizontalDistance() < 22)
                        heading += Mth.wrapDegrees(heading - ship.getYRot()) > 0 ? -85 : 85;
                } else if (level.random.nextInt(8) == 0) {
                    heading += level.random.nextFloat() * 36.0F - 18.0F;
                }

                this.clear = false;

                for (int offset : new int[]{0, 30, -30, 60, -60, 90, -90, 135, -135, 180}) {
                    if (this.navigable(level, ship, heading + offset, 0, 4, 8)) {
                        this.course = heading + offset;
                        this.clear = true;
                        openWater = navigable(level, ship, course, 16, 24, 32);
                        break;
                    }
                }
            }

            if (!this.clear) {
                turn = ship instanceof Brig ? 0 : Mth.approach(turn, 0, .22F);
                cruise = 0;
                return new Vec3(0.0, vertical, 0.0);
            } else {
                float error = Mth.wrapDegrees(this.course - ship.getYRot());
                if (ship instanceof Brig brig) {
                    float speed = (openWater ? .36F : .15F) * Mth.clamp(1 - Math.abs(error) / 200, .55F, 1F);
                    return underway(brig, error, speed, MIN_RADIUS, vertical);
                }
                this.turn = Mth.approach(turn, Mth.clamp(error * .16F, -2F, 2F), .22F);
                cruise = Mth.approach(cruise, (!openWater ? .102F : ship instanceof com.yab1oko.yblkships.rowboat.RaiderSloop ? .50F : .43F) * Mth.clamp(1F - Math.abs(error) / 95F, 0F, 1F), .004F);
                double speed = cruise;
                return new Vec3(0.0, vertical, speed).yRot((float)(-Math.toRadians(ship.getYRot() + this.turn)));
            }
        }
    }

    // Distance through the water limits the rudder. At .30 blocks/tick a
    // nineteen-block brig needs at least ~53 blocks for a half turn.
    private static final float MIN_RADIUS = 17F;
    private static final float ACCELERATION = .005F;
    private static final float ALONGSIDE = 10.1F;
    private int exchangeTicks;
    private java.util.UUID opponent;
    private float parallel;
    private float arcRadius, finishHeading;
    private int arcSide;

    private Vec3 underway(Brig ship, float error, float speed, float radius, double vertical) {
        cruise = Mth.approach(cruise, speed, ACCELERATION);
        float limit = Math.min(1.05F, cruise * Mth.RAD_TO_DEG / Math.max(MIN_RADIUS, radius));
        float rudder = Mth.clamp(error, -limit, limit);
        turn = Mth.clamp(Mth.approach(turn, rudder, .055F), -limit, limit);
        if (error * turn > 0 && Math.abs(turn) > Math.abs(error)) turn = error;
        return new Vec3(0, vertical, cruise).yRot(-(ship.getYRot() + turn * .5F) * Mth.DEG_TO_RAD);
    }

    /** The broadside phase ends when the patrol commits to the boarding run. */
    public boolean closingOn(Brig target) {
        return target.getUUID().equals(opponent) && (arcSide != 0 || exchangeTicks > 185);
    }

    private Vec3 engage(ServerLevel level, Brig ship, Brig other, double vertical) {
        Vec3 separation = ship.position().subtract(other.position()).yRot(other.getYRot() * Mth.DEG_TO_RAD);
        double lateral = Math.abs(separation.x);
        if (!other.getUUID().equals(opponent)) {
            clearEngagement();
            if (lateral < 7 || lateral > 38 || Math.abs(separation.z) > 11) return null;
            opponent = other.getUUID();
            parallel = Math.abs(Mth.wrapDegrees(ship.getYRot() - other.getYRot())) > 90 ? 180 : 0;
        }
        if (separation.horizontalDistance() > 44 || Math.abs(separation.y) > 3
                || !navigable(level, ship, ship.getYRot(), 0, 4, 8)) {
            clearEngagement();
            return null;
        }
        float heading = other.getYRot() + parallel;
        double ahead = (parallel == 0 ? 1 : -1) * separation.z;
        float speed = (float)other.getDeltaMovement().horizontalDistance();
        float error = Mth.wrapDegrees(heading - ship.getYRot());

        if (arcSide == 0) {
            if (Math.abs(ahead) > 22 || lateral < 6) {
                clearEngagement();
                return null;
            }
            if (lateral <= 11) {
                // Coast alongside. A stationary helm cannot pivot the ship.
                return underway(ship, error, Mth.clamp(speed - (float)ahead * .025F, 0, .24F), MIN_RADIUS, vertical);
            }
            if (++exchangeTicks <= 185 && lateral > 14) {
                return underway(ship, error, Mth.clamp(speed - (float)ahead * .025F, 0, .23F), MIN_RADIUS, vertical);
            }

            // With a moving opponent, use the distance along its course to
            // converge gradually. Leave enough sea room to straighten out.
            if (speed > .045F || ahead < -8 || lateral < 2 * MIN_RADIUS - ALONGSIDE) {
                float side = (float)Math.signum(separation.x) * (parallel == 0 ? 1 : -1);
                float close = (float)Math.max(0, lateral - ALONGSIDE);
                float angle = Math.min(35F, (float)Math.sqrt(close * 180));
                float approach = Mth.clamp(speed + .07F - (float)ahead * .014F, .065F, .31F);
                if (ahead > 12 && speed < .045F) {
                    clearEngagement();
                    return null;
                }
                return underway(ship, Mth.wrapDegrees(error + side * angle), approach, MIN_RADIUS, vertical);
            }

            // Two stationary ships abreast leave no runway for a diagonal
            // approach. Pass the bow and return on the opposite tack.
            arcSide = (separation.x < 0 ? -1 : 1) * (parallel == 0 ? 1 : -1);
            arcRadius = (float)(lateral + ALONGSIDE) * .5F;
            finishHeading = heading + arcSide * 180;
        }

        float remaining = arcSide * Mth.wrapDegrees(finishHeading - ship.getYRot());
        if (remaining < -90) remaining += 360;
        if (remaining <= .1F) {
            arcSide = 0;
            parallel = 180 - parallel;
            return underway(ship, 0, 0, MIN_RADIUS, vertical);
        }
        double run = arcRadius * remaining * Mth.DEG_TO_RAD;
        if (remaining < 45) run = Math.max(run, ahead - 1);
        float approach = Math.min(.32F, (float)Math.sqrt(2 * ACCELERATION * run));
        return underway(ship, arcSide * remaining, approach, arcRadius, vertical);
    }

    private void clearEngagement() {
        opponent = null;
        exchangeTicks = arcSide = 0;
    }

    private boolean navigable(ServerLevel level, Entity ship, float yaw, int... ranges) {
        float radians = (float)(-Math.toRadians(yaw));

        for (int range : ranges) {
            for (int side : new int[]{-1, 1}) {
                Vec3 point = ship.position().add(new Vec3(side, 0.0, range).yRot(radians));
                BlockPos top = BlockPos.containing(point.x, point.y - 0.4, point.z);
                if (!level.hasChunkAt(top)) {
                    return false;
                }

                if (!level.getFluidState(top).is(FluidTags.WATER)) {
                    top = top.below();
                }

                if (!level.getFluidState(top).is(FluidTags.WATER)
                    || !level.getFluidState(top.below()).is(FluidTags.WATER)
                    || !level.getBlockState(top.above()).getCollisionShape(level, top.above()).isEmpty()) {
                    return false;
                }
            }
        }

        return true;
    }
}
