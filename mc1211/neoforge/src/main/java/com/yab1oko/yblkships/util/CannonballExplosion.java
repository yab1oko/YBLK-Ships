package com.yab1oko.yblkships.util;

import com.google.common.collect.Sets;
import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractYblkBoatEntity;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.AbstractHelper;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import com.yab1oko.yblkships.mixins.accessors.ExplosionAccessor;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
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
import org.jetbrains.annotations.Nullable;

public class CannonballExplosion extends Explosion {
    public CannonballExplosion(
        Level pLevel, @Nullable Entity pSource, double pToBlowX, double pToBlowY, double pToBlowZ, float pRadius, List<BlockPos> pPositions
    ) {
        super(pLevel, pSource, pToBlowX, pToBlowY, pToBlowZ, pRadius, false, BlockInteraction.DESTROY, pPositions);
    }

    public CannonballExplosion(
        Level pLevel,
        @Nullable Entity pSource,
        double pToBlowX,
        double pToBlowY,
        double pToBlowZ,
        float pRadius,
        boolean pFire,
        BlockInteraction pBlockInteraction,
        List<BlockPos> pPositions
    ) {
        super(pLevel, pSource, pToBlowX, pToBlowY, pToBlowZ, pRadius, pFire, pBlockInteraction, pPositions);
    }

    public CannonballExplosion(
        Level pLevel,
        @Nullable Entity pSource,
        double pToBlowX,
        double pToBlowY,
        double pToBlowZ,
        float pRadius,
        boolean pFire,
        BlockInteraction pBlockInteraction
    ) {
        super(pLevel, pSource, pToBlowX, pToBlowY, pToBlowZ, pRadius, pFire, pBlockInteraction);
    }

    public CannonballExplosion(
        Level pLevel,
        @Nullable Entity pSource,
        @Nullable DamageSource pDamageSource,
        @Nullable ExplosionDamageCalculator pDamageCalculator,
        double pToBlowX,
        double pToBlowY,
        double pToBlowZ,
        float pRadius,
        boolean pFire,
        BlockInteraction pBlockInteraction
    ) {
        super(pLevel, pSource, pDamageSource, pDamageCalculator, pToBlowX, pToBlowY, pToBlowZ, pRadius, pFire, pBlockInteraction,
                net.minecraft.core.particles.ParticleTypes.EXPLOSION, net.minecraft.core.particles.ParticleTypes.EXPLOSION_EMITTER,net.minecraft.sounds.SoundEvents.GENERIC_EXPLODE);
    }

    public void explode() {
        ExplosionAccessor self = (ExplosionAccessor)this;
        self.getLevel().gameEvent(self.getSource(), GameEvent.EXPLODE, this.center());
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
                        float f = self.getRadius() * (0.7F + self.getLevel().random.nextFloat() * 0.6F);
                        double d4 = self.x();
                        double d6 = self.y();

                        for (double d8 = self.z(); f > 0.0F; f -= 0.22500001F) {
                            BlockPos blockpos = BlockPos.containing(d4, d6, d8);
                            BlockState blockstate = self.getLevel().getBlockState(blockpos);
                            FluidState fluidstate = self.getLevel().getFluidState(blockpos);
                            if (!self.getLevel().isInWorldBounds(blockpos)) {
                                break;
                            }

                            Optional<Float> optional = self.getDamageCalculator()
                                .getBlockExplosionResistance(this, self.getLevel(), blockpos, blockstate, fluidstate);
                            if (optional.isPresent()) {
                                f -= (float)((optional.get().floatValue() + 0.3) * 0.3);
                            }

                            if (f > 0.0F && self.getDamageCalculator().shouldBlockExplode(this, self.getLevel(), blockpos, blockstate, f)) {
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

        self.getToBlow().addAll(set);
        double diameter = self.getRadius() * 2.0F;
        int k1 = Mth.floor(self.x() - diameter - 1.0);
        int l1 = Mth.floor(self.x() + diameter + 1.0);
        int i2 = Mth.floor(self.y() - diameter - 1.0);
        int i1 = Mth.floor(self.y() + diameter + 1.0);
        int j2 = Mth.floor(self.z() - diameter - 1.0);
        int j1 = Mth.floor(self.z() + diameter + 1.0);
        List<Entity> list = self.getLevel().getEntities(self.getSource(), new AABB(k1, i2, j2, l1, i1, j1));
        EventHooks.onExplosionDetonate(self.getLevel(), this, list, diameter);

        for (Entity entity : list) {
            if (self.getSource() instanceof com.yab1oko.yblkships.physics.HullImpact shot && shot.fromSameShip(entity)) continue;
            if (!entity.ignoreExplosion(this)) {
                double d12 = Math.sqrt(entity.distanceToSqr(this.center())) / diameter;
                if (!(d12 > 1.0)) {
                    double distanceX = entity.getX() - self.x();
                    double distanceY = (entity instanceof PrimedTnt ? entity.getY() : entity.getEyeY()) - self.y();
                    double distanceZ = entity.getZ() - self.z();
                    double d13 = Math.sqrt(distanceX * distanceX + distanceY * distanceY + distanceZ * distanceZ);
                    if (d13 != 0.0) {
                        double var44 = distanceX / d13;
                        distanceY /= d13;
                        distanceZ /= d13;
                        double seenPercent = getSeenPercent(this.center(), entity);
                        double damage = (1.0 - d12) * seenPercent;
                        float damageForEntity = Math.max(
                            (int)((damage * damage + damage) / 2.0 * 7.0 * diameter + 1.0),
                            (float)((1.0 - d12) * 16.0 * self.getRadius())
                        );
                        if (entity instanceof AbstractYblkBoatEntity || entity instanceof WoodenShip) {
                            entity.hurt(self.getDamageSource(), damageForEntity);
                        } else if (entity instanceof Boat) {
                            entity.hurt(self.getDamageSource(), 10000.0F);
                        } else if (!(entity instanceof AbstractHelper) && !(entity instanceof AbstractCompartmentEntity)) {
                            if (entity instanceof Player) {
                                entity.hurt(self.getDamageSource(), (float)(12.0 * damage));
                            } else {
                                entity.hurt(self.getDamageSource(), damageForEntity);
                            }
                        }

                        double d11;
                        if (!(entity instanceof LivingEntity livingentity)) {
                            if (entity instanceof CannonEntity) {
                                d11 = 0.0;
                            } else {
                                d11 = damage;
                            }
                        } else if (!(livingentity instanceof Player player)) {
                            d11 = damage*(1.0-livingentity.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE));
                        } else {
                            List<Entity> entities = self.getLevel()
                                .getEntities(player, player.getBoundingBox().inflate(0.0, 0.1, 0.0), EntitySelector.CAN_BE_COLLIDED_WITH);
                            boolean flag = false;

                            for (Entity entity1 : entities) {
                                if (entity1 instanceof AbstractVehicle vehicle && vehicle.collectPlayersToTakeWith().contains(player)) {
                                    flag = true;
                                    break;
                                }
                            }

                            if (!flag) {
                                d11 = damage*(1.0-livingentity.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.EXPLOSION_KNOCKBACK_RESISTANCE));
                            } else {
                                d11 = 0.0;
                            }
                        }

                        double var45 = var44 * d11;
                        distanceY *= d11;
                        distanceZ *= d11;
                        Vec3 vec31 = new Vec3(var45, distanceY, distanceZ);
                        if (entity instanceof Player player) {
                            if (!player.isSpectator() && (!player.isCreative() || !player.getAbilities().flying)) {
                                self.getHitPlayers().put(player, vec31);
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
