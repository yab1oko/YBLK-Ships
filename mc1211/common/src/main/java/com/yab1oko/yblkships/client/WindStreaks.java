package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.HullCollision;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

final class WindStreaks {
    private static final RenderType AIR=RenderType.entityTranslucent(
        ResourceLocation.fromNamespaceAndPath("minecraft","textures/block/white_concrete.png"));

    static Entity aboard(Minecraft mc) {
        if (mc.player==null || mc.player.isSpectator()) return null;
        Entity ship=mc.player.getRootVehicle();
        if (!(ship instanceof HullCollision.Vessel)) ship=DeckAvatars.support(mc.player);
        return ship instanceof HullCollision.Vessel && ship.isAlive() && ship.level()==mc.level ? ship:null;
    }

    // Grid coordinates in drawing order. The moving window writes the curl, then erases its tail.
    // An open, tapered gust. Its tip curls back without crossing the tail.
    private static final int[][] CURL = {
        {0,0},{1,0},{2,0},{3,0},{4,0},{5,1},{6,1},{7,1},{8,1},{9,1},{10,1},
        {11,1},{12,1},{13,1},{14,1},{15,1},{16,1},{17,1},{18,1},{19,2},{20,3},
        {20,4},{20,5},{19,6},{18,6},{17,6},{16,5},{16,4},{17,4}
    };

    static void render(PoseStack pose,float partial) {
        var mc=Minecraft.getInstance();
        var ship=aboard(mc);
        if (ship==null || !ViewOptions.wind || mc.player.isUnderWater()
                || mc.options.particles().get()==ParticleStatus.MINIMAL) return;
        var wind=DimensionWind.sample(mc.level,ship.blockPosition());
        if (wind.speed()<.1F) return;
        var camera=mc.gameRenderer.getMainCamera().getPosition();
        var flow=Vec3.directionFromRotation(0,wind.yaw());
        var side=new Vec3(flow.z,0,-flow.x);
        var buffers=mc.renderBuffers().bufferSource();
        var out=buffers.getBuffer(AIR);
        var matrix=pose.last();
        double time=ship.tickCount+partial;
        int count=mc.options.particles().get()==ParticleStatus.ALL?8:4;
        for(int i=0;i<count;i++) {
            double cycle=(time+i*17)/97;
            double age=cycle-Math.floor(cycle);
            if (age>.84) continue;
            double lane=(i%2==0?1:-1)*(9.5+(i*7%5)*1.65);
            var origin=mc.player.getPosition(partial).subtract(camera).add(side.scale(lane))
                .add(flow.scale((age-.42)*(10+wind.speed()*13)-1.6))
                .add(0,1.3+(i*3%7)*.49,0);
            double distance=origin.add(flow.scale(1.45)).length();
            if (distance<7) continue;
            double alpha=Math.min(1,(distance-7)/3)*Math.sin(age*Math.PI/.84)*Math.min(.46,.19+.35*wind.speed());
            int head=(int)(age*70);
            for (int j=Math.max(0,head-31);j<=head && j<CURL.length;j++) {
                int[] cell=CURL[j];
                double pixel=.115;
                double phase = age*10 - cell[0]*.39;
                int ripple = (int)Math.round(.78*Math.sin(phase));
                for (int v=0;v<4;v++) {
                    var q=origin.add(flow.scale(pixel*(cell[0]+(v>=2?1:0))))
                        .add(0,pixel*(cell[1]+ripple+(v==1||v==2?1:0)),0);
                    out.addVertex(matrix.pose(),(float)q.x,(float)q.y,(float)q.z)
                        .setColor(235,249,255,(int)(255*alpha*(.88+.12*Math.cos(phase))*(1-(head-j)/36.0))).setUv(.5F,.5F)
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0)
                        .setNormal(matrix,0,1,0);
                }
            }
        }
        buffers.endBatch(AIR);
    }
}
