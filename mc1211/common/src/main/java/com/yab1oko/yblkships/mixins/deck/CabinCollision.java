package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import net.minecraft.world.entity.vehicle.Boat;
import com.yab1oko.yblkships.physics.CabinWalls;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Entity.class})
abstract class CabinCollision {
    @Inject(
        method = {"collide(Lnet/minecraft/world/phys/Vec3;)Lnet/minecraft/world/phys/Vec3;"},
        at = {@At("RETURN")},
        cancellable = true
    )
    private void collideWithCabin(Vec3 requested, CallbackInfoReturnable<Vec3> result) {
        if ((Object)this instanceof Player player && !player.isPassenger() && !player.isSpectator()) {
            Vec3 motion = (Vec3)result.getReturnValue();
            if (!(motion.lengthSqr() < 1.0E-12)) {
                AABB search = player.getBoundingBox().expandTowards(motion).inflate(10.0, 12.0, 10.0);

                for (Boat ship : player.level().getEntitiesOfClass(Boat.class, search)) {
                    if (ship instanceof YblkRowboat boat) {
                        motion = (boat.sloop() ? CabinWalls.SLOOP : CabinWalls.ROWBOAT).clip(player, ship, motion, false);
                    }

                    if (ship instanceof FishingLaunch launch) {
                        motion = launch.assembly().ready()
                            ? CabinWalls.launch(launch).clip(player, ship, motion, false)
                            : CabinWalls.LAUNCH.clipConstruction(player, ship, motion, launch.assembly().stage(), -0.65);
                    }

                    if (ship instanceof Drakkar drakkar) {
                        motion = drakkar.ready()
                            ? CabinWalls.DRAKKAR.clip(player, ship, motion, false)
                            : CabinWalls.DRAKKAR.clipConstruction(player, ship, motion, drakkar.stage(), -1.2);
                    }

                    if (ship instanceof Coaster coaster) {
                        motion = coaster.assembly().ready()
                            ? CabinWalls.COASTER.clip(player, ship, motion, coaster.doorOpen())
                            : CabinWalls.COASTER.clipConstruction(player, ship, motion, coaster.assembly().stage(), -0.65);
                    }

                    if (ship instanceof Brig brig) {
                        motion = brig.assembly().ready()
                            ? CabinWalls.BRIG.clip(player, ship, motion, brig.doorOpen())
                            : CabinWalls.BRIG.clipConstruction(player, ship, motion, brig.assembly().stage(), 0.0);
                    }
                }

                result.setReturnValue(motion);
            }
        }
    }
}
