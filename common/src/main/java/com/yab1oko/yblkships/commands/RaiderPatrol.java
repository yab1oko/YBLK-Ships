package com.yab1oko.yblkships.commands;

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

    public Vec3 steer(ServerLevel level, Entity ship, double vertical) {
        boolean captain = false;

        for (Entity rider : ship.getIndirectPassengers()) {
            if (rider.isAlive() && rider.getTags().contains("yblk_ships.captain")) {
                captain = true;
                break;
            }
        }

        if (!captain) {
            this.turn = 0;
            cruise = 0;
            return new Vec3(0.0, vertical, 0.0);
        } else {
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
                turn = Mth.approach(turn, 0, .22F);
                cruise = 0;
                return new Vec3(0.0, vertical, 0.0);
            } else {
                float error = Mth.wrapDegrees(this.course - ship.getYRot());
                this.turn = Mth.approach(turn, Mth.clamp(error * .16F, -2F, 2F), .22F);
                cruise = Mth.approach(cruise, (!openWater ? .102F : ship instanceof com.yab1oko.yblkships.rowboat.RaiderSloop ? .50F : .43F) * Mth.clamp(1F - Math.abs(error) / 95F, 0F, 1F), .004F);
                double speed = cruise;
                return new Vec3(0.0, vertical, speed).yRot((float)(-Math.toRadians(ship.getYRot() + this.turn)));
            }
        }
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
