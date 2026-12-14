package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.client.ImpactBurst;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ParticleEngine.class)
abstract class ImpactParticles {
    @Inject(method={"createParticle","method_3056"}, at=@At("HEAD"), cancellable=true, remap=false)
    private void yblkShips$impact(ParticleOptions type, double x, double y, double z,
                                  double dx, double dy, double dz, CallbackInfoReturnable<Particle> result) {
        if ((type == ParticleTypes.EXPLOSION_EMITTER || type == ParticleTypes.EXPLOSION)
                && ImpactBurst.consumeMatch(x,y,z)) result.setReturnValue(null);
    }
}
