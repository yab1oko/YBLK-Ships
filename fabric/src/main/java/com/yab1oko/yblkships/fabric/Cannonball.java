package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.physics.HullImpact;
import com.yab1oko.yblkships.physics.HullStrike;
import com.yab1oko.yblkships.drakkar.Brig;
import java.util.HashMap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.Level.ExplosionInteraction;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class Cannonball extends ThrowableItemProjectile implements HullImpact {
    private net.minecraft.world.entity.Entity launchHull;
    private HullStrike.Hit contact;

    @Override public Vec3 contactNormal(net.minecraft.world.entity.Entity hull) {
        return contact!=null && contact.hull()==hull ? contact.normal() : Vec3.ZERO;
    }
    private java.util.UUID originId;

    @Override public net.minecraft.world.entity.Entity launchHull() {
        if (originId != null && (launchHull == null || launchHull.isRemoved())
                && level() instanceof net.minecraft.server.level.ServerLevel server)
            launchHull = server.getEntity(originId);
        return launchHull;
    }
    @Override public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (originId != null) tag.putUUID("LaunchHull",originId);
    }
    @Override public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        launchHull = null;
        originId = tag.hasUUID("LaunchHull") ? tag.getUUID("LaunchHull") : null;
    }

    @Override public void launchedFrom(net.minecraft.world.entity.Entity ship) {
        launchHull = ship;
        originId = ship.getUUID();
    }

    Cannonball(EntityType<? extends Cannonball> type, Level level) {
        super(type, level);
    }

    public void tick() {
        if (!this.level().isClientSide()) {
            Vec3 from = this.position();
            Vec3 to = from.add(this.getDeltaMovement());
            var block = this.level().clip(new ClipContext(from, to, Block.COLLIDER, Fluid.NONE, this));
            Vec3 end = block.getType() == Type.MISS ? to : block.getLocation();
            HullStrike.Hit hit = HullStrike.clip(this.level(), from, end, launchHull() != null ? launchHull : (getOwner() != null ? getOwner() : this));
            if (hit != null) {
                contact = hit;
                this.setPos(hit.point());
                hit.hull().hurt(this.damageSources().explosion(this, this.getOwner()), 10000.0F);
                this.onHit(new EntityHitResult(hit.hull(), hit.point()));
                return;
            }
        }

        super.tick();
        if (level().isClientSide() && !isInWater())
            level().addParticle(net.minecraft.core.particles.ParticleTypes.SMOKE, getX(), getY() + .12, getZ(), 0, .016, 0);
    }

    @Override protected boolean canHitEntity(net.minecraft.world.entity.Entity entity) {
        // Mesh collision has already run. The vanilla boat box must not seal an opening.
        if (entity instanceof com.yab1oko.yblkships.drakkar.WoodenShip hull
                && !com.yab1oko.yblkships.drakkar.TimberCuts.of(hull).isEmpty()) return false;
        return !fromSameShip(entity) && super.canHitEntity(entity);
    }

    protected Item getDefaultItem() {
        return FabricShips.CANNONBALL;
    }

    protected void onHit(HitResult result) {
        super.onHit(result);
        if (!this.level().isClientSide()) {
            Vec3 pos = result.getLocation();
            com.yab1oko.yblkships.drakkar.ShotEffects.burst(level(), pos, pos, com.yab1oko.yblkships.drakkar.ShotEffects.hull(result));
            float radius = (float)Math.min(4.0, this.getDeltaMovement().length() * 2.0);
            // Vanilla adds knockback after hurt(). Capture the incoming motion
            // locally so the correction is restricted to this explosion.
            var before = new HashMap<Brig, Vec3>();
            for (Brig brig : level().getEntitiesOfClass(Brig.class, new AABB(pos, pos).inflate(2 * radius + 1)))
                if (!fromSameShip(brig)) before.put(brig, brig.getDeltaMovement());
            this.level()
                .explode(this, this.damageSources().explosion(this, this.getOwner()), null, pos.x, pos.y, pos.z, radius, false, ExplosionInteraction.MOB);
            before.forEach((brig, previous) -> {
                if (brig.isAlive()) {
                    Vec3 impulse = brig.getDeltaMovement().subtract(previous);
                    brig.setDeltaMovement(previous.add(HullImpact.brigImpulse(impulse)));
                }
            });
            this.discard();
        }
    }
}
