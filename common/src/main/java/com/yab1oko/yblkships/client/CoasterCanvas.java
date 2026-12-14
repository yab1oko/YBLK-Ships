package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.util.Mth;
import org.joml.Vector3f;

final class CoasterCanvas {
    private final List<CoasterCanvas.Panel> panels = new ArrayList<>();
    private final List<CoasterCanvas.Node> nodes = new ArrayList<>();
    private final Vector3f normal = new Vector3f();
    private final Vector3f edge = new Vector3f();
    private final boolean jib;
    private final SailFabric.Panel bounds;
    private boolean patterned;
    SailFabric.Panel bounds() { return bounds; }
    boolean upper() { return !jib && bounds.top()>110; }
    private final CoasterCanvas.Point[] ends = new CoasterCanvas.Point[2];

    private static long edgeKey(CoasterCanvas.Node a, CoasterCanvas.Node b) {
        return (long)Math.min(a.index, b.index) << 32 | Math.max(a.index, b.index);
    }

    CoasterCanvas(DrakkarRenderer.Batch batch) {
        this.jib = !batch.mesh().part().equals("square_rig");
        float[] v = batch.mesh().vertices();
        bounds = SailFabric.Panel.of(v, jib);
        float[] f = batch.furled();
        HashMap<CoasterCanvas.Key, CoasterCanvas.Node> byPosition = new HashMap<>();
        HashMap<Long, Integer> edgeCounts = new HashMap<>();

        for (int i = 0; i < v.length; i += 40) {
            CoasterCanvas.Point[] q = new CoasterCanvas.Point[4];

            for (int j = 0; j < 4; j++) {
                int k = i + j * 5;
                CoasterCanvas.Point p = new CoasterCanvas.Point(
                    new Vector3f(v[k], v[k + 1], v[k + 2]), new Vector3f(f[k], f[k + 1], f[k + 2]), v[k + 3], v[k + 4]
                );
                q[j] = p;
                if (this.ends[0] == null || (this.jib ? p.open.y < this.ends[0].open.y : p.open.x < this.ends[0].open.x)) {
                    this.ends[0] = p;
                }

                if (this.ends[1] == null || (this.jib ? p.open.y < this.ends[1].open.y : p.open.x > this.ends[1].open.x)) {
                    this.ends[1] = p;
                }
            }

            if (!this.jib) {
                CoasterCanvas.Point tmp = q[1];
                q[1] = q[3];
                q[3] = tmp;
            }

            int across = this.jib ? 16 : 8;
            int down = this.jib ? 11 : 4;
            CoasterCanvas.Point[][] grid = new CoasterCanvas.Point[down + 1][across + 1];

            for (int row = 0; row <= down; row++) {
                float t = (float)row / down;
                CoasterCanvas.Point left = q[0].mix(q[3], t);
                CoasterCanvas.Point right = q[1].mix(q[2], t);

                for (int col = 0; col <= across; col++) {
                    grid[row][col] = left.mix(right, (float)col / across);
                }
            }

            for (int row = 0; row < down; row++) {
                for (int col = 0; col < across; col++) {
                    CoasterCanvas.Point[] corners = new CoasterCanvas.Point[]{grid[row][col], grid[row][col + 1], grid[row + 1][col + 1], grid[row + 1][col]};
                    CoasterCanvas.Node[] face = new CoasterCanvas.Node[4];

                    for (int kx = 0; kx < 4; kx++) {
                        CoasterCanvas.Point corner = corners[kx];
                        face[kx] = byPosition.computeIfAbsent(new CoasterCanvas.Key(corner.open), key -> {
                            CoasterCanvas.Node node = new CoasterCanvas.Node(corner, this.nodes.size());
                            this.nodes.add(node);
                            return node;
                        });
                    }

                    this.panels.add(new CoasterCanvas.Panel(face, corners, new boolean[4]));

                    for (int kx = 0; kx < 4; kx++) {
                        edgeCounts.merge(edgeKey(face[kx], face[(kx + 1) % 4]), 1, Integer::sum);
                    }
                }
            }
        }

        for (CoasterCanvas.Panel px : this.panels) {
            for (int i = 0; i < 4; i++) {
                CoasterCanvas.Node a = px.nodes[i];
                CoasterCanvas.Node b = px.nodes[(i + 1) % 4];
                px.boundary[i] = a != b && edgeCounts.get(edgeKey(a, b)) == 1;
            }
        }
    }

    private float offset(CoasterCanvas.Point p, float pressure, float strength, float age) {
        float free = Mth.clamp((p.folded.y - p.open.y) / 34.0F, 0.0F, 1.0F);
        float span = this.jib ? p.open.z : p.open.x;
        float wave = Mth.sin(age * 0.105F - span * 0.098F + p.open.y * 0.065F);
        float billow = this.jib ? pressure * 6.8F : (pressure + strength) * 3.4F;
        return free * (billow + strength * wave * 2.4F);
    }

    private Vector3f position(CoasterCanvas.Point p, float deployment, float pressure, float strength, float age, Vector3f result) {
        p.folded.lerp(p.open, 0.15F + 0.85F * deployment, result);
        float local = this.offset(p, pressure, strength, age);
        float fullness = deployment * local + (1 - deployment) * 1.2F * Mth.sin((p.open.y - p.folded.y) * .65F);
        if (this.jib) {
            result.x += fullness;
        } else {
            result.z += fullness;
        }

        result.y += local * deployment * 0.06F;
        return result;
    }

    Vector3f clew(int side, float deployment, float pressure, float strength, float age) {
        return this.position(this.ends[side], deployment, pressure, strength, age, new Vector3f());
    }

    void draw(PoseStack pose, VertexConsumer out, int light, float deployment, float pressure, float strength, float age, boolean patterned) {
        this.patterned = patterned;
        for (CoasterCanvas.Node node : this.nodes) {
            this.position(node.rest, deployment, pressure, strength, age, node.pos);
            node.normal.zero();
        }

        for (CoasterCanvas.Panel panel : this.panels) {
            CoasterCanvas.Node[] n = panel.nodes;
            n[1].pos.sub(n[0].pos, this.normal).cross(n[3].pos.sub(n[0].pos, this.edge));
            if ((this.jib ? this.normal.x : this.normal.z) < 0.0F) {
                this.normal.negate();
            }

            for (CoasterCanvas.Node node : n) {
                node.normal.add(this.normal);
            }
        }

        for (CoasterCanvas.Node node : this.nodes) {
            if (node.normal.lengthSquared() > 1.0E-10F) {
                node.normal.normalize();
            }
        }

        float seam = .22F + .49F * (1 - deployment);
        for (CoasterCanvas.Panel panel : this.panels) {
            for (int i = 0; i < 4; i++) {
                this.vertex(pose, out, light, panel, i, seam, panel.nodes[i].normal, 1);
            }

            for (int i = 3; i >= 0; i--) {
                this.vertex(pose, out, light, panel, i, -seam, panel.nodes[i].normal, -1);
            }

            for (int i = 0; i < 4; i++) {
                if (panel.boundary[i]) {
                    int next = (i + 1) % 4;
                    panel.nodes[next].pos.sub(panel.nodes[i].pos, this.edge);
                    if (this.jib) {
                        this.normal.set(0.0F, this.edge.z, -this.edge.y);
                    } else {
                        this.normal.set(this.edge.y, -this.edge.x, 0.0F);
                    }

                    if (!(this.normal.lengthSquared() < 1.0E-10F)) {
                        this.normal.normalize();
                        this.vertex(pose, out, light, panel, i, seam, this.normal, 1);
                        this.vertex(pose, out, light, panel, next, seam, this.normal, 1);
                        this.vertex(pose, out, light, panel, next, -seam, this.normal, 1);
                        this.vertex(pose, out, light, panel, i, -seam, this.normal, 1);
                    }
                }
            }
        }
    }

    private void vertex(PoseStack pose, VertexConsumer out, int light, CoasterCanvas.Panel panel, int i, float thickness, Vector3f n, int side) {
        CoasterCanvas.Point p = panel.uv[i];
        Vector3f v = panel.nodes[i].pos;
        ShipVertices.emit(out, pose.last(), v.x + (this.jib ? thickness : 0F), v.y,
            v.z + (this.jib ? 0F : thickness), patterned ? bounds.u(p.open.x,p.open.z) : p.u, patterned ? bounds.v(p.open.y) : p.v,
            side * n.x * .8F, .3F + side * n.y * .7F, side * n.z * .8F, 1F, light);
    }

    private record Key(int x, int y, int z) {
        Key(Vector3f p) {
            this(Math.round(p.x * 1000.0F), Math.round(p.y * 1000.0F), Math.round(p.z * 1000.0F));
        }
    }

    private static final class Node {
        final CoasterCanvas.Point rest;
        final Vector3f pos = new Vector3f();
        final Vector3f normal = new Vector3f();
        final int index;

        Node(CoasterCanvas.Point rest, int index) {
            this.rest = rest;
            this.index = index;
        }
    }

    private record Panel(CoasterCanvas.Node[] nodes, CoasterCanvas.Point[] uv, boolean[] boundary) {
    }

    private record Point(Vector3f open, Vector3f folded, float u, float v) {
        CoasterCanvas.Point mix(CoasterCanvas.Point other, float t) {
            return new CoasterCanvas.Point(
                this.open.lerp(other.open, t, new Vector3f()),
                this.folded.lerp(other.folded, t, new Vector3f()),
                Mth.lerp(t, this.u, other.u),
                Mth.lerp(t, this.v, other.v)
            );
        }
    }
}
