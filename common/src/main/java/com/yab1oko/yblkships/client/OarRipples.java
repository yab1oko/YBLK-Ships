package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

final class OarRipples {
    private record Eddy(Vec3 point, Vec3 aft, int sign, double start) {}
    private static final ArrayDeque<Eddy> eddies = new ArrayDeque<>();
    private static final Map<Boat,Map<Integer,Float>> strokes = new WeakHashMap<>();
    private static WakeMode mode = WakeMode.EXTERNAL;
    private static java.lang.ref.WeakReference<Object> world = new java.lang.ref.WeakReference<>(null);

    static void tick(Minecraft mc, WakeMode next) {
        if (world.get()!=mc.level || mode!=next || ViewOptions.water==0) {
            eddies.clear();
            strokes.clear();
            world=new java.lang.ref.WeakReference<>(mc.level);
        }
        mode=next;
    }

    static Matrix4f origin(Boat boat, PoseStack pose) {
        if (mode==WakeMode.EXTERNAL || ViewOptions.water==0 || !boat.isInWater() || boat.isUnderWater()
                || boat.distanceToSqr(Minecraft.getInstance().gameRenderer.getMainCamera().getPosition())>1024) return null;
        if (!boat.getPaddleState(0) && !boat.getPaddleState(1)) {
            strokes.remove(boat);
            return null;
        }
        return new Matrix4f(pose.last().pose()).invert();
    }

    // Undo only the incoming camera transform, preserving the actual animated blade pose.
    static void sample(Boat boat,float partial,Matrix4f inverse,PoseStack pose,int side,int slot,float x,float y,float z) {
        if (inverse==null || !boat.getPaddleState(side)) return;
        float phase=boat.getRowingTime(side,partial);
        var previous=strokes.computeIfAbsent(boat,k->new HashMap<>()).put(slot*2+side,phase);
        if (previous==null || previous>=phase || phase-previous>2) return;
        double entry=boat instanceof com.yab1oko.yblkships.rowboat.YblkRowboat || boat.getControllingPassenger() instanceof net.minecraft.world.entity.player.Player ? 4.1 : 1.1;
        if (Math.floor((phase-entry)/(2*Math.PI))==Math.floor((previous-entry)/(2*Math.PI))) return;
        Vector3f p=new Vector3f(x,y,z);
        pose.last().pose().transformPosition(p);
        inverse.transformPosition(p);
        var pos=boat.getPosition(partial).add(p.x,p.y,p.z);
        var level=boat.level();
        var cell=BlockPos.containing(pos.x,boat.getY()+.25,pos.z);
        if (!level.getFluidState(cell).is(FluidTags.WATER)) cell=cell.below();
        var water=level.getFluidState(cell);
        if (!water.is(FluidTags.WATER) || !level.isEmptyBlock(cell.above())) return;
        double surface=cell.getY()+water.getHeight(level,cell)+.027;
        if (mode==WakeMode.PARTICLES) {
            level.addParticle(ParticleTypes.SPLASH,pos.x,surface,pos.z,0,.03,0);
            return;
        }
        if (eddies.size()>=96) eddies.removeFirst();
        Vec3 aft=Vec3.directionFromRotation(0,boat.getViewYRot(partial)).reverse();
        int sign=p.x*aft.z-p.z*aft.x<0 ? -1 : 1;
        eddies.add(new Eddy(new Vec3(pos.x,surface,pos.z),aft,sign,level.getGameTime()+partial));
    }

    static boolean hasEddies() {
        return !eddies.isEmpty();
    }

    static void render(VertexConsumer out,PoseStack pose,double time) {
        while (!eddies.isEmpty() && time-eddies.peek().start>=22) eddies.removeFirst();
        var level=Minecraft.getInstance().level;
        var cell=new BlockPos.MutableBlockPos();
        for (var e:eddies) {
            double t=Math.max(0,(time-e.start)/22);
            Vec3 p=e.point.add(e.aft.scale(.58*t));
            int x0=(int)Math.floor(p.x*16), z0=(int)Math.floor(p.z*16);
            double length=3+6*t, width=2+3*t;
            int extent=(int)Math.ceil(length+width);
            for(int z=-extent;z<=extent;z++) for(int x=-extent;x<=extent;x++) {
                double dx=x0+x+.5-p.x*16, dz=z0+z+.5-p.z*16;
                double along=(dx*e.aft.x+dz*e.aft.z)/length;
                if (Math.abs(along)>1) continue;
                double across=(dx*e.aft.z-dz*e.aft.x)*e.sign/width;
                // Curl the blade wash outward and leave a broken secondary streak inside it.
                double curve=.28+.64*along-.95*along*along;
                double d=Math.min(Math.abs(across-curve),Math.abs(across-curve+.95)*1.8+.22);
                float grain=SurfaceWake.noise(x0+x,z0+z);
                float foam=(float)(1-.62*d-.52*along*along-.42*t+.53*(grain-.5));
                if (foam<.27F) continue;
                double wx=(x0+x)/16., wz=(z0+z)/16.;
                cell.set(wx,p.y-.06,wz);
                if (!level.getFluidState(cell).is(FluidTags.WATER) || !level.isEmptyBlock(cell.above())) continue;
                SurfaceWake.tile(out,pose,0xf000f0,wx,p.y,wz,.0625,foam,(float)((1-t)*Math.min(1,foam*1.45)),
                    net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(level,cell),-1);
            }
        }
    }
}
