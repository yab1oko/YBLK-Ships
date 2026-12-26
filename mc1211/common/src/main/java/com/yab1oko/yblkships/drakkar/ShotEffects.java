package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.HullTarget;
import net.minecraft.core.particles.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;

public final class ShotEffects {
    private ShotEffects() {}

    public static final net.minecraft.resources.ResourceLocation REPORT_ID =
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("yblk_ships", "ship.cannon");
    public static final net.minecraft.sounds.SoundEvent REPORT =
        net.minecraft.sounds.SoundEvent.createVariableRangeEvent(REPORT_ID);
    public static final net.minecraft.resources.ResourceLocation HAMMER_ID =
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("yblk_ships", "ship.hammer");
    public static final net.minecraft.sounds.SoundEvent HAMMER =
        net.minecraft.sounds.SoundEvent.createVariableRangeEvent(HAMMER_ID);
    public static final net.minecraft.resources.ResourceLocation BREAK_ID =
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("yblk_ships", "ship.break");
    public static final net.minecraft.sounds.SoundEvent BREAK =
        net.minecraft.sounds.SoundEvent.createVariableRangeEvent(BREAK_ID);

    public static final net.minecraft.resources.ResourceLocation BURST_ID =
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("yblk_ships", "impact_burst");
    public static final SimpleParticleType BURST = new SimpleParticleType(true) {};

    public static final net.minecraft.resources.ResourceLocation SMOKE_ID =
        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("yblk_ships", "shot_smoke");
    public static final SimpleParticleType SHOT_SMOKE = new SimpleParticleType(false) {};

    public static Vec3 wickTip(Vec3 base, Vec3 forward, double t) {
        Vec3 side = forward.cross(new Vec3(0, 1, 0)).normalize();
        return base.add(forward.scale(-.3 - .38*t))
            .add(side.scale(.12*t*Math.sin(14*t))).add(0, .18 + .24*t + .055*Math.sin(18*t), 0);
    }

    public static void spark(Level level, Vec3 base, Vec3 forward, int remaining) {
        if (!(level instanceof ServerLevel sea)) return;
        double t = remaining / (double)ShipHardware.FUSE_TICKS;
        Vec3 tip = wickTip(base, forward, t);
        sea.sendParticles(ParticleTypes.FLAME, tip.x, tip.y, tip.z, 1, .01, .01, .01, 0);
        sea.sendParticles(ParticleTypes.SMOKE, tip.x, tip.y, tip.z, 1, .02, .02, .02, .01);
    }

    public static void flash(Level level, Vec3 at, Vec3 direction) {
        if (!(level instanceof ServerLevel sea)) return;
        // Emitted once at the muzzle, after the projectile actually spawned.
        // Four volume units cover the 44-block engagement range with falloff.
        sea.playSound(null, at.x, at.y, at.z, REPORT, net.minecraft.sounds.SoundSource.BLOCKS,
                4F, .96F + sea.getRandom().nextFloat()*.08F);
        sea.sendParticles(ParticleTypes.FLASH, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        sea.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 9, .1, .1, .1, .07);
        for (int i = 0; i < 4; i++) {
            Vec3 p = at.add(direction.scale(.34*i));
            double width = .08 + .055*i;
            sea.sendParticles(SHOT_SMOKE, p.x, p.y, p.z, 3, width, width, width, .008);
        }
    }

    public static net.minecraft.world.level.block.state.BlockState hull(HitResult hit) {
        if (!(hit instanceof EntityHitResult e)) return null;
        var target=e.getEntity().getRootVehicle();
        if (target instanceof WoodenShip ship) return ship.wood().getDeckBlock();
        if (target instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat) return boat.wood().getDeckBlock();
        return target instanceof HullTarget ? Blocks.OAK_PLANKS.defaultBlockState() : null;
    }

    public static void burst(Level level, Vec3 p, Vec3 packetCenter, net.minecraft.world.level.block.state.BlockState wood) {
        if (!(level instanceof ServerLevel sea)) return;
        // A single client effect. The velocity fields locate the matching vanilla
        // explosion packet, which on Forge can be offset from the contact point.
        for (var player : sea.players()) {
            if (player.distanceToSqr(packetCenter) < 4096)
                sea.sendParticles(player, BURST, true, p.x, p.y, p.z, 0,
                    packetCenter.x-p.x, packetCenter.y-p.y, packetCenter.z-p.z, 1);
        }
        if (wood!=null) {
            sea.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,wood),
                p.x,p.y+.25,p.z,52,.38,.23,.38,.36);
        }
    }
}
