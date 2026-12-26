package com.yab1oko.yblkships.client;

import java.util.Properties;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class ShipSettings extends Screen {
    public static final KeyMapping KEY=new KeyMapping("view.yblk_ships.menu",org.lwjgl.glfw.GLFW.GLFW_KEY_K,"YBLK Ships");
    private final Properties pending=new Properties();
    private Button done;
    private static Component tr(String key) {return Component.translatable("view.yblk_ships."+key);}
    private final Screen parent;

    public ShipSettings() {
        this(null);
    }

    @Override public void onClose() {
        minecraft.setScreen(parent);
    }

    public ShipSettings(Screen parent) {
        super(tr("menu"));
        this.parent=parent;
        for(String k:ViewOptions.KEYS) pending.setProperty(k,ViewOptions.setting(k));
    }
    private int cornerIndex() { return Integer.parseInt(pending.getProperty("corner",Integer.toString(ViewOptions.corner))); }
    private Component corner() { return tr("corner"+cornerIndex()); }
    private boolean valid() {
        double[] min={0,0,.5,0,0,24},max={8192,8192,2,1,2,160};
        for(int i=0;i<6;i++) try {
            double n=Double.parseDouble(pending.getProperty(ViewOptions.KEYS[i]));
            if(!Double.isFinite(n)||n<min[i]||n>max[i])return false;
        } catch(NumberFormatException e){return false;}
        return true;
    }
    protected void init(){
        int top=height/2-86;
        for(int i=0;i<ViewOptions.KEYS.length;i++){
            String k=ViewOptions.KEYS[i]; int x=width/2-150+(i%2)*152,y=top+i/2*20;
            if(i<6){
                var field=addRenderableWidget(new EditBox(font,x+102,y,44,18,tr(k)));
                field.setValue(pending.getProperty(k));
                field.setResponder(v->{pending.setProperty(k,v);if(done!=null)done.active=valid();});
            } else {
                var b=addRenderableWidget(Button.builder(toggle(k),btn->{
                    pending.setProperty(k,String.valueOf(!Boolean.parseBoolean(pending.getProperty(k))));
                    btn.setMessage(toggle(k));
                }).bounds(x,y,148,19).build());
            }
        }
        addRenderableWidget(Button.builder(corner(), b -> {
            pending.setProperty("corner",Integer.toString((cornerIndex()+1)%4));
            b.setMessage(corner());
        }).bounds(width/2+2,top+140,148,19).build());
        done=addRenderableWidget(Button.builder(Component.translatable("gui.done"),b->{
            try{ ViewOptions.apply(pending);onClose(); }
            catch(java.io.IOException e){com.mojang.logging.LogUtils.getLogger().warn("Saving ship settings",e);b.setMessage(tr("error"));}
        }).bounds(width/2-150,top+164,148,20).build());
        done.active=valid();
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"),b->onClose()).bounds(width/2+2,top+164,148,20).build());
    }
    private Component toggle(String k){return tr(k).copy().append("  ").append(Component.translatable(Boolean.parseBoolean(pending.getProperty(k))?"options.on":"options.off"));}
    @Override public void renderBackground(GuiGraphics g,int mx,int my,float delta){
        super.renderBackground(g,mx,my,delta);int top=height/2-86;
        g.drawCenteredString(font,title,width/2,top-16,0xffefd7ac);
        for(int i=0;i<6;i++) g.drawString(font,tr(ViewOptions.KEYS[i]),width/2-150+i%2*152,top+i/2*20+5,0xffefd7ac);
    }
}
