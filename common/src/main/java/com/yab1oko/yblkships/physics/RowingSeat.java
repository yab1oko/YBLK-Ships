package com.yab1oko.yblkships.physics;

import net.minecraft.world.entity.Entity;

public interface RowingSeat {
    boolean isRower(Entity var1);

    static boolean drivesOar(int count, int side, int thrust, int turn) {
        return count != 0 && (count != 1 || side != 0) ? thrust != 0 || turn != 0 && (count == 1 || side == 0 == turn > 0) : false;
    }

    float strokePhase(int var1, float var2);
}
