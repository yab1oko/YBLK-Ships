package com.yab1oko.yblkships.physics;

import net.minecraft.world.phys.Vec3;

/** Fixed-tick Verlet chain in ship coordinates. Endpoints follow the winch and the anchor eye. */
public final class AnchorLine {
    private static final int N = 16;
    private final Vec3[] pos = new Vec3[N+1], old = new Vec3[N+1], frame = new Vec3[N+1];
    private int last = -1;

    public Vec3[] sample(int tick, float partial, Vec3 a, Vec3 b, Vec3 flow) {
        if (last < 0 || tick < last || tick - last > 4 || pos[N].distanceToSqr(b) > 1) {
            for (int i = 0; i <= N; i++) old[i] = pos[i] = a.lerp(b, (double)i/N);
        } else if (tick != last) {
            double span = a.distanceTo(b);
            double length = (span + Math.min(.14, span * .025)) / N;
            pos[0] = a;
            pos[N] = b;
            for (int i = 1; i < N; i++) {
                Vec3 p = pos[i];
                pos[i] = p.add(p.subtract(old[i]).scale(.86)).add(flow.scale(.035)).add(0, -.012, 0);
                old[i] = p;
            }
            for (int pass = 0; pass < 8; pass++) {
                for (int k = 0; k < N; k++) {
                    int i = pass % 2 == 0 ? k : N-1-k;
                    Vec3 delta = pos[i+1].subtract(pos[i]);
                    double distance = delta.length();
                    if (distance < 1e-7) continue;
                    Vec3 shift = delta.scale((distance-length)/distance * (i == 0 || i == N-1 ? 1 : .5));
                    if (i != 0) pos[i] = pos[i].add(shift);
                    if (i != N-1) pos[i+1] = pos[i+1].subtract(shift);
                }
            }
        }
        last = tick;
        frame[0] = a;
        frame[N] = b;
        for (int i = 1; i < N; i++) frame[i] = old[i].lerp(pos[i], partial);
        return frame;
    }
}
