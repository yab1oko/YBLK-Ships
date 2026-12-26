package com.yab1oko.yblkships.util;

import com.google.common.collect.Sets;
import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import net.minecraft.world.level.EntityBasedExplosionDamageCalculator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;

import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Explosion.BlockInteraction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

public class CannonballExplosion extends Explosion {
    private final Level world;
    private final Entity projectile;
    private final DamageSource impactDamage;
    private final ExplosionDamageCalculator resistance;
    private final float power;
    private final Vec3 origin;

    public CannonballExplosion(Entity projectile, DamageSource damage, float power, BlockInteraction blocks) {
        this(projectile, damage, power, blocks, new EntityBasedExplosionDamageCalculator(projectile),
                new Vec3(projectile.getX(), projectile.getY(0.0625), projectile.getZ()));
    }

    private CannonballExplosion(Entity projectile, DamageSource damage, float power, BlockInteraction blocks,
                                ExplosionDamageCalculator resistance, Vec3 origin) {
        super(projectile.level(), projectile, damage, resistance, origin.x, origin.y, origin.z, power, false, blocks,
                net.minecraft.core.particles.ParticleTypes.EXPLOSION, net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,
                net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE);
        this.world = projectile.level();
        this.projectile = projectile;
        this.impactDamage = damage;
        this.power = power;
        this.resistance = resistance;
        this.origin = origin;
    }

    @Override
    public void explode() {
        world.gameEvent(projectile, GameEvent.EXPLODE, origin);
        Set<BlockPos> set = Sets.newHashSet();

        for (int j = 0; j < 16; j++) {
            for (int k = 0; k < 16; k++) {
                for (int l = 0; l < 16; l++) {
                    if (j == 0 || j == 15 || k == 0 || k == 15 || l == 0 || l == 15) {
                        double d0 = j / 15.0F * 2.0F - 1.0F;
                        double d1 = k / 15.0F * 2.0F - 1.0F;
                        double d2 = l / 15.0F * 2.0F - 1.0F;
                        double d3 = Math.sqrt(d0 * d0 + d1 * d1 + d2 * d2);
                        d0 /= d3;
                        d1 /= d3;
                        d2 /= d3;
                        float f = power * (0.7F + world.random.nextFloat() * 0.6F);
                        double d4 = origin.x;
                        double d6 = origin.y;

                        for (double d8 = origin.z; f > 0.0F; f -= 0.22500001F) {
                            BlockPos blockpos = BlockPos.containing(d4, d6, d8);
                            BlockState blockstate = world.getBlockState(blockpos);
                            FluidState fluidstate = world.getFluidState(blockpos);
                            if (!world.isInWorldBounds(blockpos)) {
                                break;
                            }

                            Optional<Float> optional = resistance
                                .getBlockExplosionResistance(this, world, blockpos, blockstate, fluidstate);
                            if (optional.isPresent()) {
                                f -= (float)((optional.get().floatValue() + 0.3) * 0.3);
                            }

                            if (f > 0.0F && resistance.shouldBlockExplode(this, world, blockpos, blockstate, f)) {
                                set.add(blockpos);
                            }

                            d4 += d0 * 0.3;
                            d6 += d1 * 0.3;
                            d8 += d2 * 0.3;
                        }
                    }
                }
            }
        }

        getToBlow().addAll(set);
        double diameter = power * 2.0F;
        int k1 = Mth.floor(origin.x - diameter - 1.0);
        int l1 = Mth.floor(origin.x + diameter + 1.0);
        int i2 = Mth.floor(origin.y - diameter - 1.0);
        int i1 = Mth.floor(origin.y + diameter + 1.0);
        int j2 = Mth.floor(origin.z - diameter - 1.0);
        int j1 = Mth.floor(origin.z + diameter + 1.0);
        List<Entity> list = world.getEntities(projectile, new AABB(k1, i2, j2, l1, i1, j1));
        EventHooks.onExplosionDetonate(world, this, list, diameter);

        for (Entity entity : list) {
            if (projectile instanceof com.yab1oko.yblkships.physics.HullImpact shot && shot.fromSameShip(entity)) continue;
            if (!entity.ignoreExplosion(this)) {
                double d12 = Math.sqrt(entity.distanceToSqr(origin)) / diameter;
                if (!(d12 > 1.0)) {
                    double distanceX = entity.getX() - origin.x;
                    double distanceY = (entity instanceof PrimedTnt ? entity.getY() : entity.getEyeY()) - origin.y;
                    double distanceZ = entity.getZ() - origin.z;
                    double d13 = Math.sqrt(distanceX * distanceX + distanceY * distanceY + distanceZ * distanceZ);
                    if (d13 != 0.0) {
                        double var44 = distanceX / d13;
                        distanceY /= d13;
                        distanceZ /= d13;
                        double seenPercent = getSeenPercent(origin, entity);
                        double damage = (1.0 - d12) * seenPercent;
                        float damageForEntity = Math.max(
                            (int)((damage * damage + damage) / 2.0 * 7.0 * diameter + 1.0),
                            (float)((1.0 - d12) * 16.0 * power)
                        );
                        if (entity instanceof WoodenShip) {
                            entity.hurt(impactDamage, damageForEntity);
                        } else if (entity instanceof Boat) {
                            entity.hurt(impactDamage, 10000.0F);
                        } else {
                            if (entity instanceof Player) {
                                entity.hurt(impactDamage, (float)(12.0 * damage));
                            } else {
                                entity.hurt(impactDamage, damageForEntity);
                            }
                        }

                        double d11;
                        if (!(entity instanceof LivingEntity livingentity)) {
                            if (entity instanceof CannonEntity) {
                                d11 = 0.0;
                            } else {
                                d11 = damage;
                            }
                        } else {
                            d11 = damage*(1.0-livingentity.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE));
                        }

                        double var45 = var44 * d11;
                        distanceY *= d11;
                        distanceZ *= d11;
                        Vec3 vec31 = new Vec3(var45, distanceY, distanceZ);
                        if (entity instanceof Player player) {
                            if (!player.isSpectator() && (!player.isCreative() || !player.getAbilities().flying)) {
                                getHitPlayers().put(player, vec31);
                            }
                        } else {
                            if (entity instanceof com.yab1oko.yblkships.drakkar.Brig)
                                vec31 = com.yab1oko.yblkships.physics.HullImpact.brigImpulse(vec31);
                            entity.setDeltaMovement(entity.getDeltaMovement().add(vec31));
                        }
                    }
                }
            }
        }
    }
}
