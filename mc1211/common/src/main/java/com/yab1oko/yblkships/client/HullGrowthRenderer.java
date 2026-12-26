package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.physics.HullGrowth;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.ArrayList;
import net.minecraft.world.entity.Entity;
import java.util.Map;
import java.util.Random;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

public final class HullGrowthRenderer {
    private static final RenderType[] COATS = layers("coat", 6);
    private static final RenderType SHELL = RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/calcite.png"));
    private final boolean brig;
    private final float[][] coat;
    private final float[][] shells;
    private final float[][] coatNormals;
    private final Map<Entity, HullGrowthRenderer.Shell[][]> colonies = new WeakHashMap<>();
    private static final int SHELL_FLOATS = 336;

    private HullGrowthRenderer.Shell[][] layout(Entity hull) {
        HullGrowthRenderer.Shell[][] sites = new HullGrowthRenderer.Shell[this.shells.length][];

        for (int site = 0; site < sites.length; site++) {
            float[] model = this.shells[site];
            float cx = 0.0F;
            float cy = 0.0F;
            float cz = 0.0F;

            for (int k = 0; k < 6; k++) {
                cx += model[k * 16] / 6.0F;
                cy += model[k * 16 + 1] / 6.0F;
                cz += model[k * 16 + 2] / 6.0F;
            }

            Random rng = new Random(~HullGrowth.colonySeed(hull.getUUID(),site));
            int count = HullGrowth.population(hull.getUUID(),site);
            ArrayList<HullGrowthRenderer.Shell> positions = new ArrayList<>();

            for (int tries = 0; positions.size() < count && tries < 600; tries++) {
                float spread = count == 2 ? 0.48F : 0.13F * (float)Math.sqrt(count);
                float y = cy + (rng.nextFloat() - 0.5F) * spread * 0.94F;
                float z = cz + (rng.nextFloat() - 0.5F) * spread * 2.7F;
                float x = this.surface(cx, y, z);
                if (Float.isFinite(x)) {
                    float scale = 0.72F + 0.42F * rng.nextFloat();
                    boolean crowded = false;

                    for (HullGrowthRenderer.Shell placed : positions) {
                        float dy = cy + placed.y - y;
                        float dz = cz + placed.z - z;
                        float gap = count == 2 ? 0.3F : 0.068F * (scale + placed.scale);
                        if (dy * dy + dz * dz < gap * gap) {
                            crowded = true;
                            break;
                        }
                    }

                    if (!crowded) {
                        positions.add(new HullGrowthRenderer.Shell(x - cx, y - cy, z - cz, scale));
                    }
                }
            }

            sites[site] = new HullGrowthRenderer.Shell[positions.size()];

            for (int i = 0; i < positions.size(); i++) {
                HullGrowthRenderer.Shell p = positions.get(i);
                float shift = 1.0F - p.scale;
                sites[site][i] = new HullGrowthRenderer.Shell(p.x + cx * shift, p.y + cy * shift, p.z + cz * shift, p.scale);
            }
        }

        return sites;
    }

    private float surface(float near, float y, float z) {
        float side = Math.signum(near);
        float best = Float.NEGATIVE_INFINITY;

        for (float[] f : this.coat) {
            for (int k = 1; k <= 2; k++) {
                int b = k * 5;
                int c = (k + 1) * 5;
                float by = f[b + 1] - f[1];
                float bz = f[b + 2] - f[2];
                float cy = f[c + 1] - f[1];
                float cz = f[c + 2] - f[2];
                float det = by * cz - bz * cy;
                if (!(Math.abs(det) < 1.0E-5F)) {
                    float u = ((y - f[1]) * cz - (z - f[2]) * cy) / det;
                    float v = (by * (z - f[2]) - bz * (y - f[1])) / det;
                    if (!(u < 0.0F) && !(v < 0.0F) && !(u + v > 1.0F)) {
                        float x = f[0] + u * (f[b] - f[0]) + v * (f[c] - f[0]);
                        if (Math.abs(x - near) < 0.75F) {
                            best = Math.max(best, side * x);
                        }
                    }
                }
            }
        }

        return Float.isFinite(best) ? side * (best + 0.004F) : Float.NaN;
    }

    private static RenderType[] layers(String prefix, int count) {
        RenderType[] result = new RenderType[count];

        for (int i = 0; i < count; i++) {
            ResourceLocation texture = ResourceLocation.fromNamespaceAndPath("yblk_ships", "textures/entity/watercraft/growth/" + prefix + i + ".png");
            result[i] = prefix.equals("coat") ? RenderType.entityTranslucent(texture) : RenderType.entityCutoutNoCull(texture);
        }

        return result;
    }

    public HullGrowthRenderer(Context context, String shape) {
        this.brig = shape.equals("brig");
        this.coat = geometry(context, shape + "_coat");
        this.coatNormals = new float[this.coat.length][3];

        for (int i = 0; i < this.coat.length; i++) {
            float[] f = this.coat[i];
            float dx = f[5] - f[0];
            float dy = f[6] - f[1];
            float dz = f[7] - f[2];
            float ex = f[10] - f[0];
            float ey = f[11] - f[1];
            float ez = f[12] - f[2];
            float nx = dy * ez - dz * ey;
            float ny = dz * ex - dx * ez;
            float nz = dx * ey - dy * ex;
            float length = (float)Math.sqrt(nx * nx + ny * ny + nz * nz);
            if (length > 0.0F) {
                if (nx * f[0] + ny * (f[1] - 1.5F) + nz * f[2] * 0.08F < 0.0F) {
                    length = -length;
                }

                this.coatNormals[i] = new float[]{nx / length, ny / length, nz / length};
            }

            if (brig) {
                // Project at one texel per model pixel, uninterrupted across plank seams.
                boolean end = Math.abs(nz) > Math.abs(nx) && Math.abs(f[2]) > 9.3F;
                for (int j = 0; j < f.length; j += 5) {
                    float along = end ? f[j] : f[j+2];
                    f[j+3] = .5F + along / 32F;
                    f[j+4] = (3F - f[j+1]) / 5F;
                }
            } else if (shape.equals("coaster")) {
                for (int j = 0; j < f.length; j += 5) {
                    float depth = Mth.clamp((0.7F - f[j + 1]) / 0.55F, 0.0F, 1.0F);
                    float across = 0.5F + 0.42F * (float)Math.sin(f[j] * 1.8F + f[j + 2] * 0.32F);
                    f[j + 4] = Mth.lerp(depth, f[j + 4], across);
                }
            }
        }

        this.shells = geometry(context, shape + "_colonies");
    }

    private static float[][] geometry(Context context, String name) {
        ResourceLocation location = ResourceLocation.fromNamespaceAndPath("yblk_ships", "geometry/" + name + ".json");

        try {
            float[][] var4;
            try (BufferedReader reader = context.getResourceManager().openAsReader(location)) {
                var4 = (float[][])new Gson().fromJson(reader, float[][].class);
            }

            return var4;
        } catch (IOException var8) {
            throw new IllegalStateException(name, var8);
        }
    }

    public void draw(HullGrowth growth, String wood, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        draw(growth.hull(), Integer.bitCount(growth.moss()), growth.shells(), wood, yaw, partial, pose, buffers, light);
    }

    void drawEncrusted(Entity hull, String wood, PoseStack pose, MultiBufferSource buffers, int light) {
        draw(hull, HullGrowth.PATCHES, (1<<HullGrowth.PATCHES)-1, wood, 0, 0, pose, buffers, light);
    }

    private void draw(Entity hull, int stage, int mask, String wood, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (stage != 0) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            if (hull instanceof net.minecraft.world.entity.vehicle.Boat boat && !(boat instanceof com.yab1oko.yblkships.rowboat.YblkRowboat))
                SeaMotion.apply(boat, partial, pose);
            VertexConsumer moss = buffers.getBuffer(brig ? WaterlineMoss.layer(stage) : COATS[stage - 1]);

            int tint = brig ? 0xFFFFFFFF : switch (wood) {
                case "dark_oak" -> -1820300652;
                case "spruce" -> -1112763459;
                case "mangrove" -> -894989902;
                case "crimson" -> -1164664663;
                case "warped" -> -1664894282;
                case "cherry" -> -271662376;
                case "acacia" -> -406939952;
                case "jungle" -> -776236084;
                case "bamboo" -> -522276640;
                case "oak" -> -657608997;
                default -> -1;
            };

            for (int index = 0; index < this.coat.length; index++) {
                float[] face = this.coat[index];
                float[] normal = this.coatNormals[index];

                for (int j = 0; j < face.length; j += 5) {
                    ShipVertices.emitRGBA(moss, pose.last(), face[j], face[j+1], face[j+2],
                            face[j+3], face[j+4], normal[0], normal[1], normal[2],
                            (tint >>> 24)/255F, (tint >>> 16 & 255)/255F, (tint >>> 8 & 255)/255F,
                            (tint & 255)/255F, light);
                }
            }

            if (mask != 0 && !ShipVertices.distant(hull)) {
                Shell[][] sites = colonies.computeIfAbsent(hull, this::layout);
                VertexConsumer shell = buffers.getBuffer(SHELL);
                var matrix = pose.last();
                for (int i = 0; i < shells.length; i++) {
                    if ((mask & (1 << i)) == 0) continue;
                    float[] vertices = shells[i];
                    for (Shell instance : sites[i]) {
                        for (int j = 0; j < SHELL_FLOATS; j += 4) {
                            int shade = (int)vertices[j + 3];
                            int corner = j / 4 % 4;
                            ShipVertices.emitColor(shell, matrix,
                                    vertices[j] * instance.scale + instance.x,
                                    vertices[j + 1] * instance.scale + instance.y,
                                    vertices[j + 2] * instance.scale + instance.z,
                                    corner == 1 || corner == 2 ? .4F : .2F, corner >= 2 ? .4F : .2F,
                                    Math.signum(vertices[j]), .25F, 0,
                                    shade / 255F, (shade * 96 / 100) / 255F, (shade * 85 / 100) / 255F, light);
                        }
                    }
                }
            }

            pose.popPose();
        }
    }

    private record Shell(float x, float y, float z, float scale) {
    }
}
