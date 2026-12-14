package com.yab1oko.yblkships.physics;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** Shared descent, seabed contact and render interpolation for all working anchors. */
public final class AnchorGear {
    private float oldAnchorTravel, anchorTravel, anchorSpeed;
    private boolean groundedAnchor;

    public boolean holding() { return groundedAnchor; }
    public float travel(float partial) { return Mth.lerp(partial, oldAnchorTravel, anchorTravel); }

    public void restore(Entity ship, float travel, EntityDataAccessor<Float> rodeKey, EntityDataAccessor<Boolean> bottomKey) {
        oldAnchorTravel = anchorTravel = Mth.clamp(travel,0F,64F);
        anchorSpeed = 0;
        groundedAnchor = false;
        ship.getEntityData().set(rodeKey, anchorTravel);
        ship.getEntityData().set(bottomKey, false);
    }

    public void advance(Entity ship, boolean down, Vec3 from, EntityDataAccessor<Float> rodeKey, EntityDataAccessor<Boolean> bottomKey) {
        this.oldAnchorTravel = this.anchorTravel;
        if (ship.level().isClientSide) {
            groundedAnchor = ship.getEntityData().get(bottomKey);
            float sent = ship.getEntityData().get(rodeKey);
            anchorTravel = ship.tickCount <= 2 || Math.abs(sent - anchorTravel) > 1 ? sent : Mth.lerp(.65F, anchorTravel, sent);
            return;
        }
        boolean floor = false;
        float goal = 0.0F;
        if (down) {
            BlockHitResult bottom = ship.level()
                .clip(new ClipContext(from, new Vec3(from.x, ship.level().getMinBuildHeight(), from.z), Block.COLLIDER, Fluid.NONE, ship));
            float depth = (float)Math.max(0.0, from.y - bottom.getLocation().y);
            floor = bottom.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && depth <= 64F;
            goal = Math.min(64F, depth);
        }

        float distance = Math.abs(goal - this.anchorTravel);
        float desiredSpeed = (goal > this.anchorTravel ? 0.074F : 0.054F) * Mth.clamp(distance / 1.5F, 0.14F, 1.0F);
        this.anchorSpeed = Mth.approach(this.anchorSpeed, distance == 0.0F ? 0.0F : desiredSpeed, 0.004F);
        this.anchorTravel = Mth.approach(this.anchorTravel, goal, this.anchorSpeed);
        groundedAnchor = down && floor && anchorTravel >= goal - (groundedAnchor ? .25F : .02F);
        ship.getEntityData().set(bottomKey, groundedAnchor);
        if (ship.getEntityData().get(rodeKey) != anchorTravel) ship.getEntityData().set(rodeKey, anchorTravel);
    }

}
