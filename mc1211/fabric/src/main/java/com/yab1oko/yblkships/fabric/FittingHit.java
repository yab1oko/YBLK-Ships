package com.yab1oko.yblkships.fabric;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class FittingHit extends EntityHitResult {
    private final int slot;
    private final int seat;
    private final boolean sail;

    public FittingHit(SailingShip ship, Vec3 point) {
        super(ship, point);
        Vec3 local = point.subtract(ship.position()).yRot((float)Math.toRadians(ship.getYRot()));
        this.slot = ship.closestBay(local);
        this.seat = ship.seatAt(local);
        this.sail = ship.sailAt(local) != null;
    }

    SailingShip ship() {
        return (SailingShip)this.getEntity();
    }

    int icon(Player player) {
        if (this.sail && player.getMainHandItem().isEmpty()) {
            return 2;
        } else if (this.seat >= 0 && player.getMainHandItem().isEmpty() && !this.ship().hasFitting(this.slot)) {
            return this.seat == 0 ? 0 : 4;
        } else {
            return this.ship().hintIcon(this.slot, player);
        }
    }
}
