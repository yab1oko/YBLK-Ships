package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;

final class HullLiveryRenderer {
    private static final RenderType STRIPE = RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("yblk_ships", "textures/entity/watercraft/brig/paint/white.png"));
    private static final Map<DrakkarRenderer.Batch, List<HullLiveryRenderer.Vertex>> BANDS = new WeakHashMap<>();

    private static List<HullLiveryRenderer.Point> clip(List<HullLiveryRenderer.Point> face, float edge, boolean keepAbove) {
        ArrayList<HullLiveryRenderer.Point> result = new ArrayList<>();
        if (face.isEmpty()) {
            return result;
        } else {
            HullLiveryRenderer.Point previous = face.get(face.size() - 1);

            for (HullLiveryRenderer.Point current : face) {
                if (previous.y < edge && current.y > edge || previous.y > edge && current.y < edge) {
                    result.add(previous.intersect(current, edge));
                }

                if (keepAbove ? current.y >= edge : current.y <= edge) {
                    result.add(current);
                }

                previous = current;
            }

            return result;
        }
    }

    private static final float[] BRIG_Z = {-150,-126,-82,-36,12,58,99,132,158};
    private static final float[] BRIG_RAIL = {31,27,22,20.5F,20.5F,20.5F,23.5F,27.5F,31};

    private static float rail(float z) {
        for (int i=1;i<BRIG_Z.length;i++) {
            if (z<=BRIG_Z[i]) {
                float t=Math.max(0,(z-BRIG_Z[i-1])/(BRIG_Z[i]-BRIG_Z[i-1]));
                return BRIG_RAIL[i-1]+t*(BRIG_RAIL[i]-BRIG_RAIL[i-1]);
            }
        }
        return 31;
    }

    private static List<HullLiveryRenderer.Vertex> bake(DrakkarRenderer.Batch batch, float lower, int height) {
        float[] data = batch.mesh().vertices();
        float[] normals = batch.normals();
        ArrayList<HullLiveryRenderer.Vertex> output = new ArrayList<>();

        var map = batch.mesh().pattern();
        boolean brig = lower==10 && batch.mesh().part().equals("fixed");
        if (brig && batch.mesh().stage()==7) return output;
        if (map == null && !brig) return output;
        // Side projection deliberately omits the transom. Collect its exterior
        // separately without changing the UV templates used by custom patterns.
        var faces = new java.util.LinkedHashSet<Integer>();
        if (map!=null) for (int id : map.faces()) faces.add(id);
        if (brig) {
            for (int i=0;i<data.length;i+=20) {
                if (Math.abs(normals[i/20*3+2])<.9F) continue;
                boolean end=true;
                for (int k=i+2;k<i+20;k+=5) end &= Math.abs(data[k]+150)<.08F;
                if (end) {
                    faces.remove(-1-i/20);
                    faces.add(1+i/20);
                }
            }
        }
        boolean transom = batch.mesh().part().equals("hull");
        float stern = Float.NEGATIVE_INFINITY;
        if (transom) {
            for (int j=2;j<data.length;j+=5) stern=Math.max(stern,data[j]);
            for (int j=0;j<data.length;j+=20) {
                if (Math.abs(normals[j/20*3+2])<.9F) continue;
                boolean outer=true;
                for (int k=j+2;k<j+20;k+=5) outer &= data[k]>stern-.08F;
                if (outer) {
                    faces.remove(-1-j/20);
                    faces.add(1+j/20);
                }
            }
        }
        for (int id : faces) {
            if (id == 0 || id < -data.length / 20 || id > data.length / 20) continue;
            int face = (Math.abs(id)-1) * 20;
            int n = face / 20 * 3;
            float nx = normals[n];
            float ny = normals[n + 1];
            float nz = normals[n + 2];
            if (!(Math.max(Math.abs(nx), Math.abs(nz)) < 0.45F)) {
                float side = id < 0 ? -1F : 1F;
                boolean aft = (brig && data[face+2]<-149.92F || transom && data[face+2]>stern-.08F) && Math.abs(nz)>.9F;
                float sign = (aft ? (brig ? -nz : nz) : nx * side) < 0 ? -1F : 1F;
                nx *= sign;
                ny *= sign;
                nz *= sign;
                float outward = aft ? 0 : side * .026F;
                HullLiveryRenderer.Point[] corners = new HullLiveryRenderer.Point[4];

                for (int i = 0; i < 4; i++) {
                    int offset = face + i * 5;
                    float y=data[offset+1], z=data[offset+2];
                    if (brig) y = lower + (y-lower)*height/(rail(z)-lower);
                    corners[i] = new HullLiveryRenderer.Point(data[offset], y, z);
                }

                for (int triangle = 1; triangle <= 2; triangle++) {
                    List<HullLiveryRenderer.Point> base = List.of(corners[0], corners[triangle], corners[triangle + 1]);
                    List<HullLiveryRenderer.Point> clipped = clip(clip(base, lower, true), lower + height, false);
                    ArrayList<HullLiveryRenderer.Vertex> polygon = new ArrayList<>(clipped.size());

                    for (HullLiveryRenderer.Point p : clipped) {
                        HullLiveryRenderer.Point point = new HullLiveryRenderer.Point(p.x + outward + nx*.025F, (brig ? lower+(p.y-lower)*(rail(p.z)-lower)/height : p.y) + ny*.025F, p.z + nz*.025F);
                        polygon.add(new HullLiveryRenderer.Vertex(point, (aft ? p.x : side*p.z) / 256F, (lower + height - p.y) / 256F, nx, ny, nz));
                    }

                    for (int i = 1; i + 1 < polygon.size(); i++) {
                        output.add(polygon.get(0));
                        output.add(polygon.get(i));
                        output.add(polygon.get(i + 1));
                        output.add(polygon.get(i + 1));
                    }
                }
            }
        }

        return output;
    }

    static void draw(int livery, DrakkarRenderer.Batch batch, float lower, int height, PoseStack pose, MultiBufferSource buffers, int light) {
        if (batch.pattern() != null) batch.pattern().draw(batch, pose, buffers, light);
        if (livery >= 0 && livery < 16) {
            List<HullLiveryRenderer.Vertex> band = BANDS.computeIfAbsent(batch, key -> bake(key, lower, height));
            if (band.isEmpty()) return;
            VertexConsumer out = buffers.getBuffer(STRIPE);
            float[] rgb = com.yab1oko.yblkships.client.ShipColors.tint(DyeColor.byId(livery));
            Pose matrix = pose.last();

            for (HullLiveryRenderer.Vertex v : band) {
                ShipVertices.emitColor(out, matrix, v.point.x, v.point.y, v.point.z,
                        v.u, v.v, v.nx, v.ny, v.nz,
                        .10F+.90F*rgb[0], .10F+.90F*rgb[1], .12F+.88F*rgb[2], light);
            }
        }
    }

    private record Point(float x, float y, float z) {
        HullLiveryRenderer.Point intersect(HullLiveryRenderer.Point other, float level) {
            float t = (level - this.y) / (other.y - this.y);
            return new HullLiveryRenderer.Point(this.x + (other.x - this.x) * t, level, this.z + (other.z - this.z) * t);
        }
    }

    private record Vertex(HullLiveryRenderer.Point point, float u, float v, float nx, float ny, float nz) {
    }
}
