package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.physics.HullImpact;
import com.yab1oko.yblkships.physics.HullStrike;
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

    @Override public void launchedFrom(net.minecraft.world.entity.Entity ship) {
        launchHull = ship;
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
            HullStrike.Hit hit = HullStrike.clip(this.level(), from, end, launchHull != null ? launchHull : (getOwner() != null ? getOwner() : this));
            if (hit != null) {
                this.setPos(hit.point());
                hit.hull().hurt(this.damageSources().explosion(this, this.getOwner()), 10000.0F);
                this.onHit(new EntityHitResult(hit.hull(), hit.point()));
                return;
            }
        }

        super.tick();
    }

    @Override protected boolean canHitEntity(net.minecraft.world.entity.Entity entity) {
        return (launchHull == null || entity.getRootVehicle() != launchHull) && super.canHitEntity(entity);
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
            this.level()
                .explode(this, this.damageSources().explosion(this, this.getOwner()), null, pos.x, pos.y, pos.z, radius, false, ExplosionInteraction.MOB);
            this.discard();
        }
    }
}
