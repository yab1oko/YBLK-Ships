package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.client.OceanMotion;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Only loaded when Physics Mod provides the ocean renderer. */
@Pseudo
@Mixin(targets="net.diebuddies.physics.ocean.OceanWorld", remap=false)
abstract class OceanPose implements OceanMotion.Surface {
    @Inject(method="computeEntityOffset", at=@At("HEAD"), cancellable=true, require=0, remap=false)
    private void yblk$floatHull(Matrix4f pose, Matrix3f normal, Level level, Entity entity,
            double x, double y, double z, double ox, double oy, double oz, float yaw, float partial, CallbackInfo ci) {
        if (OceanMotion.transform(this, level, entity, pose, normal, x-ox, y-oy, z-oz, partial)) ci.cancel();
    }
}
