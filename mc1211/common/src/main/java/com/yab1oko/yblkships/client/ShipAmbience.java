package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.*;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;

final class ShipAmbience {
    private enum Voice {
        LAP("lap",96,.175F), CREAK("creak",210,.125F), ROPE("rope",220,.08F), CANVAS("canvas",140,.13F), WIND("wind",245,.08F);
        final SoundEvent event;
        final int delay;
        final float volume;
        int wait;
        Voice(String key,int delay,float volume) {
            event=SoundEvent.createVariableRangeEvent(ResourceLocation.fromNamespaceAndPath("yblk_ships","ship."+key));
            this.delay=delay;
            this.volume=volume;
            wait=delay/2;
        }
    }

    private static boolean sailing(Boat boat) {
        if (boat instanceof Brig b) return b.sailDeployment(1)>.15 || b.jibDeployment(1)>.15;
        if (boat instanceof Coaster c) return c.sailDeployment(1)>.15 || c.jibDeployment(1)>.15;
        if (boat instanceof Drakkar d) return d.sailDeployment(1)>.15;
        if (boat instanceof FishingLaunch l) return l.fold(1)<.85;
        return boat instanceof YblkRowboat r && r.sloop() && (r.sailSet() || r.jibSet());
    }

    // Shared cooldowns keep a crowded harbour as quiet as a single vessel.
    static void tick(Minecraft mc) {
        var level=mc.level;
        var ear=mc.gameRenderer.getMainCamera().getPosition();
        var random=level.random;
        for (Voice v:Voice.values()) {
            if (--v.wait>0) continue;
            v.wait=14;
            if (v==Voice.WIND) {
                var ship=WindStreaks.aboard(mc);
                if (ship==null || mc.player.isUnderWater()) continue;
                var gust=com.yab1oko.yblkships.physics.DimensionWind.sample(level,ship.blockPosition());
                if (gust.speed()<.12F) continue;
                var upwind=ear.subtract(Vec3.directionFromRotation(0,gust.yaw()).scale(3));
                level.playLocalSound(upwind.x,upwind.y,upwind.z,v.event,SoundSource.AMBIENT,
                    v.volume*Math.min(1,.32F+gust.speed()),1.12F+random.nextFloat()*.1F,false);
                v.wait=v.delay+random.nextInt(90);
                return;
            }
            double distance=225;
            Boat nearest=null;
            for (var entity:level.entitiesForRendering()) {
                if (!(entity instanceof Boat b && b instanceof HullCollision.Vessel)
                    || !b.isInWater() || b.isUnderWater() || b.distanceToSqr(ear)>=distance) continue;
                if ((v==Voice.CANVAS || v==Voice.ROPE) && !sailing(b)) continue;
                nearest=b;
                distance=b.distanceToSqr(ear);
            }
            if (nearest==null) continue;
            var line=SeaView.Waterline.of(nearest);
            Vec3 forward=Vec3.directionFromRotation(0,nearest.getYRot());
            double side=v==Voice.LAP ? line.beam()*(random.nextBoolean()?1:-1) : 0;
            double height=v==Voice.CANVAS ? 3 : v==Voice.ROPE ? 2 : .25;
            Vec3 at=nearest.position().add(forward.scale((random.nextDouble()-.5)*line.bow()))
                    .add(side*forward.z,height,-side*forward.x);
            float wind=level.getRainLevel(1)*.3F;
            float motion=(float)Math.min(1,Math.hypot(nearest.getX()-nearest.xo,nearest.getZ()-nearest.zo)*4);
            float activity=wind+(v==Voice.LAP || v==Voice.CANVAS ? motion*.48F : 0);
            float pitch=(float)(1.02-Math.min(.09,line.bow()*.012)+random.nextFloat()*.06);
            level.playLocalSound(at.x,at.y,at.z,v.event,SoundSource.AMBIENT,v.volume*(.8F+activity),pitch,false);
            v.wait=(int)(v.delay*(1+random.nextFloat())/(1+activity));
            return;
        }
    }
}
