package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Coaster;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class HelmView {
    private HelmView() {}

    public static void align(Entity player) {
        if (player != Minecraft.getInstance().player || player == null) return;
        Entity ship = player.getVehicle();
        if (!(ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat || ship instanceof Brig || ship instanceof Coaster || ship instanceof com.yab1oko.yblkships.drakkar.FishingLaunch) || ship.getControllingPassenger() != player) return;

        // Seat packets can arrive between ticks. Use the same two hull poses
        // that the renderer interpolates, including the first frame on board.
        ship.positionRider(player);
        if (ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat) {
            // The passenger tick resets the previous view after the helm advances.
            float turn = net.minecraft.util.Mth.wrapDegrees(ship.getYRot()-ship.yRotO);
            player.yRotO = player.getYRot() - turn;
            if (player instanceof net.minecraft.world.entity.LivingEntity rider)
                rider.yHeadRotO = rider.getYHeadRot() - turn;
        }
        Vec3 arm = player.position().subtract(ship.position())
            .yRot((float)Math.toRadians(ship.getYRot() - ship.yRotO));
        player.xo = ship.xOld + arm.x;
        player.yo = ship.yOld + arm.y;
        player.zo = ship.zOld + arm.z;
    }
}
