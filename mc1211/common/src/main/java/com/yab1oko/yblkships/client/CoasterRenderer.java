package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.WindField;
import com.yab1oko.yblkships.util.VanillaWood;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class CoasterRenderer extends EntityRenderer<Coaster> {
    private final HullGrowthRenderer growthRenderer;
    private final Windlass windlass;
    private static final float[][] WATERLINE = new float[][]{
        {-90.0F, 26.0F, 18.0F},
        {-72.0F, 36.0F, 14.0F},
        {-35.0F, 40.0F, 11.0F},
        {19.0F, 39.0F, 11.0F},
        {45.0F, 32.0F, 11.0F},
        {74.0F, 20.0F, 12.0F},
        {100.0F, 4.0F, 14.0F}
    };
    private final DrakkarRenderer.Batch[] batches;
    private final Map<DrakkarRenderer.Batch, CoasterCanvas> canvas = new IdentityHashMap<>();
    private final EnumMap<VanillaWood, ResourceLocation[]> materials = new EnumMap<>(VanillaWood.class);

    static void sheet(com.yab1oko.yblkships.util.VanillaWood wood,PoseStack pose, MultiBufferSource buffers, int light, Vector3f end,
                      float deckX, float deckY, float deckZ, float pressure,float age) {
        pose.pushPose();
        pose.scale(16,16,16);
        var foot=new net.minecraft.world.phys.Vec3(deckX/16,deckY/16,deckZ/16);
        var head=new net.minecraft.world.phys.Vec3(end.x/16,end.y/16,end.z/16);
        double length=head.distanceTo(foot);
        int n=ViewOptions.rigging ? Math.min(8,Math.max(2,(int)length)) : 2;
        var points=new net.minecraft.world.phys.Vec3[n+1];
        double sag=length*(.012+.027*(1-Mth.clamp(Math.abs(pressure),0,1)));
        double sway=0;
        if (ViewOptions.rigging) {
            double phase=age*.073+deckZ*.33+deckX*.14;
            double slack=Math.min(1,length*.18);
            sway=slack*(.047+.05*pressure)*(Math.sin(phase)+.26*Math.sin(phase*2.2));
            sag+=slack*.034*Math.cos(phase*.77);
        }
        for(int i=0;i<=n;i++)points[i]=com.yab1oko.yblkships.drakkar.Rigging.point(foot,head,i/(double)n,sag,sway);
        HempLine.drawCurve(pose,buffers,foot,head,.019,0,light,light,points,wood);
        pose.popPose();
    }

    public CoasterRenderer(Context context) {
        super(context);
        this.windlass = new Windlass(context);
        this.growthRenderer = new HullGrowthRenderer(context, "coaster");
        this.shadowRadius = 2.5F;
        ResourceLocation model = ResourceLocation.fromNamespaceAndPath("yblk_ships", "geometry/coaster.json");

        try (BufferedReader r = context.getResourceManager().openAsReader(model)) {
            this.batches = Arrays.<DrakkarRenderer.Mesh>stream((DrakkarRenderer.Mesh[])new Gson().fromJson(r, DrakkarRenderer.Mesh[].class))
                .sorted(java.util.Comparator.comparing(DrakkarRenderer.Mesh::texture))
                .map(DrakkarRenderer::bake)
                .toArray(DrakkarRenderer.Batch[]::new);
        } catch (IOException var9) {
            throw new IllegalStateException("Loading coaster", var9);
        }

        for (DrakkarRenderer.Batch batch : this.batches) {
            if (batch.furled() != null) {
                this.canvas.put(batch, new CoasterCanvas(batch));
            }
        }

        Arrays.sort(this.batches, Comparator.comparing(batchx -> "clear_pane".equals(batchx.mesh().part())));

        for (VanillaWood wood : VanillaWood.values()) {
            this.materials.put(wood, Arrays.stream(this.batches).map(batch -> {
                ResourceLocation tex = batch.texture();
                String species = wood.getSerializedName();
                if (batch.mesh().part().equals("outer_hull") && tex.getPath().endsWith("/soft.png"))
                    return ShipWood.planks(wood);
                if (batch.mesh().part().equals("cabin_lining") || batch.mesh().part().equals("cabin_window")) {
                    return tex.withPath(tex.getPath().replace("/spruce/", "/" + species + "/"));
                }
                String path = tex.getPath();
                if (wood != VanillaWood.SPRUCE && (path.endsWith("/surface_15.png") || path.endsWith("/surface_19.png"))) {
                    return tex.withPath(path.replace("/coaster/", "/coaster/" + species + "/"));
                }
                return ShipWood.select(tex, wood);
            }).toArray(ResourceLocation[]::new));
        }
    }

    public ResourceLocation getTextureLocation(Coaster ship) {
        return this.materials.get(ship.wood())[0];
    }

    public boolean shouldRender(Coaster ship, Frustum camera, double x, double y, double z) {
        return ship.shouldRender(x, y, z) && camera.isVisible(ship.getBoundingBox().inflate(12.0).expandTowards(0.0, -ship.anchorTravel(1.0F), 0.0));
    }

    public void render(Coaster ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (ship.assembly().ready()) {
            SeaMotion.apply(ship, partial, pose);
            IronBow.draw(ship,pose,buffers,light);
        }

        if (ship.assembly().ready()) {
            CannonGeometry.drawMounted(ship.hardware(), false, pose, buffers, light);
        }

        if (!ship.assembly().ready()) {
            ShipyardScaffold.COASTER.draw(pose, buffers, light);
            pose.translate(0.0, -0.65, 0.0);
        }

        pose.translate(0.0F, 1.05F, 0.0F);
        pose.scale(0.0625F, 0.0625F, 0.0625F);
        if (ship.assembly().stage() >= 7) {
            Vec3 lead = new Vec3(24.57, 24.45, 74.54);
            windlass.draw(ship.wood(),lead, -30F, 0.88F, ship.anchorTravel(partial) / 0.0625F, pose, buffers, light);
            ShipAnchor.working(ship, partial, lead, 16.29, 10.8, 0.0625F, pose, buffers, light);
        }

        if (ship.assembly().stage() > 0 && !ship.isUnderWater()) {
            VertexConsumer mask = buffers.getBuffer(RenderType.waterMask());
            Matrix4f matrix = pose.last().pose();

            OceanMotion.protect(ship,mask,matrix,WATERLINE,.0625F,1.05F);
            for (int i = 1; i < WATERLINE.length; i++) {
                float[] a = WATERLINE[i - 1];
                float[] b = WATERLINE[i];
                mask.addVertex(matrix, -a[1], a[2], a[0]);
                mask.addVertex(matrix, -b[1], b[2], b[0]);
                mask.addVertex(matrix, b[1], b[2], b[0]);
                mask.addVertex(matrix, a[1], a[2], a[0]);
            }
        }

        WindField wind = DimensionWind.sample(ship.level(), ship.blockPosition());
        float strength = Mth.clamp(wind.speed() * 2.0F, 0.0F, 1.0F);
        ResourceLocation[] textures = this.materials.get(ship.wood());
        boolean distant = ship.assembly().ready() && ShipVertices.distant(ship);

        var lower = com.yab1oko.yblkships.drakkar.SailDesign.read(ship,1);
        var upper = com.yab1oko.yblkships.drakkar.SailDesign.read(ship,2);
        var bow = com.yab1oko.yblkships.drakkar.SailDesign.read(ship,3);
        for (int batchIndex = 0; batchIndex < this.batches.length; batchIndex++) {
            DrakkarRenderer.Batch batch = CutMesh.apply(ship,this.batches[batchIndex],pose,buffers,light);
            if (ship.assembly().stage() == 0 == batch.mesh().part().equals("yard_frame") && batch.mesh().buildStep() <= ship.assembly().stage()) {
                ResourceLocation texture = textures[batchIndex];
                String part = batch.mesh().part();
                if (part.equals("fairing")) {
                    int color=SeaView.preview(ship,ship.livery(),false);
                    if (color>=0 && color<16) {
                        float[] rgb=com.yab1oko.yblkships.client.ShipColors.tint(DyeColor.byId(color));
                        var paint=buffers.getBuffer(RenderType.entityCutoutNoCull(ResourceLocation.fromNamespaceAndPath("yblk_ships","textures/entity/watercraft/brig/paint/white.png")));
                        float[] v=batch.mesh().vertices(), n=batch.normals();
                        for (int k=0;k<v.length;k+=5) {
                            int j=k/20*3;
                            ShipVertices.emitColor(paint,pose.last(),v[k],v[k+1],v[k+2],v[k+3]/16,v[k+4]/16,n[j],n[j+1],n[j+2],
                                    .1F+.9F*rgb[0],.1F+.9F*rgb[1],.12F+.88F*rgb[2],light);
                        }
                        if (batch.pattern()!=null) batch.pattern().draw(batch,pose,buffers,light);
                        HullCracks.draw(ship,batch,pose,buffers,light);
                        continue;
                    }
                }
                if (ShipVertices.hiddenProp(part, ship, distant)) continue;
            if (distant && ShipVertices.fineDetail(part)) continue;
                if (!part.startsWith("gun")) {
                    var cloth = this.canvas.get(batch);
                    var design = cloth == null || !part.equals("square_rig") ? bow : cloth.upper() ? upper : lower;
                    boolean patterned = cloth != null && (design.motif()!=0 || design.base()!=ship.sail().getId());
                    if (patterned) texture = SailFabric.texture(design,cloth.bounds());
                    else if (batch.mesh().texture().endsWith("surface_14.png") && ship.sail() != DyeColor.WHITE) {
                        texture = ResourceLocation.fromNamespaceAndPath("yblk_ships", "textures/entity/watercraft/coaster/sails/" + ship.sail().getName() + ".png");
                    }

                    pose.pushPose();
                    float drive = ship.windSheet(partial) * 4F + ship.sailDeployment(partial) * 540F;
                    if (batch.mesh().part().equals("trim_gear")) {
                        float[] center = batch.mesh().pivot();
                        pose.translate(0, center[1], center[2]);
                        pose.mulPose(Axis.XP.rotationDegrees(drive));
                        pose.translate(0, -center[1], -center[2]);
                    }
                    float payout = batch.mesh().part().equals("trim_line") ? drive / 2880F : 0;
                    float trim = 13.0F + Mth.clamp(ship.windSheet(partial), -40.0F, 40.0F);
                    float[] rig = batch.mesh().pivot();
                    if (part.equals("square_rig")) {
                        pose.translate(0.0F, 0.0F, rig[2]);
                        pose.mulPose(Axis.YP.rotationDegrees(trim));
                        pose.translate(0.0F, 0.0F, -rig[2]);
                    }

                    if ("door".equals(batch.mesh().part())) {
                        pose.translate(24.0F, 0.0F, -46.0F);
                        pose.mulPose(Axis.YP.rotationDegrees(90.0F * ship.doorAngle(partial)));
                        pose.translate(-24.0F, 0.0F, 46.0F);
                    }

                    if ("rudder".equals(batch.mesh().part())) {
                        float[] pivot = batch.mesh().pivot();
                        pose.translate(pivot[0], pivot[1], pivot[2]);
                        pose.mulPose(Axis.YP.rotationDegrees(ship.rudderAngle(partial)));
                        pose.translate(-pivot[0], -pivot[1], -pivot[2]);
                    }

                    VertexConsumer out = HempLine.material(buffers, texture, ship.wood());
                    float[] vs = batch.mesh().vertices();
                    float[] ns = batch.normals();
                    boolean jib = batch.furled() != null && !part.equals("square_rig");
                    float deployed = jib ? ship.jibDeployment(partial) : ship.sailDeployment(partial);
                    float age = ViewOptions.sails ? ship.tickCount + partial : 0;
                    float relative = (wind.yaw() - yaw - (jib ? 0.0F : trim - 13.0F)) * (float) (Math.PI / 180.0);
                    float pressure = strength * (jib ? -Mth.sin(relative) : Mth.cos(relative));
                    if (cloth != null) {
                        cloth.draw(pose, out, light, deployed, pressure, strength, age, patterned);
                    } else if (part.equals("yard_brace")) {
                        float sin = Mth.sin(trim * (float) (Math.PI / 180.0));
                        float cos = Mth.cos(trim * (float) (Math.PI / 180.0));
                        for (int i = 0; i < vs.length; i += 5) {
                            int n = i / 20 * 3;
                            float x = vs[i], z = vs[i+2];
                            float t = Mth.clamp((vs[i+1] - rig[0]) / (rig[1] - rig[0]), 0F, 1F);
                            float dz = z - rig[2];
                            ShipVertices.emit(out, pose.last(),
                                Mth.lerp(t, x, x*cos + dz*sin), vs[i+1],
                                Mth.lerp(t, z, rig[2] + dz*cos - x*sin),
                                vs[i+3], vs[i+4] + payout, ns[n], ns[n+1], ns[n+2], 1F, light);
                        }
                    } else {
                        ShipVertices.rigid(out, pose.last(), batch, payout, 1F, light, ship.isInWater() && batch.mesh().part().equals("fixed") ? 11F : Float.NEGATIVE_INFINITY);
                    }

                    if (part.equals("helm")) {
                        BrigRenderer.drawWheel(ship.wood(), batch.mesh().pivot(), ship.rudderAngle(partial) * 2.5F, pose, buffers, light);
                    }

                    if (part.equals("outer_hull") || part.equals("fairing")) {
                        HullLiveryRenderer.draw(-1, batch, 2.0F, 9, pose, buffers, light);
                    }

                    if (part.equals("outer_hull") || part.equals("fairing") || part.equals("fixed") || part.equals("cabin_floor")) {
                        HullCracks.draw(ship, batch, pose, buffers, light);
                    }

                    pose.popPose();
                    if (cloth != null && !Gunnery.scoped(ship)) {
                        for (int side = 0; side < 2; side++) {
                            Vector3f end = cloth.clew(side, deployed, pressure, strength, age);
                            if (!jib) {
                                end.z = end.z - rig[2];
                                end.rotateY(trim * (float) (Math.PI / 180.0));
                                end.z = end.z + rig[2];
                            }

                            boolean fore = jib || rig[2] > 0.0F;
                            int sign = side == 0 ? -1 : 1;
                            if (!jib && vs[1] > 120.0F) {
                                Vector3f lead = new Vector3f(sign * (fore ? 46 : 52), fore ? 85.0F : 103.0F, 4 + sign * (fore ? 10 : 12));
                                lead.rotateY(trim * (float) (Math.PI / 180.0));
                                sheet(ship.wood(),pose, buffers, light, end, lead.x, lead.y, lead.z + rig[2], pressure, age);
                            } else {
                                sheet(ship.wood(),pose, buffers, light, end, sign * (fore ? 38 : 40), fore ? 17.12F : 21.05F, fore ? 37.0F : -49.0F, pressure, age);
                            }
                        }
                    }
                }
            }
        }

        Minecraft mc = Minecraft.getInstance();
        if (ship.bed().getItem() instanceof BlockItem bed) {
            pose.pushPose();
            pose.translate(Coaster.BED_X * 16 - 8, 22.0, Coaster.BED_Z * 16);
            pose.scale(16.0F, 16.0F, 16.0F);
            mc.getBlockRenderer().renderSingleBlock(bed.getBlock().defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        for (int slot = 0; slot < 8; slot++) {
            ItemStack stack = ship.fitting(slot);
            if (stack.getItem() instanceof BlockItem block) {
                pose.pushPose();
                pose.translate(Coaster.stationX(slot) * 16.0 - 6.0, Coaster.stationFloor(slot), Coaster.stationZ(slot) * 16.0 - 6.0);
                pose.scale(12.0F, 12.0F, 12.0F);
                ShipStationRenderer.draw(ship, 20 + slot, block, partial, pose, buffers, light);
                pose.popPose();
            }
        }

        if (!ship.assembly().ready()) {
            int[] work = com.yab1oko.yblkships.shipyard.WorkPoint.COASTER.point(ship.assembly().stage() + 1);
            ShipyardHammer.at(work[0], work[1], work[2], ship.tickCount + partial, pose, buffers, light);
        }

        pose.popPose();
        BrigRenderer.renderDeck(ship.weatherDeck(), pose, buffers, light, -yaw, partial);
        if (ship.assembly().stage() >= 4) {
            MastheadBanner.drawAt(ship, yaw, ship.flag(false), pose, buffers, light, 11.112499952316284, -2.5625);
        }

        if (ship.assembly().stage() >= 3) {
            MastheadBanner.drawAt(ship, yaw, ship.flag(true), pose, buffers, light, 9.987499952316284, 2.75);
        }

        SternLettering.draw(ship, yaw, partial, pose, buffers, light);
        HullCleatRenderer.draw(ship, yaw, partial, pose, buffers, light);
        this.growthRenderer.draw(ship.growth(), ship.wood().getSerializedName(), yaw, partial, pose, buffers, light);
        BoardingLine.draw(ship, partial, pose, buffers, light);
        HaulAnimation.line(ship, partial, pose, buffers, light);
        super.render(ship, yaw, partial, pose, buffers, light);
    }
}
