package com.yab1oko.yblkships.client;

import net.minecraft.util.Mth;
import org.joml.Vector3f;

/** Sloop rig in model pixels, before the whole rig turns to trim the sail. */
final class SloopGaff {
    private static final float THROAT_Y = 91.935f, THROAT_Z = -22.8f;
    private static final float DROP = 33.25f;
    private final float down, sin, cos;

    SloopGaff(float deployed) {
        down = 1 - deployed;
        // Ease the peak first, then slide the throat down the mast.
        float angle = .329f * (1 - deployed * deployed);
        sin = Mth.sin(angle);
        cos = Mth.cos(angle);
    }

    private float dy(float y, float z) {
        return -DROP * down + (cos-1)*(y-THROAT_Y) - sin*(z-THROAT_Z);
    }

    private float dz(float y, float z) {
        return sin*(y-THROAT_Y) + (cos-1)*(z-THROAT_Z);
    }

    void spar(Vector3f point) {
        float y = point.y, z = point.z;
        point.add(0, dy(y,z), dz(y,z));
    }

    void gather(Vector3f point, float wind) {
        // Recover the five cloth strips from their height between the two spars.
        float foot = 53.5f + .0158f*(point.z+21.896f);
        float head = 90.89f + .36765f*(point.z+21.896f);
        int row = Mth.clamp(Math.round(5*(point.y-foot)/(head-foot)),0,5);
        float h = row*.2f;
        float across = Mth.clamp((point.z+21.896f)/(64.213f-24.419f*h),0,1);
        float topY = 90.89f + 14.63f*across;
        float topZ = -21.896f + 39.794f*across;
        float drop = -dy(topY,topZ);
        // The foot stays tied to the boom. Lower strips pile up before upper ones.
        float stack = foot + h*4.12f;
        float slack = Mth.clamp((drop - (point.y-stack) + 6)/6,0,1);
        float bulge = row==0 || row==5 ? 0 : (row%2==0 ? -1 : 1) * (2.3f + .55f*Mth.sin(across*17));
        point.x = (point.x + wind*Mth.sin(h*Mth.PI)*Mth.sin(across*Mth.PI))*(1-down)
                + bulge*slack;
        point.y = row==5 ? topY-drop : Math.max(stack,point.y-drop);
        point.z += h*dz(topY,topZ) + h*(1-h)*across*7*slack;
    }
}
