package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.WreckChest;
import com.yab1oko.yblkships.util.VanillaWood;
import java.io.IOException;
import java.util.*;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/** The intact ship's quads, batched once per hull and resource reload. Coordinates are in the source model's units. */
final class WreckMesh {
    // Never cut the outside planking. Several originals have only one skin and no interior
    // faces. Remove complete fittings and break the mast beams without opening that skin.
    private record Hull(String file, int deck, int heel) {}
    private static final Hull[] TYPES = {
        new Hull("rowing_dinghy",5,9), new Hull("sailing_sloop",19,-8),
        new Hull("drakkar",8,10), new Hull("coaster",16,-7),
        new Hull("brig",22,7), new Hull("fishing_launch",8,-8)
    };
    private record Key(ResourceLocation texture,boolean painted,boolean detail) {}
    private record Surface(Key key,float[] vertices) {}
    private final List<Surface> surfaces=new ArrayList<>();
    private final Hull hull;
    private static final Set<String> LOST=Set.of("yard_frame","fore_yard","main_yard","jib","sail","yard","cloth",
        "square_rig","yard_brace","trim_line","sheet","jib_sheet","mainsheet","fore","aft",
        "oar_port","oar_starboard","port","starboard","right","left","helm","boarding_ladders",
        "rope_ladder","shield1","shield4","shield7","sheet_pins","trim_gear","cleats");

    private static boolean painted(String part,String texture) {
        return (part.equals("hull")||part.equals("fixed")||part.equals("outer_hull")||part.equals("paintable_hull"))
            && (texture.endsWith("/soft.png")||texture.endsWith("/dark.png")||texture.endsWith("/7.png"));
    }

    static final class Packed {
        float[] data=new float[576];
        int size;
        void vertex(float x,float y,float z,float u,float v,float nx,float ny,float nz,float stain) {
            if (size+9>data.length) data=Arrays.copyOf(data,data.length*2);
            data[size++]=x;data[size++]=y;data[size++]=z;data[size++]=u;data[size++]=v;
            data[size++]=nx;data[size++]=ny;data[size++]=nz;data[size++]=stain;
        }
    }

    WreckMesh(ResourceManager resources,int type) {
        hull=TYPES[type-1];
        var id=ResourceLocation.tryParse("yblk_ships:geometry/"+hull.file()+".json");
        var groups=new LinkedHashMap<Key,Packed>();
        try (var reader=resources.openAsReader(id)) {
            for (var mesh:new Gson().fromJson(reader,DrakkarRenderer.Mesh[].class)) {
                String part=mesh.part(), tex=mesh.texture();
                if (LOST.contains(part) || part.endsWith("_cloth") || part.startsWith("deck_sample")) continue;
                if (tex.endsWith("/3.png") || tex.endsWith("/surface_14.png")) continue;
                if (type==6 && part.equals("net"))continue;
                var batch=DrakkarRenderer.bake(mesh,type==5);
                boolean detail=part.equals("cabin_detail") || part.equals("cabin_trim") || part.startsWith("shield")
                    || part.equals("shelf") || part.equals("trim") && !tex.endsWith("log.png");
                var key=new Key(batch.texture(),painted(part,tex),detail);
                var out=groups.computeIfAbsent(key,k->new Packed());
                float[] v=mesh.vertices(), normals=batch.normals();
                // Only shorten the actual mast beams. Preserve the original top face, grain and
                // connected edges. The cabin, figurehead and bowsprit are separate timbers.
                boolean spar=tex.endsWith("/stripped_oak_log.png") && switch(type) {
                    case 2 -> part.equals("trim");
                    case 3 -> part.equals("fixed") && v.length==360;
                    case 4,5 -> part.equals("fixed") && v.length==100 && v[1]>=0 && Math.abs(v[2])<75;
                    case 6 -> part.equals("mast");
                    default -> false;
                };
                float cap=switch(type){case 2->39;case 3->25;case 4,5->v[2]>0?46:57;default->29;};
                for(int i=0;i<v.length;i+=5) {
                    float x=v[i],y=v[i+1],z=v[i+2];
                    if(spar && y>cap) {
                        y=cap+net.minecraft.util.Mth.clamp(x*1.25F,-4,4);
                    }
                    // Keep the entire shell rigid so the original waterline and
                    // colony anchors stay registered with both sides of the hull.
                    int n=i/20*3;
                    float stain=net.minecraft.util.Mth.clamp((hull.deck()-y+6)/25,0,1);
                    out.vertex(x,y,z,v[i+3],v[i+4],normals[n],normals[n+1],normals[n+2],stain);
                }
            }
        } catch (IOException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Missing ship geometry {}",id,e);
        }
        // A fallen section rests on the deck. Build a closed prism with end grain and tiled
        // long faces (16 texels to the block), instead of leaving open cross-sections.
        if(type!=1) {
            var timber=groups.computeIfAbsent(new Key(ResourceLocation.tryParse("minecraft:textures/block/stripped_oak_log.png"),false,false),k->new Packed());
            var grain=groups.computeIfAbsent(new Key(ResourceLocation.tryParse("minecraft:textures/block/stripped_oak_log_top.png"),false,false),k->new Packed());
            switch(type) {
                case 2 -> beam(timber,grain,-13,23,-22,14,25,30,2);
                case 3 -> beam(timber,grain,-13,13,1,13,17,17,2);
                case 4 -> beam(timber,grain,0,18,44,47,28,8,4);
                case 5 -> beam(timber,grain,-51,37,8,3,26,59,4);
                case 6 -> beam(timber,grain,-11,11,-11,12,16,22,1);
            }
        }
        if(type==4 || type==5 || type==2) {
            // The rope grating is transparent. Close the hold below it with planks
            // so that sand and daylight cannot shine through the wreck.
            var deck=groups.computeIfAbsent(new Key(ResourceLocation.tryParse("minecraft:textures/block/oak_planks.png"),false,false),k->new Packed());
            int a=type==5?-24:type==4?-19:-9, b=type==5?-36:type==4?-28:-8;
            int y=type==5?19:type==4?12:19, end=type==2?23:44;
            for(int x=a;x<-a;x+=16)for(int z=b;z<end;z+=16)for(int j=0;j<4;j++) {
                int dx=j<2?0:Math.min(16,-a-x);
                int dz=j==0||j==3?0:Math.min(16,end-z);
                deck.vertex(x+dx,y,z+dz,dx/16F,dz/16F,0,1,0,1.15F);
            }
        }
        // Detail groups can be hidden at distance, so they must never punch
        // holes in the structural mesh. Preserve genuinely transparent layers.
        var faces=new WreckFaces();
        for(boolean detail:new boolean[]{false,true})groups.forEach((key,data)->{
            if(key.detail!=detail)return;
            String name=key.texture.getPath();
            if(name.endsWith("/soft.png") || name.endsWith("/dark.png") || name.endsWith("/oak_planks.png")
                    || name.endsWith("/stripped_oak_log.png") || name.endsWith("/7.png")
                    || name.endsWith("/4.png") || name.endsWith("/deck.png"))
                faces.filter(data);
        });
        wreckage(type,groups);
        groups.forEach((key,data)->surfaces.add(new Surface(key,Arrays.copyOf(data.data,data.size))));
        surfaces.sort(Comparator.comparing(s->s.key.texture()));

    }

    private static Packed layer(Map<Key,Packed> groups,String block) {
        var key=new Key(ResourceLocation.tryParse("minecraft:textures/block/"+block+".png"),false,false);
        return groups.computeIfAbsent(key,k->new Packed());
    }

    private void wreckage(int type,Map<Key,Packed> groups) {
        Packed oak=layer(groups,"stripped_oak_log"),end=layer(groups,"stripped_oak_log_top");
        Packed dark=layer(groups,"stripped_spruce_log"),split=layer(groups,"stripped_spruce_log_top");
        // Pairs of splintered spars splay out from the broken mast, with different
        // cross-sections and end lengths. They clear the central salvage chest.
        switch(type){
            case 1 -> {
                beam(dark,split,-11,7,-9,4,8,-14,1);
                beam(oak,end,10,9,13,5,7,10,1);
                beam(dark,split,8,7,-16,13,13,-21,1);
            }
            case 2 -> {
                beam(dark,split,-1,31,-24,23,26,-43,2);
                beam(oak,end,1,25,-25,6,46,-28,1);
                beam(oak,end,0,23,42,-19,33,23,2);
                beam(dark,split,15,24,-31,25,32,-26,1);
            }
            case 3 -> {
                beam(oak,end,1,15,0,-12,16,-24,2);
                beam(dark,split,-2,18,-1,-5,31,-4,1);
                beam(dark,split,-9,12,-27,8,14,-20,1);
            }
            case 4,5 -> {
                int aft=type==5?-44:-39, fore=type==5?59:46;
                int deck=type==5?23:17, reach=type==5?57:43;
                int peak=type==5?66:59;
                beam(dark,split,1,49,aft,reach,deck+12,aft+23,4);
                beam(oak,end,0,39,aft,-6,peak,aft-6,2);
                beam(oak,end,3,38,aft+1,13,peak-8,aft+8,1);
                beam(dark,split,-1,37,fore,-7,54,fore+4,2);
                beam(dark,split,0,34,fore,-reach,deck+9,fore+31,3);
                beam(oak,end,-reach+9,deck+7,fore+17,-reach-3,deck+19,fore+34,2);
                // A dislodged yard and a ragged remnant of sail caught on it.
                int foot=deck+14;
                beam(oak,end,12,51,aft-3,reach+9,foot,aft+19,2);
                Packed cloth=layer(groups,"white_wool");
                // One texel per model unit. Each torn thread shares the adjoining
                // edge of its neighbour, including across the texture repeat.
                int[] edge={20,21,19,18,19,16,10,8,14,16,15,14,13,13,10,9,10,7,5,0,3,7,9,8,7,7,6,5,4,4,2,4,5,3,2,1};
                for(int strip=0;strip<reach-4;strip++){
                    int h=edge[strip*edge.length/(reach-4)];
                    for(int t=0;t<h;t+=16)for(int j=0;j<4;j++){
                        float u=j<2?0:1,v=j==0||j==3?0:Math.min(h-t,16);
                        float f=(strip+u)/(reach-3);
                        cloth.vertex(12+(reach-3)*f,51-(51-foot)*f-t-v,aft-3+22*f+(t+v)*.35F,
                            (strip%16+u)/16F,v/16F,.4F,.2F,-.85F,.2F+(t+v)/28F);
                    }
                }
            }
            case 6 -> {
                beam(dark,split,12,25,23,-14,16,5,2);
                beam(oak,end,12,22,22,9,34,25,1);
                beam(oak,end,11,11,-18,-8,17,-22,1);
            }
        }
    }

    private static void beam(Packed side,Packed end,int x,int y,int z,int x2,int y2,int z2,int r) {
        var base=new org.joml.Vector3f(x,y,z);
        var axis=new org.joml.Vector3f(x2-x,y2-y,z2-z);
        float length=axis.length();
        axis.normalize();
        var a=new org.joml.Vector3f(axis).cross(0,1,0).normalize();
        var b=new org.joml.Vector3f(axis).cross(a);
        var normals=new org.joml.Vector3f[]{a,b,new org.joml.Vector3f(a).negate(),new org.joml.Vector3f(b).negate()};
        var point=new org.joml.Vector3f();
        for(int face=0;face<4;face++){
            var n=normals[face];
            for(int d=0;d<length;d+=16)for(int j=0;j<4;j++) {
                float u=j<2?0:2*r,v=(j==0||j==3)?0:Math.min(length-d,16);
                point.set(base).fma(d+v,axis).fma(r,n).fma(u-r,normals[(face+1)%4]);
                side.vertex(point.x,point.y,point.z,u/16,v/16,n.x,n.y,n.z,.34F);
            }
        }
        for(int sign:new int[]{-1,1})for(int j=0;j<4;j++) {
            float u=j<2?-r:r,v=(j==0||j==3)?-r:r;
            point.set(base).fma(sign<0?0:length,axis).fma(u,a).fma(v,b);
            end.vertex(point.x,point.y,point.z,(8+u)/16,(8+v)/16,sign*axis.x,sign*axis.y,sign*axis.z,.42F);
        }
    }
    void draw(WreckChest entity,float yaw,PoseStack pose,MultiBufferSource buffers,int light,boolean distant,HullGrowthRenderer coat) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees((entity.hull()<=2?180:0)-yaw));
        float list=hull.heel()*.25F;
        pose.mulPose(Axis.ZP.rotationDegrees(list));
        pose.mulPose(Axis.XP.rotationDegrees(entity.natural()?1:0));
        float unit=entity.hull()==3?.09375F:.0625F;
        pose.scale(unit,unit,unit);
        int sand = switch (entity.hull()) { case 1 -> 6; case 3 -> 7; case 6 -> 7; default -> 0; };
        pose.translate(0,sand-hull.deck(),0);
        var wood=VanillaWood.byName(entity.timber());
        float[] dye=entity.paint()<0?null:net.minecraft.world.item.DyeColor.byId(entity.paint()).getTextureDiffuseColors();
        boolean natural=entity.natural();
        var matrix=pose.last();
        for(var surface:surfaces) {
            var key=surface.key();
            if(distant && key.detail())continue;
            var out=buffers.getBuffer(RenderType.entityCutoutNoCull(ShipWood.select(key.texture(),wood)));
            float[] v=surface.vertices();
            boolean tinted=dye!=null&&key.painted();
            float red=tinted?.33F+.67F*dye[0]:1,green=tinted?.33F+.67F*dye[1]:1,blue=tinted?.33F+.67F*dye[2]:1;
            for(int i=0;i<v.length;i+=9) {
                // Marine growth follows the original plank grain without changing the UV layout.
                float stain=v[i+8];
                float moss=natural?.08F+.14F*stain:.05F+.08F*stain;
                ShipVertices.emitColor(out,matrix,v[i],v[i+1],v[i+2],v[i+3],v[i+4],v[i+5],v[i+6],v[i+7],
                    red*(1-.53F*moss),green*(1-.14F*moss),blue*(1-.24F*moss),light);
            }
        }
        if(coat!=null) {
            // Undo the model-to-block transform. These are the same baseline
            // heights used by the living vessel renderers before their scale.
            float scale=1/unit;
            pose.scale(scale,scale,scale);
            float baseline=switch(entity.hull()){case 3->.32F;case 4->1.05F;case 6->.54F;default->0;};
            pose.translate(0,-baseline,0);
            coat.drawEncrusted(entity,wood.getSerializedName(),pose,buffers,light);
        }
        pose.popPose();
    }
}
