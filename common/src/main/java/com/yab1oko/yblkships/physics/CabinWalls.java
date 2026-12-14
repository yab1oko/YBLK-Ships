package com.yab1oko.yblkships.physics;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CabinWalls {
    private static final List<VoxelShape> COASTER_MASTS = coasterMasts();
    private static final List<VoxelShape> BRIG_MASTS = List.of(
        Shapes.box(-0.1375, 1.25, -3.0125, 0.1375, 11.0625, -2.4875), Shapes.box(-0.1375, 1.25, 3.425, 0.1375, 9.8125, 3.95)
    );
    public static final CabinWalls COASTER = new CabinWalls(2.25, -5.56, -2.94, 0.24, 1.5, 2.3699999523162845, 4.599999952316284, 4.924999952316284);
    public static final CabinWalls BRIG = new CabinWalls(2.14, -9.34, -6.25, 0.56, 1.97, 1.7, 3.85, 4.25);
    private final List<VoxelShape> open;
    private final List<VoxelShape> shut;
    private final List<VoxelShape> decking;
    private final List<VoxelShape> cabin;
    private final List<VoxelShape> foremast;
    public static final CabinWalls LAUNCH = new CabinWalls(0.86, 2.2, 0.95);
    public static final CabinWalls DRAKKAR = new CabinWalls(1.56, 5.34, 1.05);

    public static Vec3 clipBrigMasts(Vec3 feet, Entity walker, Vec3 delta) {
        return clipLocal(feet, walker, delta, BRIG_MASTS);
    }

    private static List<VoxelShape> coasterMasts() {
        ArrayList<VoxelShape> shapes = new ArrayList<>();

        for (int base : new int[]{-37, 48}) {
            int height = base < 0 ? 149 : 131;

            for (int start = 0; start < height; start += 16) {
                int end = Math.min(start + 16, height);
                shapes.add(
                    Shapes.box(
                        -0.13125,
                        1.05F + (12 + start) / 16.0,
                        (base - 4.0 * end / height - 2.1) / 16.0,
                        0.13125,
                        1.05F + (12 + end) / 16.0,
                        (base - 4.0 * start / height + 2.1) / 16.0
                    )
                );
            }
        }

        return List.copyOf(shapes);
    }

    public static Vec3 clipCoasterMasts(Vec3 feet, Entity walker, Vec3 delta) {
        return clipLocal(feet, walker, delta, COASTER_MASTS);
    }

    private CabinWalls(double beam, double length, double floor) {
        ArrayList<VoxelShape> hull = new ArrayList<>();

        for (int i = 0; i < 16; i++) {
            double mid = (i + 0.5) / 8.0 - 1.0;
            double width = beam * (1.0 - 0.82 * mid * mid);
            hull.add(Shapes.box(-width, -0.5, length * (i / 8.0 - 1.0), width, floor, length * ((i + 1) / 8.0 - 1.0)));
        }

        this.decking = this.cabin = this.foremast = this.open = this.shut = List.copyOf(hull);
    }

    private CabinWalls(double width, double aft, double front, double left, double right, double floor, double lintel, double roof) {
        ArrayList<VoxelShape> panels = new ArrayList<>();
        double t = 0.09;
        panels.add(Shapes.box(-width, floor, aft, -width + t, roof, front));
        panels.add(Shapes.box(width - t, floor, aft, width, roof, front));
        panels.add(Shapes.box(-width, floor, aft, width, roof, aft + t));
        panels.add(Shapes.box(-width, floor, front - t, left, roof, front));
        panels.add(Shapes.box(right, floor, front - t, width, roof, front));
        panels.add(Shapes.box(left, lintel, front - t, right, roof, front));
        panels.add(Shapes.box(-width, roof - 0.12, aft, width, roof, front));
        int hullStart = panels.size();
        boolean coaster = front > -4.0;
        double bow = coaster ? 6.7 : 9.3;

        for (double z = aft; z < bow; z += 0.25) {
            double end = Math.min(z + 0.25, bow);
            double mid = (z + end) / 2.0;
            double beam = coaster
                ? Math.min(2.94, Math.max(0.16, (7.1 - mid) * 0.54))
                : 3.1 - Math.max(0.0, mid - 3.5) * 0.49 - Math.max(0.0, -mid - 5.0) * 0.23;
            double deck = coaster
                ? 1.05F + (mid <= -2.625 ? 22 : (mid <= -2.375 ? 19 : (mid <= -2.125 ? 16 : 14))) / 16.0
                : (mid < -6.15 ? 1.75 : (20.0 + Mth.clamp((-mid * 16.0 - 36.0) * 0.09, 0.0, 11.0) + Mth.clamp((mid * 16.0 - 58.0) * 0.1, 0.0, 12.0)) / 16.0);
            if (!coaster && mid >= -2.25 && mid <= 2.75) {
                panels.add(Shapes.box(-beam, -0.85, z, -1.5, deck, end));
                panels.add(Shapes.box(1.5, -0.85, z, beam, deck, end));
                panels.add(Shapes.box(-1.5, -0.85, z, 1.5, 0.25, end));
                panels.add(Shapes.box(-1.5, deck - 0.0625, z, 1.5, deck, end));
            } else {
                panels.add(Shapes.box(-beam, -0.85, z, beam, deck, end));
            }
        }

        this.decking = List.copyOf(panels.subList(hullStart, panels.size()));
        if (coaster) {
            double top = roof + 0.8125;
            panels.add(Shapes.box(-2.3125, roof, -5.625, 2.3125, top, -5.5));

            for (double x : new double[]{-2.3, 2.2}) {
                panels.add(Shapes.box(x, roof, -5.5, x + 0.1, top, -3.1875));
            }
        }

        VoxelShape door = Shapes.box(left, floor, front - t, right, lintel, front);
        ArrayList<VoxelShape> yard = new ArrayList<>(panels);
        yard.add(door);
        this.cabin = List.copyOf(yard);
        List<VoxelShape> masts = coaster ? COASTER_MASTS : BRIG_MASTS;

        for (VoxelShape section : masts) {
            if (section.bounds().minZ > 0.0) {
                yard.add(section);
            }
        }

        this.foremast = List.copyOf(yard);
        panels.addAll(masts);
        this.open = List.copyOf(panels);
        panels.add(door);
        this.shut = List.copyOf(panels);
    }

    public Vec3 clip(Entity walker, Entity ship, Vec3 motion, boolean doorOpen) {
        return this.clip(walker, ship, motion, doorOpen ? this.open : this.shut, 0.0);
    }

    public Vec3 clipConstruction(Entity walker, Entity ship, Vec3 motion, int stage, double yardOffset) {
        if (stage == 0) {
            return motion;
        } else {
            List<VoxelShape> completed = switch (stage) {
                case 1 -> this.decking;
                case 2 -> this.cabin;
                case 3 -> this.foremast;
                default -> this.shut;
            };
            return this.clip(walker, ship, motion, completed, yardOffset);
        }
    }

    private Vec3 clip(Entity walker, Entity ship, Vec3 motion, List<VoxelShape> panels, double yOffset) {
        float yaw = ship.getYRot() * (float) (Math.PI / 180.0);
        Vec3 feet = walker.position().subtract(ship.position()).add(0.0, -yOffset, 0.0).yRot(yaw);
        Vec3 move = motion.yRot(yaw);
        Vec3 clipped = clipLocal(feet, walker, move, panels);
        // Entity.collide has already done vanilla step-up before these rotated shapes
        // are applied. Retry the horizontal sweep from the available step height.
        if (move.y <= 0 && move.y >= -0.6 && (clipped.x != move.x || clipped.z != move.z)
            && (walker.onGround() || clipped.y > move.y)) {
            double up = clipLocal(feet, walker, new Vec3(0, Math.min(0.6, walker.maxUpStep()), 0), panels).y;
            if (up > 0) {
                Vec3 raised = feet.add(0, up, 0);
                Vec3 across = clipLocal(raised, walker, new Vec3(move.x, 0, move.z), panels);
                if (across.horizontalDistanceSqr() > clipped.horizontalDistanceSqr() + 1.0E-10) {
                    double down = clipLocal(raised.add(across), walker, new Vec3(0, move.y - up, 0), panels).y;
                    clipped = new Vec3(across.x, up + down, across.z);
                }
            }
        }
        return clipped == move ? motion : clipped.yRot(-yaw);
    }

    private static Vec3 clipLocal(Vec3 feet, Entity walker, Vec3 move, List<VoxelShape> panels) {
        double radius = walker.getBbWidth() / 2.0F;
        AABB body = new AABB(feet.x - radius, feet.y, feet.z - radius, feet.x + radius, feet.y + walker.getBbHeight(), feet.z + radius);
        double y = Shapes.collide(Axis.Y, body, panels, move.y);
        body = body.move(0.0, y, 0.0);
        double x = Shapes.collide(Axis.X, body, panels, move.x);
        double z = Shapes.collide(Axis.Z, body.move(x, 0.0, 0.0), panels, move.z);
        return x == move.x && y == move.y && z == move.z ? move : new Vec3(x, y, z);
    }
}
