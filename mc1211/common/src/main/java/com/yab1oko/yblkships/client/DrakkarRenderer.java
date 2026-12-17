package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.Drakkar;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.TreeMap;
import java.util.Map.Entry;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class DrakkarRenderer extends EntityRenderer<Drakkar> {
    private final HullGrowthRenderer growthRenderer;
    private final Windlass windlass;
    private static final float[][] WATERLINE = new float[][]{
        {-50.0F, 0.25F, 18.0F}, {-36.0F, 7.6F, 11.0F}, {-18.0F, 11.4F, 8.0F}, {18.0F, 11.4F, 8.0F}, {36.0F, 7.6F, 11.0F}, {50.0F, 0.25F, 18.0F}
    };
    private final DrakkarRenderer.Batch[] batches;
    private final EnumMap<DyeColor, ResourceLocation> sails = new EnumMap<>(DyeColor.class);
    private static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath("yblk_ships", "geometry/drakkar.json");

    private static float canvasTravelAt(float x, float z, float drop, float deployed, float age) {
        float free = Mth.clamp(drop / 30.0F, 0.0F, 1.0F) * deployed;
        float phase = age * 0.062F + x * 0.035F + z * 0.024F;
        float roll = Mth.sin(drop * .57F) * (1 - deployed) * 1.35F;
          return roll + free * (2.8F + 1.65F * Mth.sin(phase));
    }

    private static float[] sailHeads(float[] vertices) {
        int count = vertices.length / 20;
        int[] group = new int[count];
        int i = 0;

        while (i < count) {
            group[i] = i++;
        }

        HashMap<Vec3, Integer> faces = new HashMap<>();

        for (int ix = 0; ix < vertices.length; ix += 5) {
            int face = ix / 20;
            Vec3 point = new Vec3(vertices[ix], vertices[ix + 1], vertices[ix + 2]);
            Integer adjacent = faces.putIfAbsent(point, face);
            if (adjacent != null && group[adjacent] != group[face]) {
                int old = group[face];
                int replacement = group[adjacent];

                for (int j = 0; j < count; j++) {
                    if (group[j] == old) {
                        group[j] = replacement;
                    }
                }
            }
        }

        float[] tops = new float[count];
        Arrays.fill(tops, Float.NEGATIVE_INFINITY);

        for (int ixx = 0; ixx < vertices.length; ixx += 5) {
            tops[group[ixx / 20]] = Math.max(tops[group[ixx / 20]], vertices[ixx + 1]);
        }

        Vec3[] port = new Vec3[count];
        Vec3[] starboard = new Vec3[count];
        Vec3[] bow = new Vec3[count];

        for (int ixx = 0; ixx < vertices.length; ixx += 5) {
            int g = group[ixx / 20];
            Vec3 v = new Vec3(vertices[ixx], vertices[ixx + 1], vertices[ixx + 2]);
            if (v.y == tops[g]) {
                if (port[g] == null || v.x < port[g].x) {
                    port[g] = v;
                }

                if (starboard[g] == null || v.x > starboard[g].x) {
                    starboard[g] = v;
                }
            }

            if (bow[g] == null || v.z > bow[g].z) {
                bow[g] = v;
            }
        }

        float[] result = (float[])vertices.clone();

        for (int ixx = 0; ixx < vertices.length; ixx += 5) {
            int gx = group[ixx / 20];
            Vec3 start = port[gx];
            Vec3 end = starboard[gx].x - start.x > 1.0 ? starboard[gx] : bow[gx];
            Vec3 line = end.subtract(start);
            Vec3 vx = new Vec3(vertices[ixx], vertices[ixx + 1], vertices[ixx + 2]);
            double t = line.lengthSqr() == 0.0 ? 0.0 : Mth.clamp(vx.subtract(start).dot(line) / line.lengthSqr(), 0.0, 1.0);
            Vec3 folded = start.add(line.scale(t));
            result[ixx] = (float)folded.x;
            result[ixx + 1] = (float)folded.y;
            result[ixx + 2] = (float)folded.z;
        }

        return result;
    }

    public DrakkarRenderer(Context context) {
        super(context);
        this.windlass = new Windlass(context);
        this.growthRenderer = new HullGrowthRenderer(context, "drakkar");
        this.shadowRadius = 1.05F;

        for (DyeColor color : DyeColor.values()) {
            this.sails.put(color, ResourceLocation.fromNamespaceAndPath("yblk_ships", "textures/entity/watercraft/drakkar/sail_" + color.getName() + ".png"));
        }

        try {
            try (BufferedReader reader = context.getResourceManager().openAsReader(MODEL)) {
                this.batches = Arrays.<DrakkarRenderer.Mesh>stream((DrakkarRenderer.Mesh[])new Gson().fromJson(reader, DrakkarRenderer.Mesh[].class))
                    .sorted(java.util.Comparator.comparing(Mesh::texture))
                    .map(DrakkarRenderer::bake)
                    .toArray(DrakkarRenderer.Batch[]::new);
            }
        } catch (IOException var10) {
            throw new IllegalStateException("Loading drakkar geometry", var10);
        }
    }

    private static float[] squareSailHead(float[] vertices) {
        float top = Float.NEGATIVE_INFINITY;

        for (int i = 1; i < vertices.length; i += 5) {
            top = Math.max(top, vertices[i]);
        }

        TreeMap<Float, Float> head = new TreeMap<>();

        for (int i = 0; i < vertices.length; i += 5) {
            if (vertices[i + 1] == top) {
                head.putIfAbsent(vertices[i], vertices[i + 2]);
            }
        }

        float[] furled = (float[])vertices.clone();

        for (int ix = 0; ix < vertices.length; ix += 5) {
            if (vertices[ix + 1] != top) {
                float x = Mth.clamp(vertices[ix], head.firstKey(), head.lastKey());
                Entry<Float, Float> left = head.floorEntry(x);
                Entry<Float, Float> right = head.ceilingEntry(x);
                float width = right.getKey() - left.getKey();
                furled[ix] = x;
                furled[ix + 1] = top;
                furled[ix + 2] = Mth.lerp(width == 0.0F ? 0.0F : (x - left.getKey()) / width, left.getValue(), right.getValue());
            }
        }

        return furled;
    }

    private static void timberUV(float[] vertices, int start, Vector3f normal) {
        Vector3f grain = new Vector3f();

        for (int corner = 0; corner < 4; corner++) {
            int a = start + corner * 5;
            int b = start + (corner + 1) % 4 * 5;
            Vector3f edge = new Vector3f(vertices[b] - vertices[a], vertices[b + 1] - vertices[a + 1], vertices[b + 2] - vertices[a + 2]);
            if (edge.lengthSquared() > grain.lengthSquared()) {
                grain.set(edge);
            }
        }

        if (grain.lengthSquared() != 0.0F && normal.lengthSquared() != 0.0F) {
            grain.normalize();
            if (grain.get(grain.maxComponent()) < 0.0F) {
                grain.negate();
            }

            Vector3f across = new Vector3f(normal).cross(grain);

            for (int i = start; i < start + 20; i += 5) {
                Vector3f position = new Vector3f(vertices[i], vertices[i + 1], vertices[i + 2]);
                vertices[i + 3] = across.dot(position) / 16.0F;
                vertices[i + 4] = grain.dot(position) / 16.0F;
            }
        }
    }

    // Each oar consists of a shaft and a blade. Align the two centre lines,
    // taper the shoulders and use one grain direction across their seam.
    private static void fairOar(float[] v) {
        float[] x = new float[4], z = new float[4];
        for (int ring=0;ring<4;ring++) {
            int start = ring/2*120 + ring%2*20;
            for (int i=start;i<start+20;i+=5) {
                x[ring]+=v[i]*.25F;
                z[ring]+=v[i+2]*.25F;
            }
        }
        float length=(float)Math.hypot(x[1]-x[0],z[1]-z[0]);
        if (length<10) return;
        float dx=(x[1]-x[0])/length, dz=(z[1]-z[0])/length;
        for (int i=0;i<v.length;i+=5) {
            int ring=i<120 ? 0 : 2;
            if ((v[i]-x[ring]) * dx + (v[i+2]-z[ring]) * dz > length*.2F) ring++;
            float across=(v[i+2]-z[ring])*dx-(v[i]-x[ring])*dz;
            if (ring==2) across*=.49F;
            if (ring==3) across*=.88F;
            float along=switch(ring) {
                case 0 -> 0;
                case 1 -> length;
                case 2 -> length-.14F;
                default -> (x[3]-x[0])*dx+(z[3]-z[0])*dz;
            };
            v[i]=x[0]+along*dx-across*dz;
            v[i+2]=z[0]+along*dz+across*dx;
            v[i+3]=(across+v[i+1])/12F;
            v[i+4]=(along+(ring%2==0?0:.01F))/16F;
        }
    }

    static Batch bake(Mesh mesh) {
        return bake(mesh, false);
    }

    static Batch bake(Mesh mesh, boolean brig) {
        float[] v = mesh.vertices;
        if (mesh.part.startsWith("oar_") || mesh.part.equals("port") || mesh.part.equals("starboard")
                || mesh.part.equals("left") || mesh.part.equals("right")) {
            if (v.length == 240 && mesh.texture.endsWith("stripped_oak_log.png")) fairOar(v);
        }
        float[] normals = new float[v.length / 20 * 3];
        int i = 0;

        for (int n = 0; i < v.length; n += 3) {
            Vector3f normal = new Vector3f(v[i + 5] - v[i], v[i + 6] - v[i + 1], v[i + 7] - v[i + 2])
                .cross(v[i + 10] - v[i], v[i + 11] - v[i + 1], v[i + 12] - v[i + 2]);
            if (normal.lengthSquared() > 0.0F) {
                normal.normalize();
            }

            if (brig && (mesh.part.equals("fixed") || mesh.part.equals("lining"))) {
                // Correct reversed winding on exposed deck and cabin panels.
                if (Math.abs(normal.y) > 0.9F && v[i + 1] >= 20F) {
                    if (normal.y < 0) normal.negate();
                } else if (Math.abs(normal.x) > 0.3F && Math.abs(v[i]) > 25 && normal.x * v[i] < 0) {
                    normal.negate();
                }
            }

            if (mesh.part.equals("yard_frame") && !mesh.bakedGrain) {
                timberUV(v, i, normal);
            }

            if (mesh.part.equals("sail")
                || mesh.texture.contains("/brig/") && (mesh.stage == 6 || mesh.texture.contains("raider_brig") && (mesh.stage == 24 || mesh.stage == 25))
                || mesh.texture.endsWith("surface_14.png")) {
                normal.set(Math.abs(normal.x) * 0.35F, 0.86F, Math.abs(normal.z) * 0.35F).normalize();
            }

            normals[n] = normal.x;
            normals[n + 1] = normal.y;
            normals[n + 2] = normal.z;
            i += 20;
        }

        boolean cloth = mesh.texture.endsWith("surface_14.png") && mesh.texture.contains("/coaster/")
            || mesh.part.endsWith("_cloth")
            || mesh.part.equals("jib") && mesh.texture.contains("/brig/");
        return new DrakkarRenderer.Batch(
            mesh, ResourceLocation.parse(mesh.texture), normals, cloth ? ((mesh.part.equals("square_rig") || mesh.part.endsWith("_cloth") && mesh.texture.contains("/brig/")) ? squareSailHead(v) : sailHeads(v)) : null, HullPattern.bake(mesh)
        );
    }

    public ResourceLocation getTextureLocation(Drakkar ship) {
        return this.sails.get(DyeColor.byId(SeaView.preview(ship,ship.cloth().getId(),true)));
    }

    public boolean shouldRender(Drakkar ship, Frustum camera, double x, double y, double z) {
        return ship.shouldRender(x, y, z) && camera.isVisible(ship.getBoundingBox().inflate(6.0, 6.0, 6.0).expandTowards(0.0, -ship.anchorTravel(1.0F), 0.0));
    }

    public void render(Drakkar ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var originPose = OarRipples.origin(ship,pose);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (ship.ready()) {
            SeaMotion.apply(ship, partial, pose);
            IronBow.draw(ship,pose,buffers,light);
        }

        if (!ship.ready()) {
            ShipyardScaffold.DRAKKAR.draw(pose, buffers, light);
            pose.translate(0.0, -1.2, 0.0);
        }

        pose.translate(0.0F, 0.32F, 0.0F);
        float unit = 0.09375F;
        pose.scale(unit, unit, unit);
        boolean remote = ship.ready() && ShipVertices.distant(ship);
        if (ship.stage() >= 7 && (!remote || ship.anchorTravel(partial) > .1)) {
            // Keep the feet on the deck when fitting the smaller drum.
            Vec3 lead = new Vec3(8.83, 15.16, -37.55);
            windlass.drawDrakkar(ship.wood(),lead, 16F, .62F, ship.anchorTravel(partial) / unit, pose, buffers, light);
            ShipAnchor.working(ship, partial, lead, 14.1, 9.6, unit, pose, buffers, light);
        }

        if (ship.stage() > 0 && !ship.isUnderWater()) {
            VertexConsumer mask = buffers.getBuffer(RenderType.waterMask());
            Matrix4f matrix = pose.last().pose();

            OceanMotion.protect(ship,mask,matrix,WATERLINE,unit,.32F);
            for (int i = 1; i < WATERLINE.length; i++) {
                float[] a = WATERLINE[i - 1];
                float[] b = WATERLINE[i];
                mask.addVertex(matrix, -a[1], a[2], a[0]);
                mask.addVertex(matrix, -b[1], b[2], b[0]);
                mask.addVertex(matrix, b[1], b[2], b[0]);
                mask.addVertex(matrix, a[1], a[2], a[0]);
            }
        }

        if (ship.stage() >= 3 && !remote) {
            Vec3 last = new Vec3(2.15, 14, 5.65);
            for (int step=1; step<=32; step++) {
                double angle = step*Math.PI/4;
                Vec3 end = new Vec3(2.15*Math.cos(angle),14+step*.055,5.65-step*.005+2.15*Math.sin(angle));
                HempLine.drawCurve(pose,buffers,last,end,.24,0,light,light,null,ship.wood());
                last=end;
            }
            Vec3 top = new Vec3(0,57.7,1.55);
            HempLine.drawCurve(pose,buffers,last,top,.19,0,light,light,null,ship.wood());
            for (int side : new int[]{-1,1}) {
                Vec3 yard = new Vec3(side*15,55.4,0).yRot(ship.windSheet(partial)*Mth.DEG_TO_RAD).add(0,0,1.6);
                HempLine.drawCurve(pose,buffers,top,yard,.18,.25,light,light,null,ship.wood());
            }
        }
        float pressure = Mth.clamp(com.yab1oko.yblkships.physics.DimensionWind.sample(ship.level(),ship.blockPosition()).speed(),0,1);
        int tint = SeaView.preview(ship,ship.livery(),false) >= 0 ? -1 : ship.paint();
        float clothAge = ViewOptions.sails ? ship.tickCount + partial : 0;
        for (DrakkarRenderer.Batch original : this.batches) {
            var batch=CutMesh.apply(ship,original,pose,buffers,light);
            DrakkarRenderer.Mesh m = batch.mesh;
            if (ShipVertices.hiddenProp(m.part, ship, remote)) continue;
            if (remote && m.stage == 2 && m.part.equals("fixed")) continue;
            if (ship.stage() == 0 == m.part.equals("yard_frame")
                && (!m.part.startsWith("shield") || ship.hardware().installed(Integer.parseInt(m.part.substring(6))))
                && m.stage <= ship.stage()
                && (!m.part.equals("sheet") || !(ship.sailDeployment(partial) < 0.02F))) {
                if (m.part.equals("sheet") && !remote) {
                    float deployed=ship.sailDeployment(partial), angle=ship.windSheet(partial)*Mth.DEG_TO_RAD;
                    for(int sign:new int[]{-1,1}){
                        float x=sign*25.9F;
                        float billow=canvasTravelAt(x,3.55F,21.849998F,deployed,clothAge)*(.58F+pressure*.55F);
                        float dz=1.95F+billow;
                        Vector3f clew=new Vector3f(x*Mth.cos(angle)+dz*Mth.sin(angle),
                            54.8F+(32.95F+.18F*billow-54.8F)*(.15F+.85F*deployed),
                            1.6F+dz*Mth.cos(angle)-x*Mth.sin(angle));
                        CoasterRenderer.sheet(ship.wood(),pose,buffers,light,clew,sign*11.2F,12.2F,-25F,pressure,clothAge);
                    }
                    continue;
                }
                SailFabric.Panel pattern=null;
                ResourceLocation texture = m.part.equals("sail") ? this.getTextureLocation(ship)
                    : ShipWood.select(batch.texture, ship.wood());
                if (m.part.equals("sail")) {
                    var design=com.yab1oko.yblkships.drakkar.SailDesign.read(ship);
                    if (design.motif()!=0) {
                        pattern=SailFabric.Panel.of(m.vertices,false);
                        texture=SailFabric.texture(design,pattern);
                    }
                }

                pose.pushPose();
                if (m.part.equals("trim_gear")) {
                    pose.translate(0,14.4,5);
                    pose.mulPose(Axis.XP.rotationDegrees(ship.sailDeployment(partial)*720));
                    pose.translate(0,-14.4,-5);
                }
                switch (m.part) {
                    case "port":
                    case "starboard":
                        boolean port = m.part.equals("port");
                        float angle = 1.57F + ship.getRowingTime(port ? 0 : 1, partial);
                        float direction = port ? -1.0F : 1.0F;
                        if (RowingAnimation.grip(pose, ship, ship.rowerAt(m.pivot[2]), partial, yaw, unit, .32F,
                            port ? 0 : 1, angle - 1.57F, new Vector3f(m.pivot),
                            new Vector3f(m.pivot[0] - direction*11.21F, m.pivot[1], m.pivot[2]-9.5F))) break;
                        pose.translate(m.pivot[0], m.pivot[1], m.pivot[2]);
                        pose.mulPose(Axis.YP.rotationDegrees(direction * (9F + 27F * Mth.sin(angle))));
                        pose.mulPose(Axis.ZP.rotationDegrees(-direction * (23F - 11F * Mth.cos(angle))));
                        pose.mulPose(Axis.YP.rotationDegrees(direction * 39F));
                        pose.translate(-m.pivot[0], -m.pivot[1], -m.pivot[2]);
                        break;
                    case "yard":
                    case "sail":
                        pose.translate(0.0, 54.8, 1.6);
                        pose.mulPose(Axis.YP.rotationDegrees(ship.windSheet(partial)));
                        if (m.part.equals("sail")) {
                            pose.scale(1.0F, 0.15F + 0.85F * ship.sailDeployment(partial), 1.0F);
                        }

                        pose.translate(0.0, -54.8, -1.6);
                }

                VertexConsumer consumer = HempLine.material(buffers, texture, ship.wood());
                float[] paint = tint < 0 ? null : com.yab1oko.yblkships.client.ShipColors.tint(DyeColor.byId(tint));
                if (m.part.equals("port") || m.part.equals("starboard")) {
                    int sign=m.part.equals("port") ? -1 : 1;
                    OarRipples.sample(ship,partial,originPose,pose,sign<0?0:1,(int)m.pivot[2],
                        m.pivot[0]+sign*19.64F,m.pivot[1],m.pivot[2]+13.51F);
                }
                float[] v = m.vertices;
                Pose matrix = pose.last();
                float vScale = m.part.equals("sail") ? 0.15F + 0.85F * ship.sailDeployment(partial) : 1.0F;

                if (!m.part.equals("sail") && !m.part.equals("sheet") && m.stage != 0) {
                    boolean head = m.stage == 1 && m.part.equals("fixed") && m.texture.endsWith("/oak_planks.png");
                    ShipVertices.rigid(consumer, matrix, batch, 0, head ? .83F : 1F, light);
                    pose.popPose();
                    continue;
                }
                for (int i = 0; i < v.length; i += 5) {
                    int n = i / 20 * 3;
                    boolean painted = paint != null && m.stage == 0 && Math.abs(batch.normals[n]) > 0.55 && v[i / 20 * 20 + 1] > 0.0F;
                    float travel = m.part.equals("sail")
                        ? canvasTravelAt(v[i], v[i + 2], 54.8F - v[i + 1], ship.sailDeployment(partial), clothAge) * (.58F + pressure*.55F)
                        : 0.0F;
                    float x = v[i];
                    float y = v[i + 1] + travel * 0.18F;
                    float z = v[i + 2] + travel;
                    if (m.part.equals("sheet")) {
                        float t = Mth.clamp((y - 12.2F) / 20.75F, 0.0F, 1.0F);
                        float deployed = ship.sailDeployment(partial);
                        float angle = ship.windSheet(partial) * (float) (Math.PI / 180.0);
                        float endX = Math.copySign(25.9F, x);
                        float endZ = 3.55F;
                        float billow = canvasTravelAt(endX, endZ, 21.849998F, deployed, clothAge) * (.58F + pressure*.55F);
                        float dz = endZ + billow - 1.6F;
                        x += t * (endX * (Mth.cos(angle) - 1.0F) + dz * Mth.sin(angle));
                        z += t * (1.6F - endZ + dz * Mth.cos(angle) - endX * Mth.sin(angle));
                        y += t * (54.8F + (32.95F + billow * 0.18F - 54.8F) * (0.15F + 0.85F * deployed) - 32.95F);
                    }

                    float wet = m.stage == 0 && ship.isInWater() ? .86F+.14F*Mth.clamp((y+2)/4,0,1) : 1;
                    ShipVertices.emitColor(consumer, matrix, x, y, z, pattern==null?v[i+3]:pattern.u(v[i],v[i+2]), pattern==null?v[i+4]*vScale:pattern.v(v[i+1]),
                        batch.normals[n], batch.normals[n+1], batch.normals[n+2],
                        wet * (painted ? .23F + .77F * paint[0] : 1F),
                        wet * (painted ? .23F + .77F * paint[1] : 1F),
                        wet * (painted ? .23F + .77F * paint[2] : 1F), light);
                }

                if (m.part.equals("fixed") && m.stage == 0) {
                    HullLiveryRenderer.draw(SeaView.preview(ship,ship.livery(),false), batch, 4.0F, 6, pose, buffers, light);
                }

                if (m.part.equals("fixed")) {
                    HullCracks.draw(ship, batch, pose, buffers, light);
                }

                pose.popPose();
            }
        }

        for (int slot = 0; slot < 4; slot++) {
            ItemStack stack = ship.fitting(slot);
            if (stack.getItem() instanceof BlockItem block) {
                pose.pushPose();
                Vec3 at = Drakkar.stationPoint(slot);
                pose.translate(at.x/unit - 3.25, (at.y-.32)/unit, at.z/unit - 3.25);
                pose.scale(6.5F, 6.5F, 6.5F);
                ShipStationRenderer.draw(ship, slot, block, partial, pose, buffers, light);
                pose.popPose();
            }
        }

        if (!ship.ready()) {
            int[] work = com.yab1oko.yblkships.shipyard.WorkPoint.DRAKKAR.point(ship.stage() + 1);
            ShipyardHammer.at(work[0], work[1], work[2], ship.tickCount + partial, pose, buffers, light);
        }

        pose.popPose();
        SternLettering.draw(ship, yaw, partial, pose, buffers, light);
        HullCleatRenderer.draw(ship, yaw, partial, pose, buffers, light);
        this.growthRenderer.draw(ship.growth(), ship.wood().getSerializedName(), yaw, partial, pose, buffers, light);
        if (ship.stage() >= 3) {
            MastheadBanner.drawAt(ship, yaw, ship.flag(false), pose, buffers, light, 5.729428992847442, 0.22460428125);
        }

        BoardingLine.draw(ship, partial, pose, buffers, light);
        HaulAnimation.line(ship, partial, pose, buffers, light);
        super.render(ship, yaw, partial, pose, buffers, light);
    }

    record Batch(DrakkarRenderer.Mesh mesh, ResourceLocation texture, float[] normals, float[] furled, HullPattern pattern) {
        float canvasTravel(int i, float deployed, float age) {
            if (this.furled == null) {
                return 0.0F;
            } else {
                float[] v = this.mesh.vertices();
                float drop = Math.abs(v[i + 1] - this.furled[i + 1]);
                return DrakkarRenderer.canvasTravelAt(v[i], v[i + 2], drop, deployed, age);
            }
        }

        float sailVertex(int index, float deployed) {
            return this.furled == null ? this.mesh.vertices()[index] : Mth.lerp(0.15F + 0.85F * deployed, this.furled[index], this.mesh.vertices()[index]);
        }
    }

    record Mesh(int stage, int buildStep, String part, float[] pivot, String texture, float[] vertices, HullPattern.Layout pattern, boolean bakedGrain) {
    }
}
