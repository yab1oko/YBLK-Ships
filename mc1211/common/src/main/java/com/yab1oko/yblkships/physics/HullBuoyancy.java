package com.yab1oko.yblkships.physics;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.FluidState;

public final class HullBuoyancy {
    private HullBuoyancy() {
    }

    public static void apply(Boat ship) {
        Level sea = ship.level();
        if (!sea.isClientSide) {
            BlockPos lower = ship.blockPosition();
            FluidState water = sea.getFluidState(lower);
            if (water.is(FluidTags.WATER) && water.isSource()) {
                BlockPos upper = lower.above();
                FluidState above = sea.getFluidState(upper);
                boolean deep = above.is(FluidTags.WATER) && above.isSource();
                double surface = deep ? upper.getY() + above.getHeight(sea, upper) : lower.getY() + water.getHeight(sea, lower);
                boolean submerged = surface > ship.getBoundingBox().maxY + 0.001;
                if (deep || submerged) {
                    double height = ship.getBbHeight();
                    double vanilla = submerged ? 0.01 : (upper.getY() - ship.getY()) / height;
                    double displaced = Mth.clamp((surface - ship.getY()) / height, 0.0, 1.0);
                    double lift = Math.max(0.0, displaced - vanilla) * 0.06153846016296973;
                    ship.setDeltaMovement(ship.getDeltaMovement().add(0.0, lift, 0.0));
                }
            }
        }
    }
}
