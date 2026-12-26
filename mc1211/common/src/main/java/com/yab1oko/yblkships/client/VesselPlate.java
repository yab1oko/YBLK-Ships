package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.joml.Matrix3f;
import org.joml.Vector3f;

/** Project the same quads as the vessel renderer. All three elevations share their frame of reference. */
final class VesselPlate {
    private record Face(ResourceLocation texture,float[] uv,float[] points,float nx,float ny,float nz,int dye) {}
    private final List<Face> faces=new ArrayList<>();
    private final boolean reverse;
    VesselPlate(String name) {
        reverse=name.equals("rowing_dinghy")||name.equals("sailing_sloop");
        var location=ResourceLocation.tryParse("yblk_ships:geometry/"+name+".json");
        try(var in=Minecraft.getInstance().getResourceManager().openAsReader(location)) {
            for(var mesh:new Gson().fromJson(in,DrakkarRenderer.Mesh[].class)) {
                String part=mesh.part(), tex=mesh.texture();
                if(part.equals("yard_frame")||part.startsWith("deck_sample")||part.equals("clear_pane")) continue;
                float[] v=mesh.vertices();
                // Coaster yards and lines also use square_rig. Only the linen mesh is cloth.
                boolean coasterCanvas=tex.endsWith("/surface_14.png");
                boolean sail=part.endsWith("cloth")||part.equals("sail")||part.equals("jib")||coasterCanvas;
                boolean alongKeel=part.equals("jib")||part.equals("trim_cloth")||part.equals("cloth")
                    ||(coasterCanvas&&part.equals("fixed"));
                var panel=sail?SailFabric.Panel.of(v,alongKeel):null;
                var texture=ResourceLocation.tryParse(!sail?tex:name.equals("drakkar")
                    ?"yblk_ships:textures/entity/watercraft/drakkar/sail_red.png"
                    :"yblk_ships:textures/entity/watercraft/brig/sails/white.png");
                var normal=DrakkarRenderer.bake(mesh,name.equals("brig")).normals();
                for(int i=0;i<v.length;i+=20) {
                    int n=i/20*3;
                    int dye=sail?0xffefbb:part.startsWith("shield")?0xffffff:
                        tex.contains("gold")?0xf9b34c:tex.contains("dark")||tex.endsWith("/3.png")?0x462e2a:
                        tex.contains("log")?0x815134:tex.contains("deck")?0xddac69:0xa77446;
                    float[] points=new float[12],uv=new float[8];
                    for(int j=0;j<4;j++) {
                        int offset=i+j*5;
                        System.arraycopy(v,offset,points,j*3,3);
                        uv[j*2]=sail?panel.u(v[offset],v[offset+2]):v[offset+3];
                        uv[j*2+1]=sail?panel.v(v[offset+1]):v[offset+4];
                    }
                    faces.add(new Face(texture,uv,points,normal[n],normal[n+1],normal[n+2],dye));
                }
            }
            faces.sort(java.util.Comparator.comparing(Face::texture));
        } catch(IOException ex) {
            com.mojang.logging.LogUtils.getLogger().warn("Missing ship plan {}",location,ex);
        }
    }
    void draw(GuiGraphics g,int x,int y,int width,int height,float angle,float elevation,boolean blueprint) {
        if(faces.isEmpty())return;
        Matrix3f r=new Matrix3f().rotationX((float)Math.toRadians(elevation))
            .rotateY((float)Math.toRadians(angle+(reverse?180:0)));
        float minX=Float.MAX_VALUE,minY=minX,minZ=minX,maxX=-minX,maxY=-minX,maxZ=-minX;
        Vector3f p=new Vector3f();
        for(Face f:faces)for(int j=0;j<12;j+=3) {
            float[] a=f.points();
            r.transform(p.set(a[j],a[j+1],a[j+2]));
            minX=Math.min(minX,p.x);maxX=Math.max(maxX,p.x);
            minY=Math.min(minY,p.y);maxY=Math.max(maxY,p.y);
            minZ=Math.min(minZ,p.z);maxZ=Math.max(maxZ,p.z);
        }
        float scale=Math.min(width/Math.max(1,maxX-minX),height/Math.max(1,maxY-minY));
        float dx=x+width*.5F-(maxX+minX)*.5F*scale,dy=y+height*.5F+(maxY+minY)*.5F*scale;
        float zScale=80/Math.max(1,maxZ-minZ);
        g.flush();
        var out=new FolioQuads(g.pose().last().pose());
        if(blueprint)out.begin(false);
        ResourceLocation current=null;
        float[] xs=new float[4],ys=new float[4],zs=new float[4];
        for(Face f:faces) {
            r.transform(p.set(f.nx(),f.ny(),f.nz()));
            if(Math.abs(p.z)<.0001F)continue;
            if(p.z<0)p.negate();
            float k=.79F+.19F*p.y-.16F*p.x+.08F*p.z;
            int base=blueprint?(f.dye==0xffefbb?0xd4f2e7:f.dye==0x462e2a?0x5ba5ad:0x92d0cc):f.dye;
            if(!blueprint&&!f.texture.equals(current)) {
                if(current!=null)out.end();
                current=f.texture;
                com.mojang.blaze3d.systems.RenderSystem.setShaderTexture(0,current);
                out.begin(true);
            }
            int ink=f.dye==0xffffff?f.dye:f.dye==0xffefbb?0xfff9ea:0xffe6c6;
            int color=FolioQuads.light(blueprint?base:ink,blueprint?k:k*1.14F);
            float[] a=f.points();
            for(int j=0;j<12;j+=3) {
                r.transform(p.set(a[j],a[j+1],a[j+2]));
                int b=j/3;
                xs[b]=dx+p.x*scale;ys[b]=dy-p.y*scale;zs[b]=5+(p.z-minZ)*zScale;
                out.vertex(xs[b],ys[b],zs[b],f.uv[2*b],f.uv[2*b+1],color);
            }
            if(blueprint)for(int j=0;j<4;j++){
                int b=(j+1)%4;
                float ux=xs[b]-xs[j],uy=ys[b]-ys[j];
                float len=(float)Math.sqrt(ux*ux+uy*uy);
                if(len<3)continue;
                float ex=.22F*uy/len,ey=-.22F*ux/len;
                int edge=0xff234e5f;
                out.vertex(xs[j]+ex,ys[j]+ey,zs[j]+.1F,0,0,edge);
                out.vertex(xs[j]-ex,ys[j]-ey,zs[j]+.1F,0,0,edge);
                out.vertex(xs[b]-ex,ys[b]-ey,zs[b]+.1F,0,0,edge);
                out.vertex(xs[b]+ex,ys[b]+ey,zs[b]+.1F,0,0,edge);
            }
        }
        if(blueprint||current!=null)out.end();
    }
}