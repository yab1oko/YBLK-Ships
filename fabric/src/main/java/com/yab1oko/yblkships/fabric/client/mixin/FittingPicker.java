package com.yab1oko.yblkships.fabric.client.mixin;

import com.yab1oko.yblkships.fabric.FittingHit;
import com.yab1oko.yblkships.fabric.SailingShip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
abstract class FittingPicker {
    @Inject(
        method = {"pick"},
        at = {@At("TAIL")}
    )
    private void selectFitting(float partial, CallbackInfo info) {
        Minecraft mc = Minecraft.getInstance();
        com.yab1oko.yblkships.client.DeckPicker.pick(mc, partial);
        if (mc.player != null && mc.level != null && mc.gameMode != null && mc.getCameraEntity() == mc.player) {
            Vec3 eye = mc.player.getEyePosition(partial);
            double reach = mc.gameMode.hasFarPickRange() ? 6.0 : 3.0;
            Vec3 end = eye.add(mc.player.getViewVector(partial).scale(reach));
            HitResult previous = mc.hitResult;
            double best = reach * reach;
            if (previous != null && previous.getType() != Type.MISS && !(previous instanceof EntityHitResult hit && hit.getEntity() instanceof SailingShip)) {
                best = Math.min(best, eye.distanceToSqr(previous.getLocation()));
            }

            for (SailingShip ship : mc.level.getEntitiesOfClass(SailingShip.class, new AABB(eye, end).inflate(5.0))) {
                Vec3 hit = ship.pickFitting(eye, end, mc.player);
                if (hit != null && eye.distanceToSqr(hit) < best) {
                    best = eye.distanceToSqr(hit);
                    mc.hitResult = new FittingHit(ship, hit);
                    mc.crosshairPickEntity = ship;
                }
            }
        }
    }
}
