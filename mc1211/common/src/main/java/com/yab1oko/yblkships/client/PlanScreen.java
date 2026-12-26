package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.common.block.*;
import com.yab1oko.yblkships.shipyard.*;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.AABB;

public final class PlanScreen extends Screen {
    private static final String[] NAMES={"rowing_dinghy","sailing_sloop","drakkar","coaster","brig","fishing_launch"};
    private static int page;


    private PlanBook.Guide preview;

    private static Component tr(String key) { return Component.translatable("plan.yblk_ships."+key); }
    private PlanScreen(boolean pin) {
        super(Component.translatable("item.yblk_ships.shipwright_book"));

        spread=pin?1:section;
        step=pin?0:remembered;
        if(!pin && tracked!=null && PlanBook.guide(Minecraft.getInstance().player)==tracked) {
            page=tracked.page();spread=1;step=activeStep;
        }
    }
    private static net.minecraft.client.player.LocalPlayer planner;
    private static net.minecraft.client.multiplayer.ClientLevel shore;
    private static PlanBook.Guide draft;
    private static boolean rotateDown;
    private static void cancelDraft() {
        planner=null;shore=null;draft=null;
    }
    private static boolean aiming(Minecraft mc) {
        if(planner==null)return false;
        if(mc.player!=planner || shore!=mc.level || planner.isSpectator()
                || !planner.isHolding(stack->stack.getItem() instanceof PlanBook)){
            cancelDraft();return false;
        }
        return true;
    }
    // Stop at the surface of water. On land use the free cell against the clicked face.
    private static void aim() {
        var eye=planner.getEyePosition();
        var end=eye.add(planner.getLookAngle().scale(18));
        var hit=shore.clip(new net.minecraft.world.level.ClipContext(eye,end,
            net.minecraft.world.level.ClipContext.Block.OUTLINE,
            net.minecraft.world.level.ClipContext.Fluid.SOURCE_ONLY,planner));
        if(hit.getType()==net.minecraft.world.phys.HitResult.Type.MISS){draft=null;return;}
        var pos=hit.getBlockPos().immutable();
        if(!shore.getBlockState(pos).canBeReplaced())pos=pos.relative(hit.getDirection());
        if(draft==null||draft.page()!=page||!draft.center().equals(pos))draft=PlanBook.layout(pos,page);
    }
    public static void useBook(boolean pin) {
        Minecraft mc=Minecraft.getInstance();
        if(!aiming(mc)){mc.setScreen(new PlanScreen(pin));return;}
        if(planner.isShiftKeyDown()){cancelDraft();return;}
        aim();
        if(draft==null)return;
        var pos=draft.center();
        if(PlanBook.pin(planner,page,pos)>0) {
            planner.connection.sendCommand("shipplan "+page+" "+pos.getX()+" "+pos.getY()+" "+pos.getZ());
            planner.displayClientMessage(tr("fixed"),true);
            cancelDraft();
        }
    }
    private static void rotateDraft(){
        page=page/4*4+(page+1)%4;
        aim();
    }

    private void select(int value) {
        if(value>=0) {
            planner=minecraft.player;shore=minecraft.level;draft=null;rotateDown=false;
            onClose();return;
        }
        if (PlanBook.select(minecraft.player,value)>0) {
            minecraft.player.connection.sendCommand("shipplan "+value);
            onClose();
        }
    }

    private static final int INK=0xff4b2b24, RED=0xff8a3325, GOLD=0xffb7793e;
    private static final int[] RIBBON={0xff37323e,0xff61377a,0xff814022,0xff247183,0xffa64d19,0xff823454};
    private static final String[] SPEED={"8.8","6.6","6.4","6.2","5.7","6.1"};
    private static final Item[][] GEAR={
        {Items.CHEST,Items.BARREL,Items.CRAFTING_TABLE},
        {Items.RED_BANNER,Items.CARTOGRAPHY_TABLE,Items.BARREL},
        {Items.SHIELD,Items.CHEST,Items.CRAFTING_TABLE},
        {Items.BARREL,Items.FURNACE,Items.CARTOGRAPHY_TABLE},
        {Items.IRON_BLOCK,Items.CHEST,Items.OAK_PLANKS},
        {Items.BARREL,Items.CHEST,Items.STRING}
    };
    private final ShipFolio volume=new ShipFolio(STAMPS.length);
    private final VesselPlate[] plates=new VesselPlate[NAMES.length];
    private record ButtonArea(int x,int y,int w,int h,Component name,Runnable action) {
        boolean contains(int a,int b) {return a>=x&&a<x+w&&b>=y&&b<y+h;}
    }
    private final java.util.List<ButtonArea> areas=new java.util.ArrayList<>();
    private int spread,mx,my;
    private float rotation=59,tilt=17;
    private boolean dragging,wasHidden;
    private Component hint;
    private ItemStack hovered;
    private Component name(int index){return Component.translatable("entity.yblk_ships."+NAMES[index]);}
    private VesselPlate plate(){
        int ship=page/4;
        if(plates[ship]==null) plates[ship]=new VesselPlate(NAMES[ship]);
        return plates[ship];
    }
    @Override protected void init(){
        volume.position(width,height);
        preview=PlanBook.layout(net.minecraft.core.BlockPos.ZERO,page);
    }
    @Override public void added() {
        wasHidden=Minecraft.getInstance().options.hideGui;
        Minecraft.getInstance().options.hideGui=true;
    }
    @Override public void removed() {
        Minecraft.getInstance().options.hideGui=wasHidden;
        volume.close();
        section=spread;remembered=step;
    }
    @Override public boolean isPauseScreen() {return false;}
    private void browse(int type,int sheet) {
        type=Math.floorMod(type,6);
        if(type==page/4 && sheet==spread)return;
        volume.flip(type==page/4?sheet<spread:type<page/4);
        minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
            net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,1F));
        rotation=59;tilt=17;dragging=false;spread=sheet;
        page=type*4+page%4;
        preview=PlanBook.layout(net.minecraft.core.BlockPos.ZERO,page);
    }
    private boolean hit(int x,int y,int w,int h) {return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    @Override public boolean mouseClicked(double x,double y,int button){
        if(button==1||button==2){onClose();return true;}
        if(button!=0)return super.mouseClicked(x,y,button);
        int a=volume.pageX(x,y),b=volume.pageY(y);
        if(!volume.bound())return true;
        int tab=volume.ribbonAt(x,y);
        if(tab>=0){pulled=tab;return true;}
        for(var area:areas)if(area.contains(a,b)) {
            area.action().run();
            return true;
        }
        dragging=(spread!=1||step==4)&&a>=18&&a<207&&b>=43&&b<=173;
        return dragging;
    }
    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy){
        if(button==0&&dragging) {
            rotation+=dx*1.25F;
            tilt=net.minecraft.util.Mth.clamp(tilt+(float)dy,-15,85);
            return true;
        }
        return super.mouseDragged(x,y,button,dx,dy);
    }
    @Override public boolean mouseReleased(double x,double y,int button) {
        dragging=false;
        if(pulled>=0){
            int index=pulled;pulled=-1;
            if(volume.ribbonAt(x,y)==index) {
                int ship=index<6?index:page/4;
                int sheet=index<6?(spread>=3?0:spread):index-6;
                if(ship==page/4 && sheet==1 && spread==1 && step!=0)volume.flip(true);
                step=0;browse(ship,sheet);
            }
            return true;
        }
        return super.mouseReleased(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double horizontal,double delta){
        if(hasControlDown())volume.zoom(delta);
        else if(delta!=0)turn(delta<0?1:-1);
        return true;
    }
    private void turn(int by) {
        if(spread==1){instruction(by);return;}
        if(spread==0 && by>0){step=0;browse(page/4,1);}
        else if(spread==2 && by<0){step=4;browse(page/4,1);}
        else if(spread+by>=0 && spread+by<SECTIONS.length)browse(page/4,spread+by);
        else browse(page/4+by,spread==0?SECTIONS.length-1:0);
    }
    @Override public boolean keyPressed(int key,int scan,int mods) {
        switch(key) {
            case 263,262 -> { step=0;browse(page/4+(key==263?-1:1),spread); }
            case 266,267 -> turn(key==266?-1:1);
            default -> {return super.keyPressed(key,scan,mods);}
        }
        return true;
    }

    private void centered(GuiGraphics g,Component text,int center,int y,int color,float size,int width) {
        float s=Math.min(size,width/(float)Math.max(1,font.width(text)));
        g.pose().pushPose();
        g.pose().translate(center,y,0);
        g.pose().scale(s,s,1);
        g.drawString(font,text,-font.width(text)/2,0,color,false);
        g.pose().popPose();
    }
    private void paragraph(GuiGraphics g,Component text,int x,int y,int w,int rows) {
        float size=1;
        while(size>.65F&&font.split(text,(int)(w/size)).size()>rows)size-=.05F;
        var pose=g.pose();
        pose.pushPose(); pose.translate(x,y,0);pose.scale(size,size,1);
        int lineY=0;
        for(var line:font.split(text,(int)(w/size))) {
            g.drawString(font,line,0,lineY,INK,false);
            lineY+=11;
        }
        pose.popPose();
    }
    private void item(GuiGraphics g,Item item,int x,int y,int width){
        ItemStack stack=new ItemStack(item);
        g.renderItem(stack,x,y);
        if(hit(x,y,width,17))hovered=stack;
    }
    private void rule(GuiGraphics g,int x,int y) {
        g.fill(x-89,y,x-5,y+1,GOLD);
        g.fill(x+5,y,x+89,y+1,GOLD);
        for(int i=-3;i<=3;i++)g.fill(x-3+Math.abs(i),y+i,x+4-Math.abs(i),y+i+1,RED);
        g.fill(x-1,y-1,x+2,y+2,0xffe6b45e);
    }
    private void paper(GuiGraphics g) {
        g.fill(0,0,440,260,0xfff0d7a4);
        for(int x=0;x<440;x+=9)for(int y=0;y<260;y+=9){
            int seed=(x*7919+y*97+x*y*113);
            g.fill(x+seed%6,y+seed%7,x+seed%6+1+seed%4,y+seed%7+1,0x1d98602d);
            if(seed%8==0)g.fill(x,y,x+7,y+6,0x0cfffbe0);
        }
        for(int i=0;i<15;i++) {
            int shade=(int)(27*Math.exp(-i*.26))<<24|0x583519;
            g.fill(i,0,i+1,260,shade);g.fill(439-i,0,440-i,260,shade);
            g.fill(0,i,440,i+1,shade);g.fill(0,259-i,440,260-i,shade);
        }
        for(int x=7;x<440;x+=8)for(int y:new int[]{8,252})g.fill(x,y,x+4,y+1,0x4bad7436);
        for(int s:new int[]{0,220}){
            for(int x:new int[]{s+18,s+201})for(int y:new int[]{19,241}){
                g.fill(x-4,y,x+5,y+1,0x89b87d34);
                g.fill(x,y-5,x+1,y+6,0x89b87d34);
                g.renderOutline(x-2,y-2,5,5,0x9ac79343);
            }
        }
        for(int y=12;y<254;y+=12)g.fill(219,y,221,y+6,0x60905828);
    }
    private void label(GuiGraphics g,Component text,int x,int y,int w,boolean enabled,Runnable action) {
        boolean hot=enabled&&hit(x,y,w,18);
        if(enabled)areas.add(new ButtonArea(x,y,w,18,text,action));
        int bg=!enabled?0xff947553:hot?0xffab5b34:spread==1?0xff255557:0xff204e50;
        g.fill(x,y+1,x+w,y+17,0xff4a3022);
        g.fill(x+2,y,x+w-2,y+18,0xff4a3022);
        g.fill(x+1,y+2,x+w-1,y+16,bg);
        g.fill(x+3,y+1,x+w-3,y+17,bg);
        g.fill(x+2,y+1,x+w-2,y+2,0xffdca95e);
        centered(g,text,x+w/2,y+5,0xffffedbf,1,w-6);
    }
    private void heading(GuiGraphics g,int x,Component name) {
        centered(g,name,x,18,RED,1.42F,178);
        rule(g,x,36);
    }
    private void engraving(GuiGraphics g) {
        // A copper-engraved horizon behind the actual hull keeps white canvas legible.
        for(int dy=-57;dy<=57;dy++) {
            int radius=(int)Math.sqrt(57*57-dy*dy);
            int colour=dy< -28?0xff60979c:dy< -5?0xff70a4a4:dy<19?0xff8db4a9:0xff74a6a4;
            if(dy%5==0)colour=FolioQuads.light(colour,.94F);
            g.fill(108-radius,102+dy,113+radius,103+dy,0xff946332);
            g.fill(109-radius,102+dy,112+radius,103+dy,0xfff8d699);
            g.fill(110-radius,102+dy,111+radius,103+dy,colour);
        }
        for(int j=0;j<40;j++) {
            double a=j*Math.PI/20;
            int x=110+(int)Math.round(61*Math.cos(a)),y=102+(int)Math.round(60*Math.sin(a));
            g.fill(x-1,y,x+1,y+1,0xffa26b39);
        }
        for(int i=0;i<7;i++) {
            int x=26+(i*37)%95,y=132+i*4;
            g.fill(x,y,x+57,y+1,0xff427a7c);
            g.fill(19+((i*41)%54),y+2,61+((i*41)%54),y+3,0xff779284);
            g.fill(130+(i*13)%31,y+1,172+(i*13)%31,y+2,0xff538488);
        }
    }

    private void journal(GuiGraphics g,ShipyardPlan plan,int ship) {
        heading(g,110,name(ship));
        heading(g,330,tr("purpose"));
        engraving(g);
        for(int i=0;i<17;i++) {
            int x=30+i*10;
            g.fill(x,165,x+1,i%4==0?170:168,GOLD);
        }
        g.fill(30,165,191,166,GOLD);
        plate().draw(g,23,44,174,116,rotation,tilt,false);
        centered(g,tr("drag"),110,174,0xff6a5036,1,173);
        centered(g,Component.translatable("plan.yblk_ships.speed",SPEED[ship]),110,190,RED,1,178);
        paragraph(g,tr(ship==0||ship==5?"rowing":"trial"),34,203,156,2);
        paragraph(g,tr(NAMES[ship]+".role"),239,48,182,3);
        rule(g,330,87);
        centered(g,tr("gear"),292,100,RED,1,104);
        for(int i=0;i<3;i++)item(g,GEAR[ship][i],358+21*i,96,18);
        paragraph(g,tr(NAMES[ship]+".gear"),239,119,180,3);
        rule(g,330,162);
        centered(g,Component.translatable("plan.yblk_ships.dimensions",plan.width(),plan.length()),330,173,RED,1,178);
        paragraph(g,tr(NAMES[ship]+".frame"),239,191,180,3);
        label(g,Component.literal("<"),42,226,28,true,()->browse(ship-1,spread));
        centered(g,Component.literal("0"+(ship+1)+"  /  06"),110,231,INK,1,78);
        label(g,Component.literal(">"),150,226,28,true,()->browse(ship+1,spread));
        label(g,tr("lines"),251,226,142,true,()->{step=0;browse(ship,1);});
    }

    private static Component note(String key,Object... values) {
        return Component.translatable("plan.yblk_ships."+key,values);
    }
    private int step;
    private static int remembered,section;
    private static final String[] STAGES={"base","sides","boards","mounts","finish"};
    private void instruction(int change) {
        int next=step+change;
        if(next<0){browse(page/4,0);return;}
        if(next>=STAGES.length){browse(page/4,2);return;}
        volume.flip(change<0);
        minecraft.getSoundManager().play(net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(
            net.minecraft.sounds.SoundEvents.BOOK_PAGE_TURN,1F));
        step=next;
    }
    private void cell(GuiGraphics g,int x,int y,int size,int kind,net.minecraft.world.level.block.state.BlockState state) {
        int rim=kind==1?0xff643924:kind==3?0xff963628:0xff234f50;
        int fill=kind==1?0xffd69750:kind==3?0xffce5037:0xff40958a;
        int hi=kind==1?0xfff1cc86:kind==3?0xffffe798:0xffa3e2be;
        int n=size-1;
        if(kind<step && step!=2) {
            g.fill(x,y,x+n,y+n,0xffccb186);
            g.fill(x+1,y+1,x+n-1,y+n-1,0xffedd6ac);
            return;
        }
        g.fill(x,y,x+n,y+n,rim);
        g.fill(x+1,y+1,x+n-1,y+n-1,fill);
        g.fill(x+1,y+1,x+n-1,y+2,hi);
        if(step==2) {
            int dy=Math.max(2,n/4);
            for(int i=dy;i<n-1;i+=dy)g.fill(x+1,y+i,x+n-1,y+i+1,rim);
        } else if(kind==1) {
            for(var side:AngledBoatFrameBlock.getSolid(state)){
                int w=Math.max(2,n/4);
                int a=side.getStepX(),b=side.getStepZ();
                g.fill(x+(a>0?n-w:0),y+(b>0?n-w:0),x+(a<0?w:n),y+(b<0?w:n),rim);
            }
        } else if(kind==3) {
            g.fill(x+n/4,y+n/4,x+n-n/4,y+n-n/4,hi);
        } else if(n>8) {
            int k=Math.max(3,n/5);
            g.fill(x+k,y+k,x+n-k,y+n-k,0xfff1dfb8);
            g.renderOutline(x+k,y+k,n-k*2,n-k*2,rim);
        }
    }
    private void scheme(GuiGraphics g,ShipyardPlan plan,int ship) {
        heading(g,110,name(ship));
        var cells=preview.cells();
        int minX=100,minZ=100,maxX=-100,maxZ=-100;
        for(var p:cells.keySet()){
            minX=Math.min(minX,p.getX());maxX=Math.max(maxX,p.getX());
            minZ=Math.min(minZ,p.getZ());maxZ=Math.max(maxZ,p.getZ());
        }
        int w=maxX-minX+1,h=maxZ-minZ+1;
        int size=Math.min(32,Math.min(156/w,140/h));
        int ox=110-w*size/2,oy=122-h*size/2;
        centered(g,note("overhead",w,h),110,41,INK,1,166);
        int right=ox+w*size,bottom=oy+h*size;
        g.fill(ox-3,oy-3,right+3,bottom+3,0x33b78b53);
        for(int i=0;i<=w;i++)g.fill(ox+i*size-1,oy-1,ox+i*size,bottom,0x55774630);
        for(int i=0;i<=h;i++)g.fill(ox-1,oy+i*size-1,right,oy+i*size,0x55774630);
        int color=step==3?0xff9a3023:0xff19635b;
        for(var e:cells.entrySet()){
            var p=e.getKey();var state=e.getValue();
            int kind=p.getY()>0?3:state.getBlock() instanceof AngledBoatFrameBlock?1:0;
            int x=ox+(p.getX()-minX)*size,y=oy+(p.getZ()-minZ)*size;
            if(kind>step) {
                if(kind==1)g.renderOutline(x,y,size-1,size-1,0x556b4026);
                continue;
            }
            cell(g,x,y,size,kind,state);
            if(hit(x,y,size,size)) {
                g.renderOutline(x-1,y-1,size+1,size+1,0xffac2a22);
                hint=note("cell",p.getZ()-minZ+1,p.getX()-minX+1,PlanMaterials.item(
                    kind==3?(ship==0||ship==2?"oarlock":"cleat"):kind==1?"watercraft_frame_angled":"watercraft_frame_flat").getDescription());
            }
        }
        int x=ox-minX*size,y=oy-minZ*size;
        g.renderOutline(x-1,y-1,size+1,size+1,0xffb5261b);
        if(size>9)g.renderOutline(x,y,size-1,size-1,0xffb5261b);
        centered(g,tr("origin"),110,200,RED,1,165);
        centered(g,tr("scale"),110,212,INK,1,165);
        label(g,tr("turn"),33,226,75,PlanBook.guide(minecraft.player)==null,()->{
            page=page/4*4+(page+1)%4;
            preview=PlanBook.layout(net.minecraft.core.BlockPos.ZERO,page);
        });
        if(PlanBook.guide(minecraft.player)!=null)
            label(g,tr("clear"),111,226,82,true,()->select(-1));
        else label(g,tr("pin"),111,226,82,true,()->select(page));
        centered(g,note("step",step+1,STAGES.length),330,18,RED,1,160);
        rule(g,330,33);
        centered(g,tr(STAGES[step]),330,42,color,1.22F,171);
        boolean oars=ship==0||ship==2;
        int flat=0,side=0,fittings=0;
        for(var e:cells.entrySet()){
            if(e.getKey().getY()!=0)fittings++;
            else if(e.getValue().getBlock() instanceof AngledBoatFrameBlock)side++;
            else flat++;
        }
        int perFlat=4*BuildCosts.count(minecraft.level,12),perSide=4*BuildCosts.count(minecraft.level,11);
        Item block=switch(step) {
            case 0 -> PlanMaterials.item("watercraft_frame_flat");
            case 1 -> PlanMaterials.item("watercraft_frame_angled");
            case 2 -> plan.wood().getDeckItem();
            default -> PlanMaterials.item(oars?"oarlock":"cleat");
        };
        int count=switch(step){case 0->flat;case 1->side;case 2->perFlat*flat+perSide*side;default->fittings;};
        g.pose().pushPose();g.pose().translate(245,63,0);g.pose().scale(1.7F,1.7F,1);
        g.renderItem(block.getDefaultInstance(),0,0);g.pose().popPose();
        if(hit(244,62,28,28))hovered=block.getDefaultInstance();
        paragraph(g,block.getDescription(),279,61,133,2);
        g.drawString(font,Component.literal("× "+count),279,84,RED,false);
        paragraph(g,note(STAGES[step]+".how",perFlat,perSide),244,102,171,5);
        rule(g,330,160);
        var guide=PlanBook.guide(minecraft.player);
        boolean building=guide!=null && guide.page()==page;
        String tip=step==0 && !building ? "target"
            : step==0 && building ? "running" : STAGES[step]+".tip";
        paragraph(g,tr(tip),244,170,170,4);
        nav(g);
    }

    private void nav(GuiGraphics g) {
        label(g,tr("prev"),243,226,75,true,()->instruction(-1));
        label(g,tr("next"),324,226,87,true,()->instruction(1));
    }

    private void finish(GuiGraphics g,ShipyardPlan plan,int ship) {
        heading(g,110,name(ship));
        plate().draw(g,32,45,158,99,rotation,tilt,false);
        centered(g,note("step",5,5),110,154,RED,1,166);
        paragraph(g,tr(ship==0?"rowReady":"finish.how"),32,172,159,4);
        label(g,tr("journal"),39,226,142,true,()->browse(ship,0));
        if(ship==0){
            heading(g,330,tr("rowingTitle"));
            paragraph(g,tr("rowingHelp"),245,60,167,5);
            rule(g,330,128);
            paragraph(g,tr("rowingLoad"),245,148,167,5);
            nav(g);return;
        }
        heading(g,330,tr("finish"));
        var list=BuildSteps.assembly(plan);
        int y=43;
        for(var action:list){
            ItemStack stack=action.stack();
            if(hit(242,y,173,16)){g.fill(242,y,415,y+16,0x39c7853d);hovered=stack;}
            g.drawString(font,Integer.toString(1+(y-43)/16),244,y+4,RED,false);
            g.renderItem(stack,258,y);
            centered(g,action.name(),325,y+4,INK,1,94);
            g.drawString(font,"× "+stack.getCount(),378,y+4,RED,false);
            y+=16;
        }
        if(y<=171)paragraph(g,tr(ship==4?"brigLaunch":"finish.tip"),244,y+6,170,4);
        nav(g);
    }
    private void supplies(GuiGraphics g,ShipyardPlan plan,int ship) {
        heading(g,110,name(ship));
        plate().draw(g,31,43,161,101,rotation,tilt,false);
        centered(g,note("dimensions",plan.width(),plan.length()),110,160,RED,1,165);
        paragraph(g,tr("projectHelp"),33,177,154,4);
        label(g,tr("clear"),33,226,76,PlanBook.guide(minecraft.player)!=null,()->select(-1));
        label(g,tr("pin"),111,226,82,true,()->select(page));
        heading(g,330,tr("materials"));
        var items=PlanMaterials.supplies(plan);
        int[] counts=PlanMaterials.quantities(plan);
        for(int i=0;i<items.length;i++){
            int y=43+i*18;
            item(g,items[i],242,y,172);
            centered(g,items[i].getDescription(),316,y+4,INK,1,109);
            g.drawString(font,"× "+counts[i],374,y+4,RED,false);
        }
        label(g,tr("lines"),251,226,142,true,()->{step=0;browse(ship,1);});
    }
    // Whole-pixel brass inlays, from bow to stern. Nine rows per stamp.
    private static final String[] STAMPS={
        "000 002 004 008 1ff 0fe 07c 100 0ee", // dinghy
        "010 018 01c 05e 0de 1df 010 1ff 07e",
        "010 038 07c 0fe 1ef 1ef 0fe 082 044",
        "000 07c 07c 1ff 155 1ff 0fe 07c 000",
        "044 076 077 044 0ee 0ff 044 1ff 07e",
        "000 000 039 07b 0df 07b 039 000 000",
        "000 0ee 1ff 111 111 111 1ff 0ee 010",
        "038 07c 0fe 1df 18e 044 020 040 080",
        "0fe 1ff 101 1ff 111 111 101 1ff 000",
        "101 082 044 028 010 06c 0aa 0aa 044",
        "01f 021 045 081 101 082 044 028 010" // name tag
    };
    private static final int[][] INLAYS=java.util.Arrays.stream(STAMPS)
        .map(s->java.util.Arrays.stream(s.split(" ")).mapToInt(b->Integer.parseInt(b,16)).toArray()).toArray(int[][]::new);
    private final Binding.Ribbon[] ribbons=new Binding.Ribbon[STAMPS.length];
    private int pulled=-1;
    private static final String[] SECTIONS={"journal","lines","materials","care","style"};
    private static final int[] DYES={0xffa02d2e,0xffb28024,0xff333c78,0xff28634f,0xff773f80};

    private void tabs(int x,int y) {
        int over=volume.ribbonAt(x,y);
        for(int i=0;i<ribbons.length;i++){
            boolean top=i<6,selected=top?i==page/4:i-6==spread,hot=i==over;
            int mid=top?(i==0?7:Binding.axis(i)):62+(i-6)*34;
            int root=top?0:440,sign=top?-1:1;
            int length=(top?31:46)+(selected?4:0);
            int half=top?10:15;
            int dye=top?RIBBON[i]:DYES[i-6];
            ribbons[i]=new Binding.Ribbon(mid,half,root,root+sign*length,0,dye,i,top,hot||pulled==i,selected);
            if(hot)hint=top?name(i):tr(SECTIONS[i-6]);
        }
    }

    private void care(GuiGraphics g) {
        heading(g,110,tr("care"));
        heading(g,330,tr("salvage"));
        item(g,Items.SHEARS,31,50,24);
        item(g,PlanMaterials.item("barnacle"),73,50,24);
        item(g,PlanMaterials.item("barnacle_cluster"),115,50,24);
        paragraph(g,tr("growth"),30,90,170,5);
        rule(g,110,147);
        paragraph(g,tr("shear"),30,161,170,5);
        item(g,Items.CHEST,247,50,24);
        item(g,Items.BARREL,289,50,24);
        item(g,Items.FURNACE,331,50,24);
        paragraph(g,tr("afloat"),244,90,170,5);
        rule(g,330,147);
        paragraph(g,tr("sunken"),244,161,170,5);
        label(g,tr("journal"),33,226,154,true,()->browse(page/4,0));
        label(g,tr("style"),246,226,164,true,()->browse(page/4,4));
    }

    private void style(GuiGraphics g) {
        heading(g,110,tr("nameHull"));
        heading(g,330,tr("sailStyle"));
        item(g,Items.ANVIL,30,48,18);
        item(g,Items.NAME_TAG,55,48,18);
        paragraph(g,tr("naming"),30,71,170,5);
        rule(g,110,129);
        item(g,Items.BLUE_DYE,30,140,18);
        item(g,Items.WATER_BUCKET,55,140,18);
        paragraph(g,tr("paintHull"),30,163,170,5);
        item(g,Items.WHITE_WOOL,244,48,18);
        item(g,Items.RED_WOOL,269,48,18);
        paragraph(g,tr("sailWool"),244,71,170,5);
        rule(g,330,129);
        item(g,Items.RED_DYE,244,140,18);
        item(g,Items.YELLOW_DYE,269,140,18);
        paragraph(g,tr("sailDyes"),244,163,170,5);
        label(g,tr("care"),33,226,154,true,()->browse(page/4,3));
        label(g,tr("lines"),246,226,164,true,()->{step=0;browse(page/4,1);});
    }
    @Override public void render(GuiGraphics g,int mouseX,int mouseY,float delta) {
        if(minecraft.player==null)return;
        volume.position(width,height);
        mx=volume.pageX(mouseX,mouseY);my=volume.pageY(mouseY);
        hint=null; hovered=ItemStack.EMPTY; areas.clear();
        int ship=page/4;
        var plan=ShipyardPlan.GUIDES.get(ship);
        volume.begin(g);
        try {
            // The parchment and embroidery contain thousands of tiny strokes.
            // Submit each pass together instead of flushing every pixel.
            g.drawManaged(()->paper(g));
            if(spread==0)journal(g,plan,ship);
            else if(spread==3)care(g);
            else if(spread==4)style(g);
            else if(spread==2)supplies(g,plan,ship);
            else if(step==4)finish(g,plan,ship);
            else scheme(g,plan,ship);
        } finally { volume.finish(g); }
        tabs(mouseX,mouseY);
        volume.render(g,ribbons,INLAYS);
        volume.arms(g);
        if(!dragging&&pulled<0)g.drawCenteredString(font,tr("controls"),width/2,height-12,0xfff4e3b8);
        if(!hovered.isEmpty())g.renderTooltip(font,hovered,mouseX,mouseY);
        else if(hint!=null)g.renderTooltip(font,hint,mouseX,mouseY);
    }

    private static PlanBook.Guide tracked;
    private static boolean assembledFrame;
    private static long checkUntil;
    private static int activeStep, remaining, total, conflicts;

    static void progress(Minecraft mc,GuiGraphics g) {
        if(aiming(mc)){
            var line=tr(draft==null?"aim":"move");
            int x=g.guiWidth()/2,y=g.guiHeight()-94;
            int w=mc.font.width(line)/2+6;
            g.fill(x-w,y-3,x+w,y+11,0xc5161e20);
            g.drawCenteredString(mc.font,line,x,y,0xffffebbd);
            return;
        }
        if (tracked==null || PlanBook.guide(mc.player)!=tracked || mc.player.isSpectator()
                || !tracked.center().closerToCenterThan(mc.player.position(),40))return;
        Component line=conflicts>0 ? note("repair",conflicts) : remaining==0 ? tr("check")
            : note("progress",activeStep+1,tr(STAGES[activeStep]),total-remaining,total);
        int x=g.guiWidth()/2,y=g.guiHeight()-94;
        int w=mc.font.width(line)/2+6;
        g.fill(x-w,y-3,x+w,y+11,0xb2161e20);
        g.drawCenteredString(mc.font,line,x,y,conflicts>0||remaining==0?0xffff9a81:0xffffebbd);
    }

    private static boolean frame(BlockState state) {
        return state.getBlock() instanceof FlatBoatFrameBlock || state.getBlock() instanceof AngledBoatFrameBlock;
    }
    private static boolean matches(BlockState actual,BlockState goal) {
        if(goal.getBlock() instanceof FlatBoatFrameBlock)return actual.getBlock() instanceof FlatBoatFrameBlock;
        if(goal.getBlock() instanceof AngledBoatFrameBlock)return FrameTimber.joins(actual,goal);
        return actual.is(goal.getBlock()) && actual.getValue(AbstractHullSideBlock.FACING)==goal.getValue(AbstractHullSideBlock.FACING);
    }

    // A slim shaft and one solid triangular head, in the plane of the keel.
    private static void arrow(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer out, float w, float alpha) {
        ribbon(pose,out,alpha, -w,-.94F,-w,.22F,w,.22F,w,-.94F);
        float edge=.36F+w;
        ribbon(pose,out,alpha, -edge,.22F,0,.91F+w,edge,.22F,0,.22F);
    }

    private static void ribbon(PoseStack pose, com.mojang.blaze3d.vertex.VertexConsumer out, float alpha, float... xz) {
        for(int i=0;i<8;i+=2)
            ShipVertices.emitRGBA(out,pose.last(),xz[i],0,xz[i+1],.5F,.5F,0,1,0,1F,.82F,.27F,alpha,0xf000f0);
    }

    public static void project(PoseStack pose) {
        var mc=Minecraft.getInstance();
        boolean moving=aiming(mc);
        if(mc.player==null || mc.level==null || mc.options.hideGui) return;
        if(moving && mc.screen==null) {
            boolean down=com.mojang.blaze3d.platform.InputConstants.isKeyDown(mc.getWindow().getWindow(),org.lwjgl.glfw.GLFW.GLFW_KEY_R);
            if(down&&!rotateDown)rotateDraft();else aim();
            rotateDown=down;
        }
        var guide=moving?draft:PlanBook.guide(mc.player);
        if(guide==null || !guide.center().closerToCenterThan(mc.player.position(),40)) return;
        boolean allFrames=false;
        if(!moving) {
            if(tracked!=guide){tracked=guide;assembledFrame=false;checkUntil=0;}
            boolean any=false;
            int placed=0,flat=0,bases=0,sides=0,edges=0,done=0,hardware=0,mounted=0;
            for(var entry:guide.cells().entrySet()) {
                var state=mc.level.getBlockState(entry.getKey());
                var goal=entry.getValue();
                if(entry.getKey().getY()!=guide.center().getY()) {
                    hardware++;
                    if(matches(state,goal)) mounted++;
                    continue;
                }
                boolean present=frame(state);
                any|=present;
                if(present)placed++;
                if(goal.getBlock() instanceof FlatBoatFrameBlock){
                    flat++;
                    if(matches(state,goal))bases++;
                } else {
                    sides++;
                    if(matches(state,goal))edges++;
                }
                if(state.getBlock() instanceof ProcessedBoatFrame && ProcessedBoatFrame.isFullyProcessed(state))done++;
            }
            // Corner states are provisional until both neighbours have been installed.
            activeStep=bases<flat?0:placed<flat+sides||edges<sides?1:done<flat+sides?2:3;
            allFrames=placed==flat+sides;
            total=switch(activeStep){case 0->flat;case 1->sides;case 2->flat+sides;default->hardware;};
            remaining=total-switch(activeStep){case 0->bases;case 1->edges;case 2->done;default->mounted;};
            conflicts=0;
            if(done==flat+sides)assembledFrame=true;
            if(assembledFrame && !any) {
                assembledFrame=false;
                checkUntil=mc.level.getGameTime()+60;
            }
            if(!any && checkUntil>mc.level.getGameTime() && !mc.level.getEntities(
                mc.player,new AABB(guide.center()).inflate(2),entity ->
                    entity instanceof com.yab1oko.yblkships.rowboat.YblkRowboat ||
                    entity instanceof com.yab1oko.yblkships.drakkar.WoodenShip ||
                    entity instanceof SloopBuild).isEmpty()) {
                page=guide.page();remembered=4;section=1;
                PlanBook.select(mc.player,-1);
                mc.player.connection.sendCommand("shipplan -1");
                tracked=null;
                return;
            }
        }
        int stage=moving?0:activeStep;
        var camera=mc.gameRenderer.getMainCamera().getPosition();
        var buffers=mc.renderBuffers().bufferSource();
        var layer=RenderType.entityTranslucent(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS);
        var ghosts=buffers.getBuffer(layer);
        var warning=new java.util.ArrayList<net.minecraft.core.BlockPos>();
        var accent=new java.util.ArrayList<AABB>();
        pose.pushPose();
        pose.translate(-camera.x,-camera.y,-camera.z);
        for(var entry:guide.cells().entrySet()) {
            var pos=entry.getKey();
            var state=mc.level.getBlockState(pos);
            var goal=entry.getValue();
            boolean fitting=pos.getY()>guide.center().getY();
            boolean side=goal.getBlock() instanceof AngledBoatFrameBlock;
            if(stage==2) {
                if(fitting || state.getBlock() instanceof ProcessedBoatFrame && ProcessedBoatFrame.isFullyProcessed(state))continue;
            } else {
                if((moving?fitting:stage!=(fitting?3:side?1:0)) || matches(state,goal))continue;
                if(!state.canBeReplaced()) {
                    if(moving || !side || !(state.getBlock() instanceof AngledBoatFrameBlock) || allFrames)warning.add(pos);
                    continue;
                }
                if(!fitting) {
                    var bare=FrameBlocks.get(side?"watercraft_frame_angled":"watercraft_frame_flat").defaultBlockState();
                    if(side)bare=bare.setValue(AngledBoatFrameBlock.FACING,goal.getValue(AngledBoatFrameBlock.FACING))
                        .setValue(AngledBoatFrameBlock.SHAPE,goal.getValue(AngledBoatFrameBlock.SHAPE));
                    goal=bare;
                }
            }
            boolean focus=mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit &&
                pos.equals(stage==2?hit.getBlockPos():hit.getBlockPos().relative(hit.getDirection()));
            boolean amber=stage>=2;
            if(stage==2) {
                // Outlines remain readable over a waterlogged wooden frame.
                accent.add(new AABB(pos).deflate(.045).contract(0,side?0:.45,0));
            } else if(focus || fitting || pos.equals(guide.center())&&stage==0)
                accent.add(fitting?new AABB(pos).deflate(.05).contract(0,.68,0):
                    new AABB(pos).deflate(.018).contract(0,side?0:.46,0));
            float size=stage==2?1.014F:.975F;
            pose.pushPose();
            pose.translate(pos.getX()+.5,pos.getY()+.5,pos.getZ()+.5);
            pose.scale(size,size,size);
            pose.translate(-.5,-.5,-.5);
            ghost(mc,pose.last(),ghosts,goal,amber,focus?.85F:fitting?.8F:amber?.54F:.55F);
            pose.popPose();
        }
        buffers.endBatch(layer);
        if(!moving)conflicts=warning.size();
        if(moving && ShipyardPlan.GUIDES.get(page/4).large()!=null) {
            var forward=net.minecraft.world.level.block.Rotation.values()[page%4].rotate(net.minecraft.core.Direction.SOUTH);
            var center=net.minecraft.world.phys.Vec3.atCenterOf(guide.center());
            pose.pushPose();
            pose.translate(center.x,center.y+.74+.045*Math.sin(mc.level.getGameTime()*.15),center.z);
            pose.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-forward.toYRot()));
            var white=net.minecraft.resources.ResourceLocation.tryParse("minecraft:textures/block/white_concrete.png");
            var core=RenderType.entityTranslucent(white);
            arrow(pose,buffers.getBuffer(core),.10F,.89F);
            buffers.endBatch(core);
            pose.translate(0,.012,0);
            var glow=RenderType.entityTranslucentEmissive(white);
            arrow(pose,buffers.getBuffer(glow),.145F,.19F);
            buffers.endBatch(glow);
            pose.popPose();
        }
        var lines=buffers.getBuffer(RenderType.lines());
        for(var pos:warning) LevelRenderer.renderLineBox(pose,lines,new AABB(pos).inflate(.006),1,.13F,.08F,1);
        for(var box:accent) LevelRenderer.renderLineBox(pose,lines,box,1,.84F,.3F,.95F);
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    // Use the resource pack's actual baked model, including its rotated stair corners.
    private static final net.minecraft.core.Direction[] FACES=net.minecraft.core.Direction.values();
    private static final net.minecraft.util.RandomSource RANDOM=net.minecraft.util.RandomSource.create(42L);
    private static void ghost(Minecraft mc,PoseStack.Pose pose,com.mojang.blaze3d.vertex.VertexConsumer out,
                              BlockState state,boolean amber,float opacity) {
        var model=mc.getBlockRenderer().getBlockModel(state);
        for(int face=-1;face<FACES.length;face++) {
            RANDOM.setSeed(42L);
            for(var quad:model.getQuads(state,face<0?null:FACES[face],RANDOM)) {
                var n=quad.getDirection();
                int[] v=quad.getVertices();
                int stride=v.length/4;
                for(int k=0;k<v.length;k+=stride) {
                    ShipVertices.emitRGBA(out,pose,Float.intBitsToFloat(v[k]),Float.intBitsToFloat(v[k+1]),
                        Float.intBitsToFloat(v[k+2]),Float.intBitsToFloat(v[k+4]),Float.intBitsToFloat(v[k+5]),
                        n.getStepX(),n.getStepY(),n.getStepZ(),amber?1:.27F,amber?.79F:1,amber?.29F:1,opacity,0xf000f0);
                }
            }
        }
    }
}
