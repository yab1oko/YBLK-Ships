package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/** Immediate quads used only between GuiGraphics.flush calls. */
final class FolioQuads {
    private final Matrix4f pose;
    private BufferBuilder buf;
    private boolean textured;
    FolioQuads(Matrix4f pose) { this.pose=pose; }
    void begin(boolean texture) {
        textured=texture;
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        if (texture) RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        else RenderSystem.setShader(GameRenderer::getPositionColorShader);
        var format=texture?DefaultVertexFormat.POSITION_TEX_COLOR:DefaultVertexFormat.POSITION_COLOR;
        buf=Tesselator.getInstance().getBuilder();
        buf.begin(VertexFormat.Mode.QUADS,format);
    }
    void vertex(float x,float y,float z,float u,float v,int color) {
        buf.vertex(pose,x,y,z);
        if (textured) buf.uv(u,v);
        buf.color(color).endVertex();
    }
    void end() {
        BufferUploader.drawWithShader(buf.end());
        RenderSystem.enableCull();
    }
    static int light(int rgb,float amount) {
        return 0xff000000 | Math.min(255,(int)((rgb>>16&255)*amount))<<16
            | Math.min(255,(int)((rgb>>8&255)*amount))<<8 | Math.min(255,(int)((rgb&255)*amount));
    }
}