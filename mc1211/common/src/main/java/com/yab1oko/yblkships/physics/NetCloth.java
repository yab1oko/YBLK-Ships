package com.yab1oko.yblkships.physics;

import net.minecraft.util.Mth;

/** Damped transverse waves on the fishing net. The top row is tied to the stern rail. */
public final class NetCloth {
    private static final int WIDTH = 7, HEIGHT = 10;
    private final float[] depth = new float[WIDTH*HEIGHT], previous = new float[WIDTH*HEIGHT],
        velocity = new float[WIDTH*HEIGHT];

    public void advance(float open, float trail, float swing) {
        System.arraycopy(depth, 0, previous, 0, depth.length);
        for (int row = 1; row < HEIGHT; row++) {
            float free = row / (HEIGHT - 1F);
            for (int col = 0; col < WIDTH; col++) {
                int i = row*WIDTH + col;
                float center = previous[i];
                float tension = previous[i-WIDTH] - center;
                if (row+1 < HEIGHT) tension += previous[i+WIDTH] - center;
                if (col > 0) tension += previous[i-1] - center;
                if (col+1 < WIDTH) tension += previous[i+1] - center;
                float side = col / (WIDTH - 1F)*2 - 1;
                float load = open * free * (trail*(1-side*side)*3F + swing*side*2F);
                velocity[i] = (velocity[i] + tension*.14F + (load-center)*.09F) * .84F;
                depth[i] = center + velocity[i];
            }
        }
    }

    public float displacement(float x, float fraction, float partial) {
        float row = Mth.clamp(fraction, 0, 1) * (HEIGHT-1);
        int r = Math.min(HEIGHT-2, (int)row);
        int col = Mth.clamp(Math.round(x / 2.7F) + 3, 0, WIDTH-1);
        int i = r*WIDTH + col;
        return Mth.lerp(partial, Mth.lerp(row-r, previous[i], previous[i+WIDTH]),
            Mth.lerp(row-r, depth[i], depth[i+WIDTH]));
    }
}
