package com.yab1oko.yblkships.mixins.client;

import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.VehiclePart;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GameRenderer.class})
abstract class SloopHoldPicker {
    @Inject(
        method = {"pick(F)V"},
        at = {@At("TAIL")}
    )
    private void pickThroughGrating(float partial, CallbackInfo info) {
        Minecraft mc = Minecraft.getInstance();
        com.yab1oko.yblkships.client.DeckPicker.pick(mc, partial);
        if (mc.player != null
            && mc.getCameraEntity() == mc.player
            && mc.hitResult instanceof EntityHitResult hull
            && hull.getEntity() instanceof SloopEntity ship
            && ship.isFunctional()) {
            Vec3 direction = mc.player.getViewVector(partial);
            if (!(direction.y >= 0.0)) {
                Vec3 eye = mc.player.getEyePosition(partial);
                double reach = mc.player.entityInteractionRange();
                Vec3 centre = ship.slotWorldPosition(3).add(ship.slotWorldPosition(4)).scale(0.5);
                double toDeck = (centre.y + 0.8 - eye.y) / direction.y;
                if (!(toDeck < 0.0) && !(toDeck > reach)) {
                    Vec3 through = eye.add(direction.scale(toDeck)).subtract(centre).yRot(ship.getYRot() * (float) (Math.PI / 180.0));
                    if (!(Math.abs(through.x) > 0.87) && !(Math.abs(through.z) > 1.4)) {
                        Vec3 end = eye.add(direction.scale(reach));
                        HitResult block = mc.player.pick(reach, partial, false);
                        double best = block.getType() == Type.MISS ? reach * reach : eye.distanceToSqr(block.getLocation());

                        for (int slot : ship.getCanAddOnlyBlocksIndices()) {
                            VehiclePart part = ship.partAt(slot);
                            Entity target = (Entity)(part == null ? ship.slotTarget(slot) : part.getFirstPassenger());
                            if (target != null && target.isPickable() && !(eye.y < target.getBoundingBox().maxY)) {
                                Optional<Vec3> point = target.getBoundingBox().clip(eye, end);
                                if (point.isPresent() && eye.distanceToSqr(point.get()) < best) {
                                    best = eye.distanceToSqr(point.get());
                                    mc.hitResult = new EntityHitResult(target, point.get());
                                    mc.crosshairPickEntity = target;
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
