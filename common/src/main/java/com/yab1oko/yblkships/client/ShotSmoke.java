package com.yab1oko.yblkships.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.CampfireSmokeParticle;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.particles.SimpleParticleType;

/** Keep the vanilla campfire drift and fade, with a cooler powder-grey tint. */
public final class ShotSmoke implements ParticleProvider<SimpleParticleType> {
    private final CampfireSmokeParticle.CosyProvider campfire;

    public ShotSmoke(SpriteSet sprites) {
        campfire = new CampfireSmokeParticle.CosyProvider(sprites);
    }

    @Override
    public Particle createParticle(SimpleParticleType type, ClientLevel world, double x, double y, double z,
                                   double dx, double dy, double dz) {
        Particle puff = campfire.createParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE, world,
            x, y, z, dx, .045 + Math.abs(dy), dz);
        float grey = .52f + world.random.nextFloat() * .23f;
        puff.setColor(grey * .94f, grey * .97f, grey);
        return puff;
    }
}
