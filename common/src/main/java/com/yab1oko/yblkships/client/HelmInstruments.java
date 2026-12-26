package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.WindField;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

public final class HelmInstruments {
    private static boolean introduced;

    private static String label(int id) {
        return net.minecraft.client.resources.language.I18n.get("ship.yblk_ships.hint." + id);
    }

    public static void draw(Minecraft mc, GuiGraphics g, Entity ship, float partial) {
        if (mc.screen != null || ViewOptions.opacity == 0) return;
        if (!introduced && ViewOptions.hints && mc.player != null) {
            introduced = true;
            mc.player.displayClientMessage(net.minecraft.network.chat.Component.translatable("chart.yblk_ships.controls",
                mc.options.keyUp.getTranslatedKeyMessage(),mc.options.keyLeft.getTranslatedKeyMessage(),
                mc.options.keyRight.getTranslatedKeyMessage(),mc.options.keyUse.getTranslatedKeyMessage()),true);
        }
        g.pose().pushPose();
        float scale = Math.min(ViewOptions.scale, g.guiWidth()/205F);
        float roomX=Math.max(0,g.guiWidth()-205*scale), roomY=Math.max(5*scale,g.guiHeight()-88*scale);
        float x=Math.min(ViewOptions.x,roomX), y=Math.min(ViewOptions.y,roomY);
        g.pose().translate((ViewOptions.corner&1)==0?x:roomX-x,
            Math.max(5*scale,(ViewOptions.corner&2)==0?y:roomY-y),0);
        g.pose().scale(scale,scale,1);
        g.setColor(1,1,1,ViewOptions.opacity);
        WindField wind = DimensionWind.sample(ship.level(), ship.blockPosition());
        float yaw = Mth.rotLerp(partial, ship.yRotO, ship.getYRot());
        // Minecraft yaw zero points south. Wind yaw is the travel vector, so its
        // meteorological source is already in compass degrees after wrapping.
        float heading = yaw + 180F;
        String[] points = net.minecraft.client.resources.language.I18n.get("hud.yblk_ships.points").split("\\|");
        String source = points.length==16 ? points[Math.round(wind.yaw()/22.5F)&15] : "";
        String course = direction(points, heading);
        String from = net.minecraft.client.resources.language.I18n.get("hud.yblk_ships.from");
        String bow = net.minecraft.client.resources.language.I18n.get("hud.yblk_ships.heading");
        var font = mc.font;
        int col=72+Math.max(ViewOptions.speed?font.width(label(20)):0,
            Math.max(font.width(bow),ViewOptions.wind?font.width(from):0));
        int end=col+font.width("99.9 "+label(21))+10;
        for(String point:points) end=Math.max(end,col+font.width(point)+34);
        int h=22+(ViewOptions.speed?14:0)+(ViewOptions.wind?14:0);
        int y0=25-h/2;
        g.pose().pushPose();
        g.pose().translate(0,y0,0);
        frame(g,end,h);
        g.fill(64,4,end-4,h-4,0xFFF1D8A5);
        for(int dy=17;dy<h-5;dy+=14)g.fill(67,dy,end-7,dy+1,0xFFC79E64);
        int row=7;
        if(ViewOptions.wind) {
            g.drawString(font,from,68,row,0xff863c24,false);
            g.drawString(font,wind.speed()<.015F?"–":source,col,row,0xff863c24,false);
            int bars=wind.speed()<.015F?0:Mth.clamp((int)Math.ceil(wind.speed()*3.2F),1,4);
            for(int i=0;i<4;i++) {
                int left=end-26+5*i;
                g.fill(left,row+5-i*2,left+3,row+8,i<bars?0xffab4822:0xffceb078);
            }
            row+=14;
        }
        g.drawString(font,bow,68,row,0xff14506a,false);
        g.drawString(font,course,col,row,0xff14506a,false);
        if(ViewOptions.speed) {
            double speed=Math.hypot(ship.getX()-ship.xo,ship.getZ()-ship.zo)*20;
            g.drawString(font,label(20),68,row+14,0xff50331a,false);
            g.drawString(font,String.format(java.util.Locale.ROOT,"%.1f ",speed)+label(21),col,row+14,0xff392619,false);
        }
        g.pose().popPose();
        dial(g,mc,heading,wind.speed()<.015F?Float.NaN:wind.yaw(),points);
        int next=56;
        if (ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat) {
            var hull = net.minecraft.network.chat.Component.translatable("ship.yblk_ships.hull_condition", Math.round(100*(1-boat.damageFraction())));
            g.fill(0,next,font.width(hull)+10,next+13,0xCE111B23);
            g.drawString(font,hull,5,next+3,0xFFF8E7C7);
            next+=15;
        } else if (ViewOptions.route && ship instanceof com.yab1oko.yblkships.drakkar.WoodenShip vessel && vessel.destination()!=null) {
            var route=ChartScreen.course(vessel,vessel.destination());
            g.fill(0,next,font.width(route)+12,next+13,0xCE111B23);
            g.drawString(font,route,6,next+3,0xFFF8E7C7);
            next+=15;
        }
        SailKeys.draw(g, ship, next);
        g.setColor(1,1,1,1);
        g.pose().popPose();
    }

    static void frame(GuiGraphics g, int width, int height) {
        g.fill(2,0,width-2,height,0xFF322416);
        g.fill(0,2,width,height-2,0xFF322416);
        g.fill(2,2,width-2,height-2,0xFF80552F);
        for(int dx:new int[]{2,width-4}) for(int dy:new int[]{2,height-4}) g.fill(dx,dy,dx+2,dy+2,0xFFF7CA73);
    }

    private static String direction(String[] points, float angle) {
        int bearing=Math.floorMod(Math.round(angle),360);
        int sector=Math.round(bearing/22.5F)&15;
        return (points.length==16 ? points[sector]+" \u00b7 " : "")+bearing+"\u00b0";
    }

    private static void dial(GuiGraphics g,Minecraft mc,float heading,float source,String[] points) {
        int cx=32,cy=25;
        for(int dy=-29;dy<=29;dy++) {
            int w=(int)Math.sqrt(29.5*29.5-dy*dy);
            g.fill(cx-w,cy+dy,cx+w+1,cy+dy+1,0xFF21140C);
            if(Math.abs(dy)<=27) {
                w=(int)Math.sqrt(27.5*27.5-dy*dy);
                g.fill(cx-w,cy+dy,cx+w+1,cy+dy+1,dy<0?0xFFF9C560:0xFFBA742A);
            }
            if(Math.abs(dy)<=25) {
                w=(int)Math.sqrt(25.5*25.5-dy*dy);
                g.fill(cx-w,cy+dy,cx+w+1,cy+dy+1,0xFFF3DDA9);
            }
        }
        for(int i=0;i<8;i++) {
            double a=i*Math.PI/4;
            int x=cx+(int)Math.round(19*Math.sin(a)), y=cy-(int)Math.round(19*Math.cos(a));
            if ((i&1)==0 && points.length==16) {
                String letter=points[i*2];
                g.drawString(mc.font,letter,x-mc.font.width(letter)/2,y-4,0xFF20160F,false);
            } else g.fill(x-1,y-1,x+1,y+1,0xFF97643A);
        }
        var pose=g.pose();
        pose.pushPose();
        pose.translate(cx+.5F,cy+.5F,0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(heading));
        // Two-tone bow, square stern.
        for(int j=0;j<14;j++) {
            int w=Math.min(4,j/2+1);
            g.fill(-w,j-10,0,j-9,0xFF123957);
            g.fill(0,j-10,w,j-9,0xFF197E98);
        }
        g.fill(-2,4,2,7,0xFF123957);
        pose.popPose();
        if (!ViewOptions.wind || !Float.isFinite(source)) return;
        pose.pushPose();
        pose.translate(cx+.5F,cy+.5F,0);
        pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(source));
        // The red chevron sits between the compass letters and the bow.
        for(int j=0;j<4;j++) {
            int w=5-j;
            g.fill(-w,j-14,-w+2,j-12,0xFFA72C17);
            g.fill(w-2,j-14,w,j-12,0xFFA72C17);
        }
        g.fill(-1,-10,1,-9,0xFFA72C17);
        pose.popPose();
    }
}
