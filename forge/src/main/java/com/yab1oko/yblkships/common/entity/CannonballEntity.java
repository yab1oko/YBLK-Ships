package com.yab1oko.yblkships.common.entity;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.physics.HullImpact;
import com.yab1oko.yblkships.physics.HullStrike;
import com.yab1oko.yblkships.util.CannonballExplosion;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Explosion.BlockInteraction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraftforge.event.ForgeEventFactory;

public class CannonballEntity extends Projectile implements HullImpact {
    private net.minecraft.world.entity.Entity launchHull;

    @Override public void launchedFrom(net.minecraft.world.entity.Entity ship) {
        launchHull = ship;
    }

    @Override
    public Vec3 nextAirVelocity(Vec3 velocity) {
        return velocity.add(0.0, -0.1, 0.0).scale(0.98);
    }

    public CannonballEntity(EntityType<? extends CannonballEntity> entityType, Level level) {
        super(entityType, level);
    }

    public CannonballEntity(double x, double y, double z, Level level) {
        super((EntityType)YblkShipsEntities.CANNONBALL_ENTITY.get(), level);
        this.moveTo(x, y, z, this.getYRot(), this.getXRot());
        this.reapplyPosition();
    }

    public CannonballEntity(CannonEntity cannonEntity) {
        this(cannonEntity.getX(), cannonEntity.getY(), cannonEntity.getZ(), cannonEntity.level());
        this.shoot(cannonEntity);
    }

    protected void defineSynchedData() {
    }

    protected void onHit(HitResult hitResult) {
        super.onHit(hitResult);
        impact = hitResult;
        this.explode((float)Math.min(this.getDeltaMovement().length() * 2.0, 4.0));
        this.discard();
    }

    public void shoot(CannonEntity cannonEntity) {
        this.setOwner(cannonEntity);
        this.shootFromRotation(cannonEntity, cannonEntity.getXRot(), cannonEntity.getYRot(), 0.0F, com.yab1oko.yblkships.drakkar.ShipHardware.launchSpeed(cannonEntity.powder()), 0.0F);
        if (cannonEntity.isPassenger()) {
            this.setDeltaMovement(this.getDeltaMovement().add(cannonEntity.getRootVehicle().getDeltaMovement()));
        }
    }

    public void tick() {
        Entity owner = this.getOwner();
        if ((owner != null && owner.isRemoved() || !this.level().hasChunkAt(this.blockPosition())) && !this.level().isClientSide) {
            this.discard();
        } else if (this.strikeHull()) {
            return;
        } else {
            super.tick();
            HitResult hitResult = ProjectileUtil.getHitResultOnMoveVector(this, this::canHitEntity);
            if (hitResult.getType() != Type.MISS && !ForgeEventFactory.onProjectileImpact(this, hitResult)) {
                this.onHit(hitResult);
            }

            this.checkInsideBlocks();
            Vec3 movement = this.getDeltaMovement();
            double nextX = this.getX() + movement.x;
            double nextY = this.getY() + movement.y;
            double nextZ = this.getZ() + movement.z;
            ProjectileUtil.rotateTowardsMovement(this, 0.2F);
            float inertia;
            if (this.isInWater()) {
                for (int i = 0; i < 4; i++) {
                    this.level()
                        .addParticle(
                            ParticleTypes.BUBBLE,
                            nextX - movement.x * 0.25,
                            nextY - movement.y * 0.25,
                            nextZ - movement.z * 0.25,
                            movement.x,
                            movement.y,
                            movement.z
                        );
                }

                inertia = 0.8F;
            } else {
                inertia = 0.98F;
            }

            this.setDeltaMovement(this.isInWater() ? movement.add(0.0, -0.1, 0.0).scale(inertia) : this.nextAirVelocity(movement));
            this.level().addParticle(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, nextX, nextY + 0.5, nextZ, 0.0, 0.0, 0.0);
            this.setPos(nextX, nextY, nextZ);
        }
    }

    private boolean strikeHull() {
        if (this.level().isClientSide()) {
            return false;
        }

        Vec3 from = this.position();
        Vec3 to = from.add(this.getDeltaMovement());
        var block = this.level().clip(new ClipContext(from, to, Block.COLLIDER, Fluid.NONE, this));
        Vec3 end = block.getType() == Type.MISS ? to : block.getLocation();
        HullStrike.Hit hit = HullStrike.clip(this.level(), from, end, launchHull != null ? launchHull : (getOwner() != null ? getOwner() : this));
        if (hit == null) {
            return false;
        }

        this.setPos(hit.point());
        impact = new net.minecraft.world.phys.EntityHitResult(hit.hull(), hit.point());
        hit.hull().hurt(this.damageSources().explosion(this, this.getOwner()), 10000.0F);
        this.explode((float)Math.min(this.getDeltaMovement().length() * 2.0, 4.0));
        this.discard();
        return true;
    }

    private HitResult impact;

    protected void explode(float radius) {
        Level level = this.level();
        if (!level.isClientSide()) {
            BlockInteraction blockInteraction = level.getGameRules().getBoolean(GameRules.RULE_TNT_EXPLOSION_DROP_DECAY)
                ? BlockInteraction.DESTROY_WITH_DECAY
                : BlockInteraction.DESTROY;
            CannonballExplosion explosion = new CannonballExplosion(
                level,
                this,
                this.damageSources().explosion(this, this.getOwner()),
                null,
                this.getX(),
                this.getY(0.0625),
                this.getZ(),
                radius,
                false,
                blockInteraction
            );
            if (!ForgeEventFactory.onExplosionStart(level, explosion)) {
                if (impact != null) com.yab1oko.yblkships.drakkar.ShotEffects.burst(level, impact.getLocation(), position(), com.yab1oko.yblkships.drakkar.ShotEffects.hull(impact));
                explosion.explode();
                explosion.finalizeExplosion(true);
                if (level instanceof ServerLevel serverLevel) {
                    if (!explosion.interactsWithBlocks()) {
                        explosion.clearToBlow();
                    }

                    double x = this.getX();
                    double y = this.getY();
                    double z = this.getZ();

                    for (ServerPlayer serverPlayer : serverLevel.players()) {
                        if (serverPlayer.distanceToSqr(x, y, z) < 4096.0) {
                            serverPlayer.connection
                                .send(new ClientboundExplodePacket(x, y, z, radius, explosion.getToBlow(), (Vec3)explosion.getHitPlayers().get(serverPlayer)));
                        }
                    }
                }
            }
        }
    }

    protected boolean canHitEntity(Entity target) {
        if (launchHull != null && target.getRootVehicle() == launchHull) return false;
        if (target.getRootVehicle() instanceof AbstractVehicle && this.getOwner() != null && target.getRootVehicle().is(this.getOwner().getRootVehicle())) {
            return false;
        } else {
            return !target.canBeHitByProjectile() ? false : !this.isPassengerOfSameVehicle(target) && !target.noPhysics;
        }
    }

    public AABB getBoundingBoxForCulling() {
        float bbRadius = 2.0F;
        Vec3 startingPoint = new Vec3(this.getX() - bbRadius, this.getY() - bbRadius, this.getZ() - bbRadius);
        Vec3 endingPoint = new Vec3(this.getX() + bbRadius, this.getY() + bbRadius, this.getZ() + bbRadius);
        return new AABB(startingPoint, endingPoint);
    }

    public void recreateFromPacket(ClientboundAddEntityPacket addEntityPacket) {
        super.recreateFromPacket(addEntityPacket);
        this.setDeltaMovement(addEntityPacket.getXa(), addEntityPacket.getYa(), addEntityPacket.getZa());
    }
}
