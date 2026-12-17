package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Small, broken crests in the normal block particle pass, independent of the trail mesh. */
final class SeaFoam extends TextureSheetParticle {
    private final float phase;
    private final int tint;
    private final double surface;

    SeaFoam(ClientLevel level, Vec3 point, Vec3 drift, boolean spray) {
        super(level, point.x, point.y, point.z);
        setSprite(Minecraft.getInstance().getBlockRenderer().getBlockModel(Blocks.WHITE_WOOL.defaultBlockState()).getParticleIcon());
        surface = point.y;
        tint=SurfaceWake.palette(.51F+random.nextFloat()*.27F,
            net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(level,net.minecraft.core.BlockPos.containing(point)));
        phase = (float)Math.atan2(drift.z,drift.x)+random.nextFloat()*.52F-.26F;
        quadSize = .065F + random.nextFloat()*.09F;
        lifetime = (spray ? 10 : 16) + random.nextInt(8);
        xd = drift.x;
        zd = drift.z;
        yd = spray ? .03 + random.nextDouble()*.024 : .006;
        gravity = spray ? .16F : .025F;
        friction = .92F;
        hasPhysics = false;
    }

    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.TERRAIN_SHEET; }

    @Override public void tick() {
        super.tick();
        if (y < surface) { setPos(x,surface,z); yd=0; gravity=0; }
    }

    @Override public void render(VertexConsumer out, Camera camera, float partial) {
        float t = (age + partial)/lifetime;
        float fade = Math.max(0,1-t*t);
        float radius = quadSize*(.65F+.6F*t);
        Vec3 eye = camera.getPosition();
        double cx = Mth.lerp(partial,xo,x)-eye.x;
        double cy = Mth.lerp(partial,yo,y)-eye.y+OceanMotion.spray(level,x,surface,z);
        double cz = Mth.lerp(partial,zo,z)-eye.z;
        int light = getLightColor(partial);
        float u=sprite.getU0(), v=sprite.getV0(), u1=sprite.getU1(), v1=sprite.getV1();
        double dx=Mth.cos(phase), dz=Mth.sin(phase);
        for (int i=0;i<4;i++) for (int j=0;j<4;j++) {
            double along=radius*(i-2+(j>=2?1:0));
            boolean inner=j==0||j==3;
            double across=radius*((i==0||i==3?0:.5)+(inner?-.5:.5));
            out.addVertex((float)(cx+dx*across-dz*along),(float)(cy+radius*(i==0||i==3?0:.42)),(float)(cz+dz*across+dx*along))
                .setUv(inner?u:u1,j>=2?v:v1)
                .setColor(inner?(tint>>16&255):255,inner?(tint>>8&255):255,inner?(tint&255):255,(int)(212*fade)).setLight(light);
        }
    }
}
