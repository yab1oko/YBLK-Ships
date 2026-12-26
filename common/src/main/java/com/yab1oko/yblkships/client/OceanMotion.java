package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import net.minecraft.util.Mth;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.Level;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** Client-side bridge. The optional ocean mixin supplies these methods from Physics Mod. */
public final class OceanMotion {
    public interface Surface {
        double calculateYOffset(double x,double y,double z);
        float getOceanTime();
    }

    private static WeakReference<Surface> ocean=new WeakReference<>(null);
    private static WeakReference<Level> world=new WeakReference<>(null);
    private static long seen;
    private static final WeakHashMap<Entity,Trim> hulls=new WeakHashMap<>();

    private static Surface current(Level level) {
        return level==world.get() && level.getGameTime()-seen<=1 ? ocean.get() : null;
    }

    static boolean active(Boat boat) {
        Trim trim=hulls.get(boat);
        return trim!=null && current(boat.level())!=null && trim.tick==boat.tickCount;
    }

    public static boolean transform(Surface sea,Level level,Entity entity,Matrix4f pose,Matrix3f normal,
                                    double x,double y,double z,float partial) {
        if (sea.getOceanTime()<=0 || !level.isClientSide) return false;
        if (world.get()!=level || ocean.get()!=sea) {
            world=new WeakReference<>(level);
            ocean=new WeakReference<>(sea);
            hulls.clear();
        }
        seen=level.getGameTime();
        Entity root=vessel(entity);
        if (!(root instanceof Boat boat && boat instanceof HullCollision.Vessel)
                || !boat.isInWater() || boat.isUnderWater()) return false;
        Trim trim=hulls.computeIfAbsent(boat,b->new Trim());
        trim.update(sea,boat,partial);
        // Rotate the entire assembly around the same point, even when rendering a passenger.
        Vec3 delta=boat.getPosition(partial).subtract(entity.getPosition(partial));
        float px=(float)(x+delta.x), py=(float)(y+delta.y), pz=(float)(z+delta.z);
        pose.translate(px,py+trim.lift,pz).rotate(trim.rotation).translate(-px,-py,-pz);
        normal.rotate(trim.rotation);
        return true;
    }

    private static Entity vessel(Entity e) {
        if (e instanceof CabinEntrance part) return part.hull();
        if (e instanceof net.minecraft.world.entity.LivingEntity && !e.isPassenger()) {
            Entity deck=DeckAvatars.support(e);
            if (deck!=null) return deck;
        }
        return e.getRootVehicle();
    }

    // Physics Mod already moved the camera by the viewer's point sample. Follow the eye
    // around the hull pivot, leaving mouse rotation and third-person zoom untouched.
    private static java.lang.reflect.Method eyeOffset;
    public static Vec3 cameraShift(Entity viewer,float partial) {
        Surface sea=current(viewer.level());
        if (sea==null || !(vessel(viewer) instanceof Boat boat && boat instanceof HullCollision.Vessel)
                || !boat.isInWater() || boat.isUnderWater()) return Vec3.ZERO;
        try {
            if (eyeOffset==null) eyeOffset=Class.forName("net.diebuddies.physics.ocean.EntityOcean")
                    .getMethod("getPhysicsYOffset",float.class);
            double applied=(double)eyeOffset.invoke(viewer,partial);
            Trim trim=hulls.computeIfAbsent(boat,b->new Trim());
            trim.update(sea,boat,partial);
            Vec3 delta=viewer.getEyePosition(partial).subtract(trim.origin);
            var rotated=trim.rotation.transform(new org.joml.Vector3f((float)delta.x,(float)delta.y,(float)delta.z));
            return new Vec3(rotated.x-delta.x, trim.lift+rotated.y-delta.y-applied, rotated.z-delta.z);
        } catch (ReflectiveOperationException | LinkageError incompatible) {
            return Vec3.ZERO;
        }
    }

    // Depth-only lid, inset from the wet outline. Never write colour or alter fluid blocks.
    static void protectDeck(Boat boat,VertexConsumer out,Matrix4f matrix,float[][] deck) {
        if (!active(boat)) return;
        float crest=hulls.get(boat).lid*16;
        for(int i=1;i<deck.length;i++) {
            float[] a=deck[i-1], b=deck[i];
            float ya=Math.max(crest,a[2]+1),yb=Math.max(crest,b[2]+1);
            out.vertex(matrix,-a[1],ya,a[0]).endVertex();
            out.vertex(matrix,-b[1],yb,b[0]).endVertex();
            out.vertex(matrix,b[1],yb,b[0]).endVertex();
            out.vertex(matrix,a[1],ya,a[0]).endVertex();
        }
    }

    static void protect(Boat boat,VertexConsumer out,Matrix4f matrix,float[][] outline,float unit,float base) {
        if (!active(boat)) return;
        float y=(hulls.get(boat).lid-base)/unit;
        if (y<=0) return;
        for(int i=1;i<outline.length;i++) {
            float[] a=outline[i-1], b=outline[i];
            float wa=a[1]*.90F,wb=b[1]*.90F;
            out.vertex(matrix,-wa,y,a[0]).endVertex();
            out.vertex(matrix,-wb,y,b[0]).endVertex();
            out.vertex(matrix,wb,y,b[0]).endVertex();
            out.vertex(matrix,wa,y,a[0]).endVertex();
        }
    }

    private static double sample(Surface sea,double x,double y,double z) {
        double h=sea.calculateYOffset(x,y,z);
        return Double.isFinite(h) ? Mth.clamp(h,-16,16) : 0;
    }

    private static final class Trim {
        final Quaternionf rotation=new Quaternionf();
        final double[] heights=new double[65];
        int tick=-1;
        double last=-1;
        float lift, pitch, roll, lid;
        Vec3 origin=Vec3.ZERO;

        void update(Surface sea,Boat boat,float partial) {
            double now=boat.tickCount+(double)partial;
            if (now==last) return;
            Vec3 p=boat.getPosition(partial);
            double dt=now-last;
            boolean snap=last<0 || dt<0 || dt>5 || p.distanceToSqr(origin)>16;
            last=now;
            tick=boat.tickCount;
            origin=p;
            var line=SeaView.Waterline.of(boat);
            double length=(line.bow()+line.stern())*.5;
            double beam=line.beam();
            float yaw=-Mth.rotLerp(partial,boat.yRotO,boat.getYRot())*Mth.DEG_TO_RAD;
            double sin=Mth.sin(yaw),cos=Mth.cos(yaw);
            // Least-squares water plane across 13 stations and five transverse samples.
            // A narrow crest under one corner cannot dictate the angle of the whole ship.
            double sum=0,sx=0,sz=0,xx=0,zz=0;
            int n=0;
            for(int i=-6;i<=6;i++) for(int j=-2;j<=2;j++) {
                double z=i*length*.15, x=j*beam*(.45-.005*i*i);
                double h=sample(sea,p.x+cos*x+sin*z,p.y,p.z-sin*x+cos*z);
                heights[n++]=h;
                sum+=h;
                sx+=x*h; sz+=z*h; xx+=x*x; zz+=z*z;
            }
            double inertia=Math.min(1,length/9);
            double maxPitch=Math.toRadians(10-6*inertia),maxRoll=Math.toRadians(13-8*inertia);
            if (DeckAvatars.onDeck(boat)) {
                maxPitch*=.35;
                maxRoll*=.35;
            }
            double gain=snap?1:-Math.expm1(-dt/(1.6+3.4*inertia));
            double targetPitch=Mth.clamp(-Math.atan(sz/zz),-maxPitch,maxPitch);
            double targetRoll=Mth.clamp(Math.atan(sx/xx),-maxRoll,maxRoll);
            pitch+=(targetPitch-pitch)*gain;
            roll+=(targetRoll-roll)*gain;
            rotation.rotationY(yaw).rotateX(pitch).rotateZ(roll).rotateY(-yaw);

            // Reserve freeboard for a passing crest. Release the extra lift gradually.
            double peak=-Double.MAX_VALUE;
            n=0;
            for(int i=-6;i<=6;i++) for(int j=-2;j<=2;j++) {
                double z=i*length*.15, x=j*beam*(.45-.005*i*i);
                peak=Math.max(peak,heights[n++]+z*Math.sin(pitch)-x*Math.sin(roll));
            }
            double freeboard=Math.min(.76,.15+.078*length);
            double mean=sum/n;
            double target=Math.max(mean,peak-freeboard);
            lift=(float)Math.max(peak-freeboard-.08, lift+(target-lift)*(snap?1:-Math.expm1(-dt/1.7)));
            var cell=boat.blockPosition();
            var water=boat.level().getFluidState(cell);
            double still=cell.getY()+water.getHeight(boat.level(),cell)-p.y;
            lid=(float)(still+Math.max(0,peak-lift)+.13);
        }
    }

    // Reuse a half-block lattice for all foam corners during a render pass.
    private static final double[] values=new double[16384];
    private static final int[] xs=new int[values.length],zs=new int[values.length],stamp=new int[values.length];
    private static int frame,layer;
    private static Surface field;

    static void beginFoam(Level level) {
        field=current(level);
        frame++;
        layer=Integer.MIN_VALUE;
    }

    static boolean hasFoamWaves() { return field != null; }

    static void endFoam() { field=null; }

    private static double node(int x,int z,double y) {
        int i=(x&127)+((z&127)<<7);
        if (stamp[i]!=frame || xs[i]!=x || zs[i]!=z) {
            xs[i]=x;zs[i]=z;stamp[i]=frame;
            values[i]=sample(field,x*.5,y,z*.5);
        }
        return values[i];
    }

    static double foam(double x,double y,double z) {
        if (field==null) return 0;
        if (layer!=Mth.floor(y)) { layer=Mth.floor(y); frame++; }
        int a=Mth.floor(x*2),b=Mth.floor(z*2);
        double u=x*2-a,v=z*2-b;
        return Mth.lerp(v,Mth.lerp(u,node(a,b,y),node(a+1,b,y)),
                Mth.lerp(u,node(a,b+1,y),node(a+1,b+1,y)))+.025;
    }

    static double spray(Level level,double x,double y,double z) {
        Surface sea=current(level);
        return sea==null ? 0 : sample(sea,x,y,z);
    }
}
