package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayDeque;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.*;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import static java.lang.Math.*;

/** One particle keeps all stages synchronized even under particle pressure. */
public final class ImpactBurst extends TextureSheetParticle {
    private record Match(long tick, Vec3 point) {}
    private static final WeakHashMap<ClientLevel, ArrayDeque<Match>> pending = new WeakHashMap<>();

    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {
        public Particle createParticle(SimpleParticleType type, ClientLevel world, double x, double y, double z,
                                       double dx, double dy, double dz) {
            var burst = new ImpactBurst(world, x, y, z, sprites);
            var queue = pending.computeIfAbsent(world, key -> new ArrayDeque<>());
            while (queue.size() >= 32) queue.removeFirst();
            queue.addLast(new Match(world.getGameTime(), new Vec3(x+dx, y+dy, z+dz)));
            return burst;
        }
    }

    public static boolean consumeMatch(double x, double y, double z) {
        ClientLevel world = Minecraft.getInstance().level;
        var queue = pending.get(world);
        if (queue == null) return false;
        for (var it = queue.iterator(); it.hasNext();) {
            Match match = it.next();
            if (world.getGameTime() - match.tick > 1) it.remove();
            else if (match.point.distanceToSqr(x,y,z) < 1e-5) {
                it.remove();
                return true;
            }
        }
        return false;
    }

    private record Ray(double x, double y, double size, double life, double spin) {}
    private final Ray[] clouds = new Ray[14], sparks = new Ray[32];
    private final TextureAtlasSprite[] masks = new TextureAtlasSprite[5];
    private final Vector3f right = new Vector3f(), up = new Vector3f(), origin = new Vector3f(), normal = new Vector3f();

    private ImpactBurst(ClientLevel world, double x, double y, double z, SpriteSet sprites) {
        super(world,x,y,z);
        lifetime = 70;
        hasPhysics = false;
        setBoundingBox(new AABB(x-6,y-4,z-6,x+6,y+8,z+6));
        for (int i=0; i<masks.length; i++) masks[i] = sprites.get(i,4);
        for (int i=0; i<clouds.length; i++) {
            double a = (i+random.nextDouble()*.65)*2*PI/clouds.length;
            double d = .6+random.nextDouble()*1.6;
            clouds[i] = new Ray(cos(a)*d, sin(a)*d*.78, .65+random.nextDouble()*.64,
                32+random.nextInt(19), random.nextDouble()-.5);
        }
        for (int i=0; i<sparks.length; i++) {
            double a = (i+random.nextDouble())*2*PI/sparks.length;
            double d = 2+random.nextDouble()*3.6;
            sparks[i] = new Ray(cos(a)*d, sin(a)*d*.85+1, .4+random.nextDouble()*.6,
                10+random.nextInt(16), a);
        }
    }

    public void tick() { if (++age >= lifetime) remove(); }
    public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }
    private static double unit(double v) { return max(0,min(1,v)); }

    @Override public void render(VertexConsumer out, Camera camera, float partial) {
        Vec3 eye = camera.getPosition();
        origin.set((float)(x-eye.x),(float)(y-eye.y),(float)(z-eye.z));
        right.set(1,0,0).rotate(camera.rotation());
        up.set(0,1,0).rotate(camera.rotation());
        normal.set(camera.getLookVector()).negate();
        double t = age+partial;
        double spread = 1-exp(-t*.24);
        for (Ray r : clouds) {
            double k = t/(r.life + 20);
            if (k>=1) continue;
            double w = r.size*(.24+.85*spread+.38*k);
            double u = r.x*(spread+.24*k)+r.spin*k;
            double v = r.y*spread + t*(.026+.032*r.size);
            double alpha = unit((1-k)*1.8);
            quad(out,0,u,v,w,w,r.spin*k,0x39343a,alpha);
            quad(out,0,u-.06*w,v+.18*w,.87*w,.86*w,r.spin*k,0x948987,alpha*(.55+.45*k));
        }
        double hot = unit(1-t/17);
        if (hot>0) {
            quad(out,2,0,t*.055,4,4,0,0xff6821,hot);
            for (Ray r : clouds) {
                double size = (.38+spread)*r.size*unit((r.life*.34-t)/7);
                double u = r.x*spread*.81, v = r.y*spread*.85+t*.062;
                quad(out,1,u,v,size,size,r.spin,0xe04413,.97);
                quad(out,0,u*.92,v,.82*size,.84*size,r.spin,0xff981a,1);
                quad(out,1,u*.85,v,.6*size,.6*size,r.spin,0xffea70,hot*1.6);
            }
            double core = hot*(1.1+spread);
            quad(out,1,0,t*.055,core,core,t*.08,0xffef87,hot*1.7);
            quad(out,2,0,0,3,3,0,0xfffadb,hot);
        }
        if (t<10) {
            double ring = .65+4.4*(1-exp(-t*.21));
            quad(out,3,0,0,ring,ring,0,0xffedbe,1-t*.1);
        }
        if (t<5) {
            double flash = 1-t*.2;
            quad(out,4,0,0,5*flash,.34,0,0xfffaca,flash);
            quad(out,4,0,0,3*flash,.24,PI/2,0xffffff,flash);
        }
        for (Ray r : sparks) {
            double k = t/r.life;
            if (k>=1) continue;
            double u = r.x*spread, v = r.y*spread-.004*t*t;
            double a = atan2(r.y*.24*(1-spread)-.008*t, r.x*.24*(1-spread));
            double w = r.size*(.08+.82*(1-spread));
            quad(out,4,u,v,w,.086*r.size,a,0xff7219,2*(1-k));
            quad(out,4,u,v,w*.82,.05*r.size,a,0xfff4a0,1-k*k);
        }
    }

    // Advance each layer slightly toward the camera to avoid depth ties.
    private void quad(VertexConsumer out, int index, double x, double y, double w, double h,
                      double angle, int rgb, double alpha) {
        if (alpha<.05 || w<.025) return;
        origin.fma(.0009f,normal);
        TextureAtlasSprite sprite = masks[index];
        double c = cos(angle), s = sin(angle);
        for (int i=0;i<4;i++) {
            double a = i<2 ? -w : w, b = i==1 || i==2 ? h : -h;
            float u = (float)(x+a*c-b*s), v = (float)(y+a*s+b*c);
            out.addVertex(origin.x+right.x*u+up.x*v,origin.y+right.y*u+up.y*v,origin.z+right.z*u+up.z*v)
                .setUv(a<0?sprite.getU1():sprite.getU0(),b<0?sprite.getV1():sprite.getV0())
                .setColor(rgb>>16,(rgb>>8)&255,rgb&255,(int)(255*unit(alpha))).setLight(15728880);
        }
    }
}
