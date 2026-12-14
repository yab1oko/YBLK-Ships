package com.yab1oko.yblkships.physics;

import java.util.WeakHashMap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public interface HullImpact {
    // The operator may leave the seat while the wick is still burning.
    void launchedFrom(Entity ship);

    default Vec3 nextAirVelocity(Vec3 velocity) {
        return velocity.scale(0.99).add(0.0, -0.03, 0.0);
    }

    static boolean firstHit(Entity victim, DamageSource source) {
        if (!(source.getDirectEntity() instanceof HullImpact)) {
            return true;
        }

        long mark = ((long)victim.tickCount << 32) ^ source.getDirectEntity().getId();
        Long previous = STRUCK.put(victim, mark);
        return previous == null || previous.longValue() != mark;
    }

    static float melee(DamageSource source, float damage) {
        if (source.getDirectEntity() instanceof net.minecraft.world.entity.player.Player player
                && !source.is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION)) {
            if (player.getMainHandItem().isEmpty()) return Math.min(.12F, damage);
            if (!(player.getMainHandItem().getItem() instanceof net.minecraft.world.item.AxeItem))
                return Math.min(.8F, damage * .10F);
            return Math.min(3F, damage * .4F);
        }
        return damage;
    }

    static float cannonDamage(DamageSource source, float damage, float hullStrength) {
        return source.getDirectEntity() instanceof HullImpact ? Math.min(damage, hullStrength * 0.5F) : melee(source, damage);
    }

    WeakHashMap<Entity, Long> STRUCK = new WeakHashMap<>();
}
