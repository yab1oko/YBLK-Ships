package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.yab1oko.yblkships.drakkar.SailDesign;
import java.util.LinkedHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

final class SailFabric {
    // Use the unfurled panel coordinates, so the weave follows the folded and billowing cloth.
    record Panel(float left, float top, float width, float height, boolean jib, Frame frame) {
        static Panel of(float[] v, boolean jib) {
            float l=Float.MAX_VALUE, r=-l, t=r, b=l;
            for (int i=0; i<v.length; i+=5) {
                float x=v[i+(jib?2:0)];
                l=Math.min(l,x); r=Math.max(r,x);
                b=Math.min(b,v[i+1]); t=Math.max(t,v[i+1]);
            }
            float w=Math.max(1,r-l), h=Math.max(1,t-b);
            Frame frame=jib ? Frame.triangle(v,l,t,w,h):Frame.squareSail(w,h);
            return new Panel(l,t,w,h,jib,frame);
        }
        float u(float x, float z) { return .004F+.992F*((jib?z:x)-left)/width; }
        float v(float y) { return .008F+.984F*(top-y)/height; }
    }

    // Place the complete mark in model space before the yard turns or the cloth billows.
    private record Frame(float cx,float cy,float width,float height,float aspect) {
        static Frame squareSail(float w,float h) {
            return new Frame(.5F,.5F,.66F,.80F,w/h);
        }

        static Frame triangle(float[] v,float l,float t,float w,float h) {
            // The jib has three outer corners. The brig also has a central fold vertex.
            int a=0,b=0,c=0;
            for(int i=5;i<v.length;i+=5) {
                if(v[i+1]>v[a+1]) a=i;
                if(v[i+2]>v[b+2]) b=i;
                if(v[i+2]+v[i+1]<v[c+2]+v[c+1]) c=i;
            }
            double ab=edge(v,a,b),bc=edge(v,b,c),ca=edge(v,c,a),p=ab+bc+ca;
            if(p==0) return squareSail(w,h);
            double x=(bc*v[a+2]+ca*v[b+2]+ab*v[c+2])/p;
            double y=(bc*v[a+1]+ca*v[b+1]+ab*v[c+1])/p;
            double area2=Math.abs((v[b+2]-v[a+2])*(v[c+1]-v[a+1])-(v[b+1]-v[a+1])*(v[c+2]-v[a+2]));
            // A square inscribed in the incircle clears all three sloping edges.
            float size=(float)(1.32*area2/p);
            return size<1 ? squareSail(w,h) : new Frame((float)(x-l)/w,(float)(t-y)/h,size/w,size/h,w/h);
        }
        private static double edge(float[] v,int i,int j) {
            return Math.hypot(v[i+2]-v[j+2],v[i+1]-v[j+1]);
        }
    }

    private static final int WIDTH=128, HEIGHT=64;
    private record Key(SailDesign design,Frame frame,int width,int height) {
        Key(SailDesign design,Frame frame) { this(design,frame,WIDTH,HEIGHT); }
    }

    // One cloth texel covers 1.6 model units. All five panels use the same physical
    // weave, independent of atlas UVs, dye group and how far the yard is turned.
    static ResourceLocation brig(SailDesign design,Panel panel) {
        return texture(new Key(design, hasEmblem(design) ? panel.frame() : null,
            Math.max(1,Math.round(panel.width()*.625F)),Math.max(1,Math.round(panel.height()*.625F))));
    }
    private static final String[] BANNERS = {"creeper","skull","flower","globe","mojang","piglin"};
    private static final LinkedHashMap<Key,ResourceLocation> CACHE = new LinkedHashMap<>(64,.75F,true);

    static int rgb(int color) {
        float[] c = com.yab1oko.yblkships.client.ShipColors.tint(DyeColor.byId(color));
        return 0xff000000 | Math.round(255*c[0])<<16 | Math.round(255*c[1])<<8 | Math.round(255*c[2]);
    }

    private static boolean hasEmblem(SailDesign design) {
        return design.motif()>=10 && design.motif()<16 || design.motif()==SailDesign.COUNT;
    }

    static ResourceLocation preview(SailDesign design,int w,int h) {
        return texture(new Key(design,hasEmblem(design) ? Frame.squareSail(w,h) : null));
    }

    static ResourceLocation texture(SailDesign design,Panel panel) {
        return texture(new Key(design,hasEmblem(design) ? panel.frame() : null));
    }

    private static ResourceLocation texture(Key key) {
        ResourceLocation existing=CACHE.get(key);
        if (existing!=null) return existing;
        var manager=Minecraft.getInstance().getTextureManager();
        // Reuse a bounded pool of texture names as the loom palette changes.
        ResourceLocation id=CACHE.size()<96
            ? ResourceLocation.fromNamespaceAndPath("yblk_ships","dynamic/sail_"+CACHE.size())
            : CACHE.remove(CACHE.keySet().iterator().next());
        var design=key.design();
        NativeImage pixels=new NativeImage(key.width(),key.height(),true);
        try (NativeImage icon=key.frame()==null?null:banner(design);
             NativeImage cloth=linen(design.base()); NativeImage ink=linen(design.ink())) {
            Emblem emblem=icon==null ? null:Emblem.fit(icon,key.frame());
            for(int y=0;y<key.height();y++) for(int x=0;x<key.width();x++) {
                // Keep the entire emblem centred when changing the cloth density.
                int mx=(int)((x+.5F)*WIDTH/key.width()), my=(int)((y+.5F)*HEIGHT/key.height());
                float f=emblem==null ? amount(design.motif(),mx,my) : emblem.sample(icon,mx,my);
                int a=thread(cloth,x,y,design.base()), b=thread(ink,x,y,design.ink());
                int abgr=0xff000000;
                for(int shift=0;shift<=16;shift+=8) {
                    int value=Math.round(((a>>shift)&255)*(1-f)+((b>>shift)&255)*f);
                    abgr |= value<<shift;
                }
                pixels.setPixelRGBA(x,y,abgr);
            }
        }
        manager.register(id,new DynamicTexture(pixels));
        CACHE.put(key,id);
        return id;
    }

    private static NativeImage linen(int dye) {
        var file=ResourceLocation.fromNamespaceAndPath("yblk_ships","textures/entity/watercraft/brig/sails/"
            +DyeColor.byId(dye).getName()+".png");
        try (var stream=Minecraft.getInstance().getResourceManager().open(file)) {
            return NativeImage.read(stream);
        } catch (java.io.IOException missing) { return null; }
    }

    private static int thread(NativeImage img,int x,int y,int dye) {
        if (img!=null) return img.getPixelRGBA(x%img.getWidth(),y%img.getHeight());
        int rgb=rgb(dye);
        return (rgb&255)<<16 | (rgb&0xff00) | ((rgb>>16)&255);
    }

    private static NativeImage banner(SailDesign design) {
        int motif=design.motif();
        var key=motif>=10 && motif<16 ? ResourceLocation.fromNamespaceAndPath("minecraft",BANNERS[motif-10])
            : ResourceLocation.tryParse(design.banner());
        if (key==null || key.getPath().isEmpty()) return null;
        var file=ResourceLocation.fromNamespaceAndPath(key.getNamespace(),"textures/entity/banner/"+key.getPath()+".png");
        try (var stream=Minecraft.getInstance().getResourceManager().open(file)) {
            return NativeImage.read(stream);
        } catch (java.io.IOException missing) { return null; }
    }

    // A banner sheet includes the back and edges. Fit only the painted front
    // to the sail, preserving the proportions of the mod's original artwork.
    private record Emblem(int left,int top,int right,int bottom,float sx,float sy,float cx,float cy) {
        static Emblem fit(NativeImage img,Frame frame) {
            int l=img.getWidth(),r=-1,t=img.getHeight(),b=-1;
            for (int y=img.getHeight()/64;y<41*img.getHeight()/64;y++) {
                for (int x=img.getWidth()/64;x<21*img.getWidth()/64;x++) {
                    if ((img.getPixelRGBA(x,y)>>>24)<16) continue;
                    l=Math.min(l,x); r=Math.max(r,x);
                    t=Math.min(t,y); b=Math.max(b,y);
                }
            }
            float scale=Math.max((r-l+1)/(frame.width*frame.aspect),(b-t+1)/frame.height);
            return new Emblem(l,t,r,b,scale*frame.aspect,scale,frame.cx,frame.cy);
        }

        float sample(NativeImage img,int x,int y) {
            // Map cloth texel centres to the original banner grid. Preserve the source
            // alpha exactly, including intentional semitransparency from resource packs.
            int px=Math.round((left+right)*.5F+((x+.5F)/WIDTH-cx)*sx);
            int py=Math.round((top+bottom)*.5F+((y+.5F)/HEIGHT-cy)*sy);
            if (px<left || px>right || py<top || py>bottom) return 0;
            return (img.getPixelRGBA(px,py)>>>24)/255F;
        }
    }

    private static float amount(int motif,int x,int y) {
        float u=(x+.5F)/128, v=(y+.5F)/64;
        return switch(motif) {
            case 0 -> 0;
            case 1 -> (int)(u*7)%2;
            case 2 -> (int)(v*5)%2;
            case 3 -> Math.min(Math.abs(u-v),Math.abs(u+v-1))<.095 ? 1 : 0;
            case 4 -> Math.round(v*12)/12F;
            case 5 -> Math.round(u*16)/16F;
            case 6 -> (x/16+y/16)%2;
            case 7 -> Math.abs(u-.5)<.055 || Math.abs(v-.5)<.11 ? 1 : 0;
            case 8 -> u+v>=1 ? 1 : 0;
            case 9 -> Math.abs(u-.5)*2+Math.abs(v-.5)<.44 ? 1 : 0;
            case 16 -> Math.hypot((x-63.5)*.88,y-31.5)<28 ? 1 : 0;
            case 17 -> Math.abs(x%32-15.5)/16+Math.abs(y%24-11.5)/12<=1 ? 1 : 0;
            case 18 -> Math.abs(Math.hypot((x-63.5)*.88,y-31.5)-22)<5 ? 1 : 0;
            case 19 -> Math.abs(u-.34)<.055 || Math.abs(v-.5)<.11 ? 1 : 0;
            case 20 -> Math.abs(v-.5)<.48-.68*u ? 1 : 0;
            case 21 -> Math.abs(v-.5)<.68*u-.2 ? 1 : 0;
            case 22 -> Math.abs(u-v)<.10 ? 1 : 0;
            case 23 -> Math.abs(u+v-1)<.10 ? 1 : 0;
            case 24 -> Math.min(Math.min(x,127-x),Math.min(y,63-y))<7 ? 1 : 0;
            case 25 -> Math.abs((x%32)-16)+y>48 ? 1 : 0;
            case 26 -> (int)((y+Math.abs(x%32-16))/10)%2;
            case 27 -> Math.sin(8*Math.atan2(v-.5,u-.5))>0 ? 1 : 0;
            case 28 -> Math.abs(v-.5)<.16 ? 1 : 0;
            case 29 -> Math.abs(u-.5)<.17 ? 1 : 0;
            case 30 -> Math.hypot(x%24-12,y%22-11)<6 ? 1 : 0;
            case 31 -> Math.abs(Math.abs(u-.5)+v-.75)<.1 ? 1 : 0;
            default -> 0;
        };
    }
}
