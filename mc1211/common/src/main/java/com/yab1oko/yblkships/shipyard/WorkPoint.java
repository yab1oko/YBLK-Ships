package com.yab1oko.yblkships.shipyard;

import com.yab1oko.yblkships.drakkar.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public enum WorkPoint {
        BRIG(new int[][]{new int[0], {0, 29, 30}, {0, 42, -100}, {0, 26, 59}, {0, 26, -44}, {0, 52, 58}, {38, 33, 45}, {51, 32, 78}, {0, 72, -116}}),
        COASTER(new int[][]{new int[0], {0, 16, 22}, {0, 40, -45}, {0, 20, 46}, {0, 20, -38}, {0, 44, 47}, {31, 24, 33}, {23, 20, 75}, {0, 68, -58}}),
        DRAKKAR(new int[][]{new int[0], {0, 12, 16}, {-10, 13, -24}, {0, 12, 5}, {0, 42, 5}, {-10, 17, -12}, {-10, 14, -30}, {7, 21, -38}}),
        LAUNCH(new int[][]{new int[0], {0, 10, 8}, {-13, 15, -3}, {13, 20, 23}, {11, 43, 20}, {0, 22, -31}});

        private final int[][] work;

        private WorkPoint(int[][] work) {
            this.work = work;
        }

    public static final float[][] WORK = new float[][]{
        {0.0F, 6.0F, 0.0F},
        {0.0F, 14.0F, 0.0F},
        {0.0F, 20.0F, -65.0F},
        {0.0F, 22.0F, -24.0F},
        {0.0F, 47.0F, 5.0F},
        {0.0F, 55.0F, 14.0F},
        {0.0F, 46.0F, -46.0F},
        {4.0F, 17.0F, 45.0F},
        {4.0F, 17.0F, -49.0F},
        {22.0F, 21.0F, -32.0F},
        {0.0F, 42.0F, -25.0F}
    };

    public int[] point(int step) { return work[step]; }

    public static Vec3 offset(Entity ship) {
        if (ship instanceof SloopBuild build) {
            float[] p = WORK[build.step()];
            return new Vec3(-p[0], p[1], -p[2]).scale(1.0 / 16);
        }
        if (ship instanceof Drakkar d) {
            return d.ready() ? null : DRAKKAR.local(d.stage(), 0.09375, -0.88);
        }
        if (!(ship instanceof ShipAssembly.Hull h) || h.assembly().ready()) return null;
        int stage = h.assembly().stage();
        if (ship instanceof Brig) return BRIG.local(stage, 0.0625, 0);
        if (ship instanceof Coaster) return COASTER.local(stage, 0.0625, 0.4);
        return LAUNCH.local(stage, 0.0625, -0.11);
    }

    private Vec3 local(int stage, double scale, double lift) {
        int[] p = point(stage + 1);
        return new Vec3(p[0]*scale, p[1]*scale + lift, p[2]*scale);
    }
}
