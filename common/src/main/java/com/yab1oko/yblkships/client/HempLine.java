package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class HempLine {
    private static final ResourceLocation HEMP = new ResourceLocation("yblk_ships", "textures/entity/sailing_sloop/3.png");

    // Keep the 16x512 braid UVs for every timber, including the turns on the drum.
    static int tint(com.yab1oko.yblkships.util.VanillaWood wood) {
        return switch (wood) {
            case CRIMSON -> 0xEB779A;
            case WARPED -> 0x65EAFF;
            case DARK_OAK, SPRUCE -> 0xCDAD94;
            default -> 0xFFFFFF;
        };
    }

    /** Preserve the authored UVs on static rigging as well as moving lines. */
    static VertexConsumer material(MultiBufferSource buffers, ResourceLocation texture,
                                   com.yab1oko.yblkships.util.VanillaWood wood) {
        VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(texture));
        if (!texture.equals(HEMP) && !texture.getPath().endsWith("/fishing_launch/10.png")) return out;
        int rgb = tint(wood);
        return rgb == 0xFFFFFF ? out : new DyedLine(out,rgb);
    }

    private record DyedLine(VertexConsumer out, int rgb) implements VertexConsumer {
        @Override public void vertex(float x, float y, float z, float r, float g, float b, float a,
                                     float u, float v, int overlay, int light, float nx, float ny, float nz) {
            out.vertex(x,y,z,r*(rgb>>16)/255F,g*((rgb>>8)&255)/255F,b*(rgb&255)/255F,a,
                       u,v,overlay,light,nx,ny,nz);
        }
        public VertexConsumer vertex(double x,double y,double z) { out.vertex(x,y,z); return this; }
        public VertexConsumer color(int r,int g,int b,int a) {
            out.color(r*(rgb>>16)/255,g*((rgb>>8)&255)/255,b*(rgb&255)/255,a);
            return this;
        }
        public VertexConsumer uv(float u,float v) { out.uv(u,v); return this; }
        public VertexConsumer overlayCoords(int u,int v) { out.overlayCoords(u,v); return this; }
        public VertexConsumer uv2(int u,int v) { out.uv2(u,v); return this; }
        public VertexConsumer normal(float x,float y,float z) { out.normal(x,y,z); return this; }
        public void endVertex() { out.endVertex(); }
        public void defaultColor(int r,int g,int b,int a) {
            out.defaultColor(r*(rgb>>16)/255,g*((rgb>>8)&255)/255,b*(rgb&255)/255,a);
        }
        public void unsetDefaultColor() { out.unsetDefaultColor(); }
    }

    public static void draw(PoseStack pose, MultiBufferSource buffers, Vec3 start, Vec3 end, double radius, double sag, int lightA, int lightB) {
        drawCurve(pose, buffers, start, end, radius, sag, lightA, lightB, null);
    }

    static void drawCurve(PoseStack pose, MultiBufferSource buffers, Vec3 start, Vec3 end, double radius,
                          double sag, int lightA, int lightB, Vec3[] points) {
        drawCurve(pose,buffers,start,end,radius,sag,lightA,lightB,points,com.yab1oko.yblkships.util.VanillaWood.OAK);
    }

    static void drawCurve(PoseStack pose, MultiBufferSource buffers, Vec3 start, Vec3 end, double radius,
                          double sag, int lightA, int lightB, Vec3[] points,com.yab1oko.yblkships.util.VanillaWood wood) {
        Vec3 delta = end.subtract(start);
        if (!(delta.lengthSqr() < 1.0E-9)) {
            Vec3 side = delta.horizontalDistanceSqr() < 1.0E-9 ? new Vec3(radius, 0.0, 0.0) : new Vec3(-delta.z, 0.0, delta.x).normalize().scale(radius);
            VertexConsumer out = buffers.getBuffer(RenderType.entityCutoutNoCull(HEMP));
            int rgb = tint(wood);
            double length = 0.0;
            Vec3 previous = start;

            // A taut line with constant light and linear UVs needs only one span.
            int segments = points != null ? points.length - 1 : sag == 0 && lightA == lightB ? 1
                    : Mth.clamp((int)(delta.length()*2 + sag*3), 2, 24);
            float red = (rgb >> 16) / 255F, green = ((rgb >> 8) & 255) / 255F, blue = (rgb & 255) / 255F;
            float u = (float)((1.0 + radius * 32.0 * 1.8) / 16.0);
            int previousLight = lightA;
            for (int j = 1; j <= segments; j++) {
                double t = (double)j / segments;
                Vec3 next = points != null ? points[j] : j == segments ? end
                        : start.add(delta.x*t, delta.y*t-sag*t*(1-t), delta.z*t);
                Vec3 vertical = next.subtract(previous).cross(side).normalize().scale(radius);
                double distance = next.distanceTo(previous);
                int nextLight = lightA == lightB ? lightA : LightTexture.pack(
                        Math.round(Mth.lerp((float)t, LightTexture.block(lightA), LightTexture.block(lightB))),
                        Math.round(Mth.lerp((float)t, LightTexture.sky(lightA), LightTexture.sky(lightB))));
                for (int axis = 0; axis < 2; axis++) {
                    Vec3 edge = axis == 0 ? side : vertical;
                    for (int corner = 0; corner < 4; corner++) {
                        boolean far = corner == 1 || corner == 2;
                        Vec3 v = far ? next : previous;
                        int sign = corner >= 2 ? 1 : -1;
                        ShipVertices.emitColor(out, pose.last(),
                                (float)(v.x + sign*edge.x), (float)(v.y + sign*edge.y), (float)(v.z + sign*edge.z),
                                sign > 0 ? u : .0625F, (float)((length + (far ? distance : 0)) * 1.8 / 32),
                                0, 1, 0, red, green, blue, far ? nextLight : previousLight);
                    }
                }
                previousLight = nextLight;
                length += distance;
                previous = next;
            }
        }
    }
}
