package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.*;
import com.yab1oko.yblkships.physics.HullCollision;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.client.ParticleStatus;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.*;

public final class SeaView {
    public static void foam(com.mojang.blaze3d.vertex.PoseStack pose, float partial) {
        SurfaceWake.render(pose,partial);
        WindStreaks.render(pose,partial);
    }

    public static void tick(Minecraft mc, java.util.function.Predicate<String> installed) {
        WakeMode mode = WakeMode.current(installed);
        if (mode != WakeMode.FOAM || ViewOptions.water==0 || mc.level==null) SurfaceWake.clear();
        else SurfaceWake.prune(mc.level);
        OarRipples.tick(mc,mode);
        if (mc.level!=null && mc.player!=null && !mc.isPaused()) ShipAmbience.tick(mc);
        if (mode == WakeMode.EXTERNAL) return;
        if (mc.level == null || mc.player == null || mc.isPaused() || ViewOptions.water==0) return;
        var setting = mc.options.particles().get();

        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof Boat boat && e instanceof HullCollision.Vessel vessel) || !boat.isInWater()
                || boat.isUnderWater() || e.distanceToSqr(camera)>1024) continue;
            double dx=e.getX()-e.xo, dz=e.getZ()-e.zo;
            if (dx*dx+dz*dz < .000144 && boat.isControlledByLocalInstance()) {
                dx = e.getDeltaMovement().x;
                dz = e.getDeltaMovement().z;
            }
            double speed=Math.hypot(dx,dz);
            if (speed<.012 || speed>1.6) continue;
            var hull=vessel.hull();
            double intensity=ViewOptions.water*Math.min(1,speed*4)*Math.min(1,.45+hull.halfWidth()*.25)
                *(setting==ParticleStatus.ALL ? 1 : .45)*(1-e.distanceToSqr(camera)/1300);
            int plumes = intensity > .06 ? 4 : 0;
            if (plumes <= 0) continue;
            Vec3 ahead=Vec3.directionFromRotation(0,e.getYRot());
            boolean reverse = ahead.x*dx+ahead.z*dz<0;
            if (reverse) ahead=ahead.reverse();
            var line = Waterline.of(e);
            Vec3 side=new Vec3(ahead.z,0,-ahead.x);
            for (int plume=0; plume<plumes; plume++) for (int sign=-1;sign<=1;sign+=2) {
                boolean bow=plume==0;
                double beat = Math.sin(boat.tickCount*.31 + sign*1.1);
                // Start each strip under the model. The two ends differ on asymmetric hulls.
                double bowLength = reverse ? line.stern : line.bow;
                double aftLength = reverse ? line.bow : line.stern;
                double along = switch(plume) {
                    case 0 -> bowLength - .12;
                    case 1 -> -.79 * aftLength;
                    case 2 -> .24 * bowLength;
                    default -> .24 - aftLength;
                };
                double width = switch(plume) {
                    case 0 -> .035;
                    case 1 -> line.beam * (reverse ? .34 : .52);
                    case 2 -> line.beam - .09 + .025*beat;
                    default -> .055;
                };
                Vec3 at=e.position().add(ahead.scale(along)).add(side.scale(sign*width));
                BlockPos pos=BlockPos.containing(at.x,at.y+.3,at.z);
                if (!mc.level.getFluidState(pos).is(FluidTags.WATER)) pos=pos.below();
                for (int step=0; step<2 && mc.level.getFluidState(pos.above()).is(FluidTags.WATER); step++)
                    pos=pos.above();
                var water=mc.level.getFluidState(pos);
                if (!water.is(FluidTags.WATER) || !mc.level.isEmptyBlock(pos.above())) continue;
                double y=pos.getY()+water.getHeight(mc.level,pos);
                if ((mode == WakeMode.PARTICLES || bow && speed>.16 && boat.tickCount%3==0) && setting != ParticleStatus.MINIMAL && speed>.035
                        && mc.level.random.nextFloat() < intensity*1.35) {
                    double spread = bow ? .09 : plume==3 ? .045 : .066;
                    double edge = bow ? .14 : plume==2 ? .11 : .04;
                    if (bow) {
                        double u = mc.level.random.nextDouble()*.76;
                        double setback = bowLength*.67*u;
                        edge += line.beam*Math.sin(u*1.52)+.18;
                        at = at.subtract(ahead.scale(setback));
                    }
                    Vec3 origin = new Vec3(at.x,y+.035,at.z).add(side.scale(sign*edge));
                    Vec3 drift = side.scale(sign*spread).subtract(ahead.scale(speed*.12));
                    mc.particleEngine.add(new SeaFoam(mc.level,origin,drift,bow || plume==2));
                }
                if (mode == WakeMode.PARTICLES) {
                    if (setting != ParticleStatus.MINIMAL && (plume==2 || plume==3) && boat.tickCount%3==0)
                        mc.level.addParticle(ParticleTypes.SPLASH,at.x,y+.02,at.z,side.x*sign*.04,.025,side.z*sign*.04);
                } else SurfaceWake.emit(e, new Vec3(at.x,y+.018,at.z),side.scale(sign),speed*(plume==2 ? .72+.22*beat : plume==3 ? .68 : 1),2*plume+(sign+1)/2);
                if (mode != WakeMode.PARTICLES || setting == ParticleStatus.MINIMAL || (!bow || speed < .25 || boat.tickCount % 4 != 0)) continue;
                mc.level.addParticle(ParticleTypes.SPLASH,
                    at.x,y+.02,at.z,side.x*sign*.07-dx*.16,.035+speed*.13,side.z*sign*.07-dz*.16);

            }
        }
    }

    // Distances from the entity pivot to the wet hull in blocks, excluding spars and rudder.
    record Waterline(double bow, double stern, double beam) {
        static final Waterline BRIG = new Waterline(9.86,9.37,2.78);
        static final Waterline COASTER = new Waterline(6.23,5.62,2.47);
        static final Waterline DRAKKAR = new Waterline(4.56,4.56,1.10);
        static final Waterline LAUNCH = new Waterline(1.95,2.17,.65);
        static final Waterline SLOOP = new Waterline(4.03,3.98,1.21);
        static final Waterline DINGHY = new Waterline(1.52,1.30,.76);

        static Waterline of(Entity boat) {
            if (boat instanceof Brig) return BRIG;
            if (boat instanceof Coaster) return COASTER;
            if (boat instanceof Drakkar) return DRAKKAR;
            if (boat instanceof FishingLaunch) return LAUNCH;
            return boat instanceof com.yab1oko.yblkships.rowboat.YblkRowboat small && small.sloop() ? SLOOP : DINGHY;
        }
    }

    private static Entity owner(Entity entity) {
        return entity instanceof com.yab1oko.yblkships.drakkar.CabinEntrance part ? part.hull() : entity;
    }

    private static java.lang.ref.WeakReference<Entity> paintTarget = new java.lang.ref.WeakReference<>(null);
    private static int paintTick;

    // Bridge brief misses between adjacent deck hit boxes, never a different target.
    private static boolean aimingAt(Minecraft mc, Entity ship) {
        if (mc.hitResult instanceof EntityHitResult hit) {
            Entity hull=owner(hit.getEntity());
            if (paintTarget.get()!=hull) paintTarget=new java.lang.ref.WeakReference<>(hull);
            paintTick=mc.player.tickCount;
            return hull==ship;
        }
        if (mc.hitResult==null || mc.hitResult.getType()!=HitResult.Type.MISS) {
            paintTarget.clear();
            return false;
        }
        return paintTarget.get()==ship && mc.player.tickCount-paintTick<=2;
    }

    static DyeColor accent(Brig brig) {
        var mc=Minecraft.getInstance();
        if (mc.player!=null && mc.screen==null && mc.player.mayBuild() && !mc.player.isSecondaryUseActive()
                && mc.player.getOffhandItem().is(net.minecraft.world.item.Items.BRUSH)
                && mc.player.getMainHandItem().getItem() instanceof DyeItem dye
                && aimingAt(mc,brig)) return dye.getDyeColor();
        return brig.paint();
    }

    static int preview(Entity ship, int current, boolean sail) {
        var mc=Minecraft.getInstance();
        if (mc.player==null || mc.screen!=null || !mc.player.mayBuild()
            || !aimingAt(mc,ship)
            || !(mc.player.getMainHandItem().getItem() instanceof DyeItem dye)) return current;
        if (ship instanceof Brig && !mc.player.isSecondaryUseActive() && mc.player.getOffhandItem().is(net.minecraft.world.item.Items.BRUSH)) return current;
        boolean canvas=mc.player.isSecondaryUseActive() && (ship instanceof Drakkar || ship instanceof Brig);
        return sail==canvas ? dye.getDyeColor().getId() : current;
    }

    public static void draw(Minecraft mc, GuiGraphics g) {
        var player=mc.player;
        if (player==null || mc.screen!=null || mc.options.hideGui) return;
        CrewPanel.draw(mc, g);
        int x=g.guiWidth()/2, y=g.guiHeight()/2;
        if (!player.isSpectator() && player.mayBuild() && mc.options.getCameraType().isFirstPerson()
                && mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof HullCollision.Vessel
                && HullLivery.tool(player.getMainHandItem()))
            ShipHint.draw(g, HullLivery.hint(hit.getEntity(), player));
        if (StayRenderer.bellTarget) ShipHint.prompt(g,34,2);
        if (!player.isScoping()) return;
        Vec3 eye=player.getEyePosition(), end=eye.add(player.getLookAngle().scale(192));
        Vec3 stop=mc.level.clip(new ClipContext(eye,end,ClipContext.Block.VISUAL,ClipContext.Fluid.NONE,player)).getLocation();
        double best=eye.distanceToSqr(stop);
        Entity found=null;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof HullCollision.Vessel vessel) || e==player.getRootVehicle()) continue;
            var h=vessel.hull();
            float yaw=e.getYRot()*Mth.DEG_TO_RAD;
            var box=new AABB(-h.halfWidth(),0,-h.halfLength(),h.halfWidth(),h.height(),h.halfLength());
            Vec3 start=eye.subtract(e.position()).yRot(yaw);
            if (box.contains(start)) continue;
            var hit=box.clip(start,stop.subtract(e.position()).yRot(yaw));
            if (hit.isPresent() && hit.get().distanceToSqr(start)<best) {
                found=e;
                best=hit.get().distanceToSqr(start);
            }
        }
        if (found==null || !player.hasLineOfSight(found)) return;
        var label=found.getType().getDescription().copy();
        if (found.hasCustomName()) label.append(" · ").append(found.getCustomName());
        int bearing=Math.round(Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(eye.x-found.getX(),found.getZ()-eye.z))-player.getYRot()));
        g.drawCenteredString(mc.font,label,x,y+24,0xffefd09c);
        g.drawCenteredString(mc.font,"≈ "+Math.round(player.distanceTo(found))+" m   "+(bearing>0 ? "+" : "")+bearing+"°",x,y+36,0xfffff3c6);
    }
}
