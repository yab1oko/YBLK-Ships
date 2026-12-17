package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yab1oko.yblkships.drakkar.*;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/** One folded sheet around the stem, in vessel coordinates before model scaling. */
final class IronBow {
    private static final RenderType STEEL=RenderType.entityCutoutNoCull(
        ResourceLocation.fromNamespaceAndPath("minecraft","textures/block/anvil.png"));
    private static final double GAUGE=2.0/16;

    // Port half-sections measured on the hull meshes. Each row is y, then (x,z)
    // at the stem edge, shoulder and aft end of the plate.
    // The wooden stem runs from (y,z)=(-11,157) to (43.5,170.08) in model pixels.
    private static double stem(double y) {
        return (157 + .24 * (16*y + 11)) / 16;
    }
    private static final double[][] BRIG={
        {.14,.1875,stem(.14),.22,9.85,1.29,8.25},
        {.93,.1875,stem(.93),.23,9.86,1.55,8.25},
        {1.69,.1875,stem(1.69),.24,9.87,1.66,8.25}};
    private static final double[][] DRAKKAR={
        {.68,.18,3.75,.22,3.38,.55,2.95},
        {1.09,.17,4.41,.30,4.06,.69,3.37},
        {1.56,.17,4.80,.26,4.21,.84,3.41}};
    private static final double[][] COASTER={
        {.78,.16,5.46,.20,5.14,.47,4.65},
        {1.23,.16,6.34,.19,5.80,.75,4.69},
        {1.60,.16,7.23,.19,6.22,1.16,4.96}};
    private static final double[][] LAUNCH={
        {.58,.04,2.50,.10,2.40,.43,1.72},
        {.96,.04,2.50,.13,2.39,.62,1.72},
        {1.32,.04,2.48,.15,2.37,.77,1.72}};
    private static final double[][] SLOOP={
        {.41,.04,4.24,.15,4.02,.45,3.43},
        {.82,.04,4.30,.26,4.02,.64,3.63},
        {1.23,.05,4.37,.34,4.02,.77,3.63}};
    private static final double[][] DINGHY={
        {.15,.025,1.52,.16,1.24,.36,.95},
        {.58,.035,1.54,.22,1.23,.49,.95}};

    static void draw(HullEquipment ship,PoseStack pose,MultiBufferSource buffers,int light) {
        if (!ship.ironBow()) return;
        var rows=ship instanceof Brig?BRIG:ship instanceof Drakkar?DRAKKAR:
            ship instanceof Coaster?COASTER:ship instanceof FishingLaunch?LAUNCH:
            ((YblkRowboat)ship).sloop()?SLOOP:DINGHY;
        var out=buffers.getBuffer(STEEL);
        var matrix=pose.last();
        Vec3[][] sections=new Vec3[rows.length][];
        Vec3[] prev=null;
        for (int i=0;i<rows.length;i++) {
            double[] row=rows[i];
            Vec3[] cur=new Vec3[12];
            for (int j=0;j<6;j++) {
                int col=j<3?2-j:j-3;
                int side=j<3?-1:1;
                Vec3 base=new Vec3(side*row[1+2*col],row[0],row[2+2*col]);
                Vec3 normal=col==0?new Vec3(side*.65,0,1):
                    new Vec3(side*(row[4]-row[6]),0,row[5]-row[3]).normalize();
                cur[j]=base.add(normal.scale(GAUGE));
                cur[j+6]=base.add(normal.scale(-.008));
            }
            for (int j=0;j<5;j++) {
                if (prev!=null) {
                    quad(out,matrix,prev[j],prev[j+1],cur[j+1],cur[j],light,.91F);
                    quad(out,matrix,prev[j+7],prev[j+6],cur[j+6],cur[j+7],light,.39F);
                }
                if(i==0 || i==rows.length-1)
                    quad(out,matrix,cur[j],cur[j+1],cur[j+7],cur[j+6],light,.98F);
            }
            if (prev!=null) for (int end:new int[]{0,5})
                quad(out,matrix,prev[end],prev[end+6],cur[end+6],cur[end],light,.69F);
            sections[i]=cur;
            prev=cur;
        }

        var trim=buffers.getBuffer(RenderType.entityCutoutNoCull(ShipyardHammer.TEXTURE));
        int top=rows.length-1;
        for (int j=0;j<5;j++) {
            edge(trim,matrix,sections[top],sections[top-1],j,true,light);
            edge(trim,matrix,sections[0],sections[1],j,false,light);
        }
    }

    private static void edge(VertexConsumer out,PoseStack.Pose pose,Vec3[] rim,Vec3[] inner,
                             int j,boolean upper,int light) {
        Vec3 a=rim[j], b=rim[j+1];
        Vec3 across=b.subtract(a).normalize();
        Vec3 inward=inner[j].subtract(a).add(inner[j+1].subtract(b)).normalize();
        Vec3 normal=across.cross(inward).normalize().scale(upper?-1:1);
        Vec3 lip=normal.scale(.009);
        if (upper) {
            Vec3 offset=inward.scale(.045);
            quad(out,pose,a.add(lip).add(offset),b.add(lip).add(offset),b.add(lip),a.add(lip),light,.42F);
        }
        double length=a.distanceTo(b);
        if (length<.28) return;
        int count=1+(int)((length-.28)/.56);
        Vec3 u=across.scale(.036), v=normal.cross(across).scale(.036);
        for (int i=0;i<count;i++) {
            double t=count==1?.5:(.14+(length-.28)*i/(count-1))/length;
            Vec3 base=a.lerp(b,t);
            Vec3 center=base.add(inner[j].lerp(inner[j+1],t).subtract(base).normalize()
                .scale(upper?.125:.095)).add(normal.scale(.017));
            Vec3 shadow=center.subtract(v.scale(.34)).subtract(normal.scale(.006));
            quad(out,pose,shadow.subtract(u).subtract(v),shadow.add(u).subtract(v),
                shadow.add(u).add(v),shadow.subtract(u).add(v),light,.11F);
            quad(out,pose,center.subtract(u).subtract(v),center.add(u).subtract(v),
                center.add(u).add(v),center.subtract(u).add(v),light,.58F);
        }
    }

    private static void quad(VertexConsumer out,PoseStack.Pose pose,Vec3 a,Vec3 b,Vec3 c,Vec3 d,int light,float shade) {
        Vec3 normal=b.subtract(a).cross(d.subtract(a)).normalize();
        for (int i=0;i<4;i++) {
            Vec3 p=i==0?a:i==1?b:i==2?c:d;
            ShipVertices.emitColor(out,pose,(float)p.x,(float)p.y,(float)p.z,
                i==0||i==3?0:1,i<2?1:0,(float)normal.x,(float)normal.y,(float)normal.z,
                shade*.92F,shade,shade*1.02F,light);
        }
    }
}
