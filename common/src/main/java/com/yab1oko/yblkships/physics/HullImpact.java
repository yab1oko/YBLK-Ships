package com.yab1oko.yblkships.physics;

import com.yab1oko.yblkships.drakkar.Brig;
import java.util.WeakHashMap;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public interface HullImpact {
    // The operator may leave the seat while the wick is still burning.
    void launchedFrom(Entity ship);
    Entity launchHull();

    default Vec3 contactNormal(Entity hull) { return Vec3.ZERO; }

    /** Also covers the separate interaction entities on a deck. The shooter can
     * change vehicles in flight, so never reassign this hull from the current rider. */
    default boolean fromSameShip(Entity target) {
        Entity hull = launchHull();
        return hull != null && (target.getRootVehicle() == hull
                || target instanceof com.yab1oko.yblkships.drakkar.CabinEntrance part && part.hull() == hull);
    }

    default Vec3 nextAirVelocity(Vec3 velocity) {
        return velocity.scale(0.99).add(0.0, -0.03, 0.0);
    }

    static boolean firstHit(Entity victim, DamageSource source) {
        if (!(source.getDirectEntity() instanceof HullImpact round)) {
            return true;
        }

        if (round.fromSameShip(victim)) return false;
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

    /** Preserve the ship's existing motion and damage. Only damp the added
     * velocity from a hit: a heavy hull should not jump out of the water. */
    static Vec3 brigImpulse(Vec3 impulse) {
        return impulse.multiply(.12, .06, .12);
    }

    static float deckDamage(Entity victim, DamageSource source, float damage, float hullStrength) {
        if (victim instanceof com.yab1oko.yblkships.drakkar.WoodenShip target
                && source.getDirectEntity() instanceof HullImpact impact
                && impact.launchHull() instanceof com.yab1oko.yblkships.drakkar.WoodenShip attacker
                && attacker.engagedWith(target)) return Math.min(damage,8F);
        // Leave an intact brig a chance to board after a full patrol exchange.
        if (victim instanceof Brig target && !target.raider()
                && source.getDirectEntity() instanceof HullImpact round
                && round.launchHull() instanceof Brig attacker && attacker.raider())
            return Math.min(damage, target.maxHull() * .25F);
        return cannonDamage(source, damage, hullStrength);
    }

    static float cannonDamage(DamageSource source, float damage, float hullStrength) {
        return source.getDirectEntity() instanceof HullImpact ? Math.min(damage, hullStrength * 0.5F) : melee(source, damage);
    }

    WeakHashMap<Entity, Long> STRUCK = new WeakHashMap<>();
}
