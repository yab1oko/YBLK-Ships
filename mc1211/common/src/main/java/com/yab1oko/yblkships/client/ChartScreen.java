package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.*;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.client.gui.components.Tooltip;

public final class ChartScreen extends AbstractContainerScreen<SailMenu> {
    private static final String[] GROUPS={"all","lower","upper","jib"};
    private final CabinEntrance desk;
    private final WoodenShip ship;
    private final Consumer<ChartCourse> send;
    private int x,y,base,ink,motif,group,revision,waiting;
    private Button apply,main,jib;
    private int page;
    private final java.util.List<String> banners=new java.util.ArrayList<>();

    private int total() { return SailDesign.COUNT+banners.size(); }
    private int pages() { return (total()+15)/16; }
    private SailDesign design(int index) {
        return index<SailDesign.COUNT ? new SailDesign(base,ink,index)
            : new SailDesign(base,ink,SailDesign.COUNT,banners.get(index-SailDesign.COUNT));
    }

    private void turn(int by) { page=Math.floorMod(page+by,pages()); }

    @Override public boolean mouseScrolled(double mx,double my,double horizontal,double delta) {
        if (mx>=x+8 && mx<x+142 && my>=y+65 && my<y+145 && delta!=0) {
            turn(delta<0?1:-1);
            return true;
        }
        return super.mouseScrolled(mx,my,horizontal,delta);
    }
    private final Button[] tabs=new Button[4];

    static Component tr(String id) { return Component.translatable("canvas.yblk_ships."+id); }

    private static Component text(String key,Object... args) {
        return Component.translatable("chart.yblk_ships."+key,args);
    }

    static Component course(WoodenShip ship, BlockPos target) {
        double dx = target.getX()+.5-ship.getX(), dz = target.getZ()+.5-ship.getZ();
        double distance = Math.hypot(dx,dz);
        Component course = distance < 3 ? text("arrived") : text("course", ChartCourse.bearing(dx,dz), Math.round(distance));
        int index = ChartCourse.active(ship);
        if (index < 0 || !target.equals(ship.destination())) return course;
        String label = ChartCourse.points(ship).getCompound(index).getString("Name");
        return Component.literal(label.isEmpty() ? "" : label + " · ").append(course)
            .append(distance < 3 && index+1 < ChartCourse.points(ship).size() ? text("next") : Component.empty());
    }

    public ChartScreen(SailMenu menu,Inventory inventory,Component title,Consumer<ChartCourse> send) {
        super(menu,inventory,title);
        imageWidth=308;
        imageHeight=234;
        desk=menu.desk;
        ship=desk!=null && desk.hull() instanceof WoodenShip vessel ? vessel:null;
        this.send=send;
        if(ship==null) return;
        revision=ship.route().getInt("Revision");
        var resources=net.minecraft.client.Minecraft.getInstance().getResourceManager();
        ship.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN).keySet().stream()
            .filter(key->!key.getNamespace().equals("minecraft") && key.toString().length()<=256)
            .filter(key->resources.getResource(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(key.getNamespace(),
                "textures/entity/banner/"+key.getPath()+".png")).isPresent())
            .map(Object::toString).sorted().forEach(banners::add);
        choose(0);
    }

    private void choose(int index) {
        group=index;
        var design=SailDesign.read(ship,group);
        motif=design.motif();
        if (motif>=SailDesign.COUNT) {
            int bannerIndex=banners.indexOf(design.banner());
            motif=bannerIndex<0?0:SailDesign.COUNT+bannerIndex;
        }
        page=motif/16;
        updateColors();
    }

    private void updateColors() {
        var current=SailDesign.read(ship,group);
        base=menu.color(0)<0 ? current.base():menu.color(0);
        ink=menu.color(1)<0 ? current.ink():menu.color(1);
        if(ink==base && menu.color(1)<0) ink=base==0?14:0;
        if(ink==base && menu.color(0)<0) base=ink==0?14:0;
    }

    private SailDesign selection() { return design(motif); }

    private void setSail(boolean bow) {
        int command=(bow?2:0)+(SailOrder.icon(ship,bow)==16?0:1);
        send.accept(new ChartCourse(desk.getId(),null,ChartCourse.Action.SET_SAIL,command,"",revision));
    }

    private Component status(boolean bow) {
        return tr((SailOrder.icon(ship,bow)==16?"furl":"raise")+(bow?"_jib":"_main"));
    }

    @Override protected void init() {
        super.init();
        if(ship==null) return;
        x=leftPos;
        y=topPos;
        main=addRenderableWidget(Button.builder(status(false),b->setSail(false)).bounds(x+9,y+24,143,18).build());
        jib=addRenderableWidget(Button.builder(status(true),b->setSail(true)).bounds(x+156,y+24,143,18).build());
        for (int i=0;i<4;i++) {
            int target=i;
            tabs[i]=addRenderableWidget(Button.builder(tr(GROUPS[i]),b->{ choose(target); refresh(); })
                .bounds(x+9+73*i,y+45,71,17).build());
        }
        addRenderableWidget(Button.builder(Component.literal("<"),b->turn(-1)).tooltip(Tooltip.create(tr("prev"))).bounds(x+146,y+127,20,16).build());
        addRenderableWidget(Button.builder(Component.literal(">"),b->turn(1)).tooltip(Tooltip.create(tr("next"))).bounds(x+225,y+127,20,16).build());
        apply=addRenderableWidget(Button.builder(tr("apply"),b->{
            send.accept(new ChartCourse(desk.getId(),null,ChartCourse.Action.PAINT,selection().command(group),selection().banner(),revision));
            waiting=40;
            refresh();
        }).bounds(x+183,y+204,115,20).build());
        refresh();
    }

    private void refresh() {
        updateColors();
        boolean edit=minecraft.player!=null && minecraft.player.mayBuild() && !(ship instanceof Brig b && b.raider());
        if (ship instanceof Drakkar) {
            jib.visible=false;
            main.setWidth(290);
            for (Button tab:tabs) tab.visible=false;
        }
        main.setMessage(status(false));
        jib.setMessage(status(true));
        main.active=jib.active=edit && waiting==0;
        for(int i=0;i<4;i++) tabs[i].active=i!=group && waiting==0;
        var choice=selection();
        boolean same=choice.applied(ship,group);
        apply.setMessage(tr(same?"applied":"apply"));
        apply.active=edit && waiting==0 && menu.ready(choice) && !same;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override protected void containerTick() {
        if (ship==null || !menu.stillValid(minecraft.player)) {
            onClose();
            return;
        }
        int current=ship.route().getInt("Revision");
        if (revision!=current) {
            revision=current;
            waiting=0;
            choose(group);
        } else if (waiting>0) waiting--;
        refresh();
    }

    private int tile(int mx,int my) {
        int dx=mx-x-10,dy=my-y-66;
        if(dx<0 || dy<0 || dx>=132 || dy>=80 || dx%33>=31 || dy%20>=18) return -1;
        int index=page*16+dx/33+dy/20*4;
        return index<total()?index:-1;
    }

    @Override public boolean mouseClicked(double mx,double my,int button) {
        int index=tile((int)mx,(int)my);
        if(button==0 && waiting==0 && index>=0 && menu.getCarried().isEmpty()) {
            motif=index;
            refresh();
            return true;
        }
        return super.mouseClicked(mx,my,button);
    }

    private void patch(GuiGraphics g,int left,int top,int w,int h,int index,boolean selected) {
        g.fill(left-1,top-1,left+w+1,top+h+1,selected?0xfff9d24b:0xff4a311f);
        g.blit(SailFabric.preview(design(index),w,h),left,top,w,h,0,0,128,64,128,64);
    }

    @Override protected void renderLabels(GuiGraphics g,int mx,int my) {}

    @Override protected void renderBg(GuiGraphics g,float delta,int mx,int my) {
        g.fill(x,y,x+308,y+234,0xff301e14);
        g.fill(x+2,y+2,x+306,y+232,0xff956138);
        g.fill(x+5,y+5,x+303,y+229,0xffefdaac);
        g.fill(x+8,y+7,x+300,y+22,0xff493324);
        var name=ship.hasCustomName() ? ship.getDisplayName() : ship.getType().getDescription();
        g.drawString(font,font.plainSubstrByWidth(name.getString(),111),x+12,y+11,0xffffe2a2,false);
        int hp=Math.max(0,Math.min(100,Math.round((1-ship.damageFraction())*100)));
        g.drawString(font,tr("hull"),x+128,y+11,0xffffe2a2,false);
        g.fill(x+173,y+11,x+256,y+19,0xff24170f);
        g.fill(x+174,y+12,x+174+81*hp/100,y+18,hp>60?0xff7ac075:hp>30?0xffedb346:0xffe26848);
        for(int i=1;i<10;i++) g.fill(x+174+i*8,y+12,x+175+i*8,y+18,0x70493224);
        g.drawString(font,hp+"%",x+262,y+11,0xffffe2a2,false);
        if (!(ship instanceof Drakkar)) g.fill(x+9+73*group,y+62,x+80+73*group,y+64,0xff9f4b24);
        g.fill(x+8,y+65,x+142,y+146,0xff725336);
        int hover=tile(mx,my);
        for(int i=page*16;i<Math.min(total(),page*16+16);i++) {
            int l=x+11+i%4*33,t=y+67+i%16/4*20;
            if(i==motif || i==hover) g.fill(l-2,t-2,l+31,t+18,i==motif?0xfff9d24b:0xffffffff);
            patch(g,l,t,29,16,i,i==motif);
        }
        g.fill(x+144,y+65,x+247,y+146,0xff253b40);
        g.fill(x+147,y+68,x+244,y+71,0xffbc8b54);
        patch(g,x+150,y+71,91,51,hover<0?motif:hover,false);
        g.fill(x+147,y+122,x+244,y+125,0xffbc8b54);
        g.drawCenteredString(font,tr("page").getString()+" "+(page+1)+"/"+pages(),x+195,y+131,0xfff9e3b2);
        for(int row=0;row<2;row++) {
            String label=tr(row==0?"base":"ink").getString();
            g.drawString(font,label,x+276-font.width(label)/2,y+68+38*row,0xff452c1b,false);
        }
        for(var slot:menu.slots) {
            int l=x+slot.x,t=y+slot.y;
            g.fill(l-1,t-1,l+17,t+17,0xff704a30);
            g.fill(l,t,l+17,t+17,0xfffff1cb);
            g.fill(l,t,l+16,t+16,slot.index<2?0xffb3926c:0xffc7ad84);
        }
        g.fill(x+177,y+150,x+179,y+225,0xffbf9a69);
        String msg=menu.color(0)<0?"put_base":motif!=0 && menu.color(1)<0?"put_ink":
            motif!=0 && base==ink?"different":minecraft.player.getAbilities().instabuild?"free":"cost";
        g.drawWordWrap(font,tr(msg),x+184,y+154,113,0xff493324);
        if (ship instanceof Drakkar) {
            g.fill(x+222,y+182,x+258,y+201,0xff795333);
            g.blit(SailFabric.preview(SailDesign.read(ship),34,17),x+223,y+183,34,17,0,0,128,64,128,64);
            return;
        }
        for(int index=1;index<=3;index++) {
            var current=SailDesign.read(ship,index);
            int l=x+184+(index-1)*39;
            g.fill(l-1,y+182,l+35,y+201,0xff795333);
            g.blit(SailFabric.preview(current,34,17),l,y+183,34,17,0,0,128,64,128,64);
        }
    }

    @Override public void render(GuiGraphics g,int mx,int my,float delta) {
        if(ship==null) return;
        refresh();
        super.render(g,mx,my,delta);
        renderTooltip(g,mx,my);
        if(!menu.getCarried().isEmpty()) return;
        int hover=tile(mx,my);
        if(hover>=SailDesign.COUNT) g.renderTooltip(font,Component.literal(design(hover).banner()),mx,my);
        if(!(ship instanceof Drakkar) && mx>=x+183 && mx<x+299 && my>=y+182 && my<y+202)
            g.renderTooltip(font,tr(GROUPS[1+(mx-x-183)/39]),mx,my);
    }
}
