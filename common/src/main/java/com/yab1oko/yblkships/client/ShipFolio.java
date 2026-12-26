package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** A two-sided turning leaf, the bound book and the reader's arms, in book coordinates. */
final class ShipFolio implements AutoCloseable {
    static final int W=440,H=260;
    private static final float FOCAL=820;
    private TextureTarget front,old;
    private int direction;
    private long turn,opened=System.nanoTime();
    private boolean swap;
    private float scale,cx,cy,angle,cos,sin,phase;
    private FolioQuads mesh;
    private float hinge;
    private static float size=1F;
    void zoom(double clicks) {size=Mth.clamp(size+(float)clicks*.06F,.78F,1.06F);}
    private static final int BRASS=0xc99851;
    private static float smooth(float f) { f=Mth.clamp(f,0,1); return f*f*(3-2*f); }

    void flip(boolean back) {
        if (front==null) return;
        direction=back?-1:1;
        turn=System.nanoTime();
        swap=true;
    }
    void position(int width,int height) {
        float t=(System.nanoTime()-opened)*1e-9F;
        phase=smooth((System.nanoTime()-turn)/610000000F);
        float start=1-smooth(t/.59F);
        scale=Math.min((width-10)/570F,(height-6)/354F)*size;
        cx=width*.5F-104*scale*start;
        cy=height*.516F+scale*(start*169+.52F*Mth.sin(t*1.6F));
        angle=.398F+.19F*start+.007F*Mth.sin(t*1.3F);
        cos=Mth.cos(angle); sin=Mth.sin(angle);
        hinge=3.12F*start;
    }
    // Invert the tilted reading plane for page controls. The edge curl is only a few texels.
    int pageX(double mouseX,double mouseY) {
        double dy=(mouseY-cy)/scale;
        return Math.round((float)((mouseX-cx)/scale*cos/(cos+dy*sin/FOCAL)))+W/2;
    }
    int pageY(double mouseY) {
        double dy=(mouseY-cy)/scale;
        return Math.round((float)(dy/(cos+dy*sin/FOCAL)))+H/2+4;
    }
    void begin(GuiGraphics g) {
        g.flush();
        var main=Minecraft.getInstance().getMainRenderTarget();
        if(front!=null&&(front.width!=main.width||front.height!=main.height))close();
        if(swap) {var tmp=old;old=front;front=tmp;swap=false;}
        if(front==null) {
            front=new TextureTarget(main.width,main.height,true,Minecraft.ON_OSX);
            front.setClearColor(0,0,0,0);
            front.setFilterMode(org.lwjgl.opengl.GL11.GL_NEAREST);
        }
        front.clear(Minecraft.ON_OSX);
        front.bindWrite(true);
        g.pose().pushPose();
        g.pose().scale(g.guiWidth()/(float)W,g.guiHeight()/(float)H,1);
    }
    void finish(GuiGraphics g) {
        g.pose().popPose();
        g.flush();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }
    @Override public void close() {
        if(front!=null)front.destroyBuffers();
        if(old!=null)old.destroyBuffers();
        front=old=null;swap=false;
    }
    private void vertex(float x,float y,float z,float u,float v,int color) {
        // A rigid board turns around the spine. Its outside faces the reader until
        // it passes the vertical, including the edge shared with the stationary board.
        if(leftBoard && hinge!=0) {
            float a=Mth.sin(hinge),b=Mth.cos(hinge),local=x;
            x=local*b+z*a;
            z=z*b-local*a;
        }
        float depth=y*sin+z*cos;
        float f=FOCAL/(FOCAL-depth);
        mesh.vertex(x*f,(y*cos-z*sin)*f,depth*f,u,v,color);
    }
    private boolean leftBoard;
    private void p(float x,float y,float z,int c){vertex(x,y,z,0,0,c|0xff000000);}
    private void block(float x,float y,float z,float w,float h,float depth,int color,int edge) {
        float a=x+w,b=y+h,d=z+depth;
        for(int i=0;i<2;i++) {
            float s=i==0?x:a,t=i==0?y:b;
            p(s,y,z,edge);p(s,b,z,edge);p(s,b,d,edge);p(s,y,d,edge);
            p(x,t,z,edge);p(a,t,z,edge);p(a,t,d,edge);p(x,t,d,edge);
        }
        if(leftBoard&&hinge>0) {
            p(x,y,z,color);p(a,y,z,color);p(a,b,z,color);p(x,b,z,color);
        }
        p(x,y,d,color);p(a,y,d,color);p(a,b,d,color);p(x,b,d,color);
    }
    private void cover(int side) {
        leftBoard=side<0;
        int base=side<0?-233:0;
        if(leftBoard && hinge>.7F) {
            block(-226,-135,-26,213,270,2,0x195353,0x102828);
            block(-126,-69,-28,13,137,2,0xf6c662,0x93602b);
            block(-162,-39,-28,85,13,2,0xf6c662,0x93602b);
            block(-159,56,-28,80,13,2,0xe5a344,0x93602b);
            for(int x:new int[]{-173,-79})block(x,30,-28,14,27,2,0xf1bc52,0x93602b);
            for(int y:new int[]{-140,119})block(-230,y,-28,22,22,3,BRASS,0x93602b);
        }
        block(base,-142,-24,233,284,10,0x19383d,0x101e29);
        block(base+1,-141,-14,231,282,3,0x265459,0x102e35);
        for(int layer=0;layer<6;layer++) {
            int l=layer%2;
            block(side<0?-221+l:0,-131+l,-11+layer*2,221-l,262-2*l,2,
                  0xe9c184,layer%2==0?0x98603d:0xf5d299);
        }
        // Sewn signatures follow the curve of the sheets at the fore edge.
        for(int i=0;i<44;i++) {
            float x=i*5, next=x+5, a=arch(x), b=arch(next);
            for(int j=0;j<5;j++) {
                float high=(5-j)*.2F, low=high-.2F;
                int tint=j%2==0?0xf1ce8b:0xc1985d;
                p(side*x,130+4*(1-high),-10+(a+10)*high,tint);
                p(side*next,130+4*(1-high),-10+(b+10)*high,tint);
                p(side*next,130+4*(1-low),-10+(b+10)*low,tint);
                p(side*x,130+4*(1-low),-10+(a+10)*low,tint);
            }
        }
        // Reinforced corners wrap over the outside edge of the binding.
        for(int y:new int[]{-139,113}) {
            int x=side<0?-233:223;
            block(x,y,0,10,26,4,0xc38946,0x563325);
            block(x+2,y+2,4,6,22,1,0xf2ba62,0x98603d);
        }
        int end=side<0?-232:221;
        block(end,-125,-10,11,250,10,0x23575a,0x0d2930);
        for(int y=-121;y<124;y+=7)block(end+5,y,.2F,1,3,1,0xdda95f,0x9b663a);
        for(int k:new int[]{-1,1}){
            int edge=k<0?-141:131;
            block(base,edge,-10,232,10,9,0x23575a,0x122931);
            for(int i=5;i<218;i+=8)block(base+i,edge+4,-.9F,4,1,1,0xf5bc6b,0x734127);
            int cap=side<0?-233:204,corner=k<0?-142:131;
            block(cap,corner,-13,29,11,16,BRASS,0x754324);
            block(end,k<0?-131:114,-13,11,17,16,0xde9749,0x7d4827);
            block(end+2,corner+2,3,7,7,1,0x6c412b,0x472731);
            block(end+3,corner+3,4,5,4,1,0xffd879,0xad6931);
        }
    }
    private static float arch(float x) {
        return 2.1F+14F*Mth.sin((float)Math.PI*x/220)+7F*(1-(float)Math.exp(-x/20));
    }
    private void leaf(TextureTarget texture,int side,int inkSide,float t) {
        leftBoard=side<0 && t==0;
        if(leftBoard && hinge>1.52F)return;
        RenderSystem.setShaderTexture(0,texture.getColorTextureId());
        mesh.begin(true);
        float a=t*(float)Math.PI,rise=Mth.sin(a);
        for(int j=0;j<56;j++)for(int k=0;k<4;k++){
            float u=(j+(k>1?1:0))/56F,v=(k==0||k==3)?0:1;
            float bend=rise*u*(1-u), x=side*220*(u*Mth.cos(a)+.38F*bend);
            float z=arch(220*u)+rise*185*u+91*bend+(t>0?.6F:0);
            int light=FolioQuads.light(0xffffff,1-.34F*(float)Math.exp(-16*u)-.08F*u*u*u+.035F*Mth.sin(u*4)-.14F*rise*(1-u));
            vertex(x,260*v-130+rise*5*u,z,.5F+.5F*u*inkSide,1-v,light);
        }
        mesh.end();
    }
    void render(GuiGraphics g, Binding.Ribbon[] tabs, int[][] glyphs) {
        g.flush();
        var pose=g.pose();
        pose.pushPose();pose.translate(cx,cy,40);pose.scale(scale,scale,1);
        mesh=new FolioQuads(pose.last().pose());
        mesh.begin(false);
        cover(-1);cover(1);
        block(-5,-141,-28,10,282,28,0x122f37,0x0c1a21);
        mesh.end();
        if(old!=null&&phase<1) {
            leaf(old,-direction,-direction,0);
            leaf(front,direction,direction,0);
            leaf(phase<.5F?old:front,direction,phase<.5F?direction:-direction,phase);
        } else {
            leaf(front,-1,-1,0);leaf(front,1,1,0);
        }
        long now=System.nanoTime();
        float dt=Math.min(1,(now-lastFrame)/92000000F);
        lastFrame=now;
        mesh.begin(false);
        for(var r:tabs){
            int id=r.symbol();
            lifts[id]+=((r.hover()?1:0)-lifts[id])*dt;
            strap(r,glyphs[id]);
        }
        mesh.end();
        pose.popPose();
    }
    void arms(GuiGraphics g) {
        var player=Minecraft.getInstance().player;
        if(player==null||player.isInvisible())return;
        g.flush();
        var pose=g.pose();
        pose.pushPose();pose.translate(cx,cy,270);pose.scale(scale,scale,1);
        ResourceLocation skin=player.getSkinTextureLocation();
        RenderSystem.setShaderTexture(0,skin);
        RenderSystem.enableBlend();RenderSystem.defaultBlendFunc();
        for(int side:new int[]{-1,1}) {
            float reach=(direction==side&&old!=null?Mth.sin(phase*(float)Math.PI):0);
            pose.pushPose();
            pose.translate(side*(245-147*reach),118-47*reach,0);
            pose.mulPose(com.mojang.math.Axis.ZP.rotation(-side*(.83F-.25F*reach)));
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(19));
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-side*24));
            mesh=new FolioQuads(pose.last().pose());mesh.begin(true);
            arm(side<0?36:44,side<0?52:20,36);
            if(player.isModelPartShown(side<0?net.minecraft.world.entity.player.PlayerModelPart.LEFT_SLEEVE:
                    net.minecraft.world.entity.player.PlayerModelPart.RIGHT_SLEEVE))
                arm(side<0?52:44,side<0?52:36,37);
            mesh.end();pose.popPose();
        }
        RenderSystem.disableBlend();
        pose.popPose();
    }
    private void arm(int u,int v,int r) {
        for(int i=0;i<4;i++) {
            float a=(i<2)?-r:r,b=(i==0||i==3)?-7:r*13;
            float tex=(u+(i<2?0:4))/64F,ty=(v+(b<0?12:0))/64F;
            mesh.vertex(a,b,r,tex,ty,0xffffffff);
        }
        for(int side:new int[]{-1,1})for(int i=0;i<4;i++) {
            float z=(i<2)?-r:r,b=(i==0||i==3)?-7:r*13;
            mesh.vertex(side*r,b,z,(u+(side>0?4:-4)+(i<2?0:4))/64F,(v+(b<0?12:0))/64F,0xffb5ada4);
        }
        for(int i=0;i<4;i++)mesh.vertex(i<2?-r:r,-7,(i==0||i==3)?-r:r,(u+(i<2?4:8))/64F,
                (v-(i==0||i==3?4:0))/64F,0xffddc7ba);
    }
    boolean bound(){return hinge<.04F;}
    // Inkbound Trails Volume.strap adapted to this book's 440 x 260 page.
    // The hem, embroidery and clickable polygon all share the cover's transform.
    private final float[][] hems;
    private final float[] lifts;
    ShipFolio(int ribbons) {
        hems=new float[ribbons][42];
        lifts=new float[ribbons];
    }
    private long lastFrame;
    int ribbonAt(double x,double y){
        if(!bound())return -1;
        for(int i=0;i<hems.length;i++){
            boolean in=false;
            var polygon=hems[i];
            for(int j=0,k=40;j<42;k=j,j+=2){
                if((polygon[j+1]>y)!=(polygon[k+1]>y) &&
                    x<(polygon[k]-polygon[j])*(y-polygon[j+1])/(polygon[k+1]-polygon[j+1])+polygon[j])in=!in;
            }
            if(in)return i;
        }
        return -1;
    }

    private void thread(Binding.Ribbon r,float u,float d,float depth,int rgb,int pick){
        boolean top=r.full();
        float across=r.center()+u*r.half();
        float x=top?across-220:220+d;
        float y=top?-130-d:across-130;
        float f=Mth.clamp(d/32F,-.1F,1.5F);
        float z=depth+(top?arch(Math.abs(x))*.33F:2)+(.8F+6*lifts[r.symbol()])*f;
        if(pick>=0){
            float q=scale*FOCAL/(FOCAL-y*sin-z*cos);
            hems[r.symbol()][pick*2]=cx+q*x;
            hems[r.symbol()][pick*2+1]=cy+q*(y*cos-z*sin);
        }
        p(x,y,z,rgb);
    }

    private void strip(Binding.Ribbon r,float a,float b,float lo,float hi,float depth,int rgb) {
        thread(r,a,lo,depth,rgb,-1);thread(r,b,lo,depth,rgb,-1);
        thread(r,b,hi,depth,rgb,-1);thread(r,a,hi,depth,rgb,-1);
    }
    private static boolean ink(int[] glyph,int x,int y){
        return x>=0&&x<9&&y>=0&&y<9&&(glyph[y]&(256>>x))!=0;
    }
    private void strap(Binding.Ribbon r,int[] glyph){
        int id=r.symbol();
        leftBoard=r.full()&&r.center()<220;
        float span=Math.abs(r.tip()-r.root())+lifts[id]*5;
        int dye=FolioQuads.light(r.dye(),r.selected()?1.17F:1);
        int shadow=FolioQuads.light(dye,.54F);
        int hem=r.hover()?0xffd685:FolioQuads.light(dye,1.36F);
        float unit=r.half()*.158F;
        float mid=span*.49F;
        float surface=r.selected()&&r.full()?9:3;
        for(int i=0;i<18;i++){
            float a=i/9F-1,b=(i+1)/9F-1;
            float ya=span*(1-Binding.cut(r.hem(),a)),yb=span*(1-Binding.cut(r.hem(),b));
            int c=i==0||i==17?hem:i==1||i==16?FolioQuads.light(dye,.74F):dye;
            thread(r,a,-3,surface,c,i==0?0:-1);thread(r,b,-3,surface,c,i==17?20:-1);
            thread(r,b,yb,surface,c,i==17?19:-1);thread(r,a,ya,surface,c,i+1);
            thread(r,a,ya,surface,c,-1);thread(r,b,yb,surface,c,-1);
            thread(r,b,yb,surface-1.6F,shadow,-1);thread(r,a,ya,surface-1.6F,shadow,-1);
            strip(r,a,b,-3,Math.min(ya,yb),surface-1.6F,shadow);
        }
        for(int x=-1;x<=9;x++)for(int y=-1;y<=9;y++) {
            boolean on=ink(glyph,x,y);
            if(!on&&!ink(glyph,x-1,y)&&!ink(glyph,x+1,y)&&!ink(glyph,x,y-1)&&!ink(glyph,x,y+1))continue;
            int color=on?(y>5?0xd39b42:0xffe198):0x25191b;
            float u=(x-4.5F)*unit/r.half(),v=(x-3.5F)*unit/r.half();
            float t=mid+(3.5F-y)*unit;
            if(r.full())strip(r,u,v,t,t+unit,surface+1.1F,color);
            else strip(r,(y-4.5F)*unit/r.half(),(y-3.5F)*unit/r.half(),mid+(x-4.5F)*unit,mid+(x-3.5F)*unit,surface+1.1F,color);
        }
    }
}
