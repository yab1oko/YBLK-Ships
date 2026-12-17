package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.WeatherDeck;
import com.yab1oko.yblkships.util.VanillaWood;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class BrigRenderer extends EntityRenderer<Brig> {
    private final HullGrowthRenderer growthRenderer;
    private final Map<DrakkarRenderer.Batch,SailFabric.Panel> panels=new IdentityHashMap<>();
    private final Windlass windlass;
    private final Map<DrakkarRenderer.Batch, int[]> clews = new IdentityHashMap<>();
    private final Map<Boolean, DrakkarRenderer.Batch[]> models = new HashMap<>();
    private final Map<String, ResourceLocation> textures = new HashMap<>();
    private static final String DIR = "textures/entity/watercraft/brig/";
    // The dry deck flares beyond the waterline, especially near the bow.
    // Station, inner half-width and deck height in model pixels.
    private static final float[][] DECK_MASK = {
        {-145,31,28}, {-126,37,28}, {-98,43,26}, {-80,46,24}, {-36,47,20},
        {12,47,20}, {56,46,20}, {80,36,22}, {100,28,24}, {132,11,27}, {149,3,29}
    };
    private static final float[][] WATER = new float[][]{
        {-150.0F, 26.0F}, {-126.0F, 36.0F}, {-82.0F, 42.0F}, {-36.0F, 44.0F}, {12.0F, 44.0F}, {58.0F, 41.0F}, {99.0F, 32.0F}, {132.0F, 18.0F}, {158.0F, 1.0F}
    };
    private static final Map<VanillaWood, ItemStack> WHEELS = new EnumMap<>(VanillaWood.class);

    // Resize once in model space before normals, furling and sheet endpoints are baked.
    // The top edge remains tied to the yard and the two courses stay clear of each other.
    private static DrakkarRenderer.Batch rig(DrakkarRenderer.Mesh mesh) {
        String part=mesh.part();
        boolean fore=part.startsWith("fore_");
        if ((fore || part.startsWith("main_")) && (part.endsWith("_cloth") || part.endsWith("_yard"))) {
            float[] vertices=mesh.vertices();
            for(int i=0;i<vertices.length;i+=5) {
                boolean upper=vertices[i+1]>(fore ? 106F : 125F);
                float width=upper ? 1.18F : 1.12F;
                vertices[i]*=width;
                if(part.endsWith("_cloth")) {
                    float top=fore ? (upper ? 148 : 103) : (upper ? 168 : 123);
                    vertices[i+1]=top-(top-vertices[i+1])*(upper ? 1.065F : 1.16F);
                }
            }
        }
        return DrakkarRenderer.bake(mesh,true);
    }

    public BrigRenderer(Context context) {
        super(context);
        this.windlass = new Windlass(context);
        this.growthRenderer = new HullGrowthRenderer(context, "brig");
        this.shadowRadius = 3.0F;

        for (String name : List.of("brig", "raider_brig")) {
            try (BufferedReader r = context.getResourceManager().openAsReader(ResourceLocation.fromNamespaceAndPath("yblk_ships", "geometry/" + name + ".json"))) {
                this.models
                    .put(
                        name.equals("raider_brig"),
                        Arrays.<DrakkarRenderer.Mesh>stream((DrakkarRenderer.Mesh[])new Gson().fromJson(r, DrakkarRenderer.Mesh[].class))
                            .sorted(java.util.Comparator.comparing(DrakkarRenderer.Mesh::texture))
                            .map(BrigRenderer::rig)
                            .toArray(DrakkarRenderer.Batch[]::new)
                    );
            } catch (IOException var9) {
                throw new IllegalStateException(name, var9);
            }
        }
    }

    private static ItemStack wheelFor(VanillaWood wood) {
        Item item = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "ship_wheel"));
        ItemStack stack = new ItemStack(item);
        stack.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA, new net.minecraft.world.item.component.CustomModelData(wood.ordinal() + 1));
        return stack;
    }

    static void drawWheel(VanillaWood wood, float[] pivot, float angle, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(pivot[0], pivot[1], pivot[2] - 1.28F);
        pose.mulPose(Axis.ZP.rotationDegrees(angle));
        pose.scale(16.0F, 16.0F, 16.0F);
        Minecraft client = Minecraft.getInstance();
        client.getItemRenderer()
            .renderStatic(
                WHEELS.computeIfAbsent(wood, BrigRenderer::wheelFor), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, pose, buffers, client.level, 0
            );
        pose.popPose();
    }

    private static float billow(DrakkarRenderer.Batch batch, int i, float deployed, float age, float pressure) {
        if (batch.furled() == null) return 0;
        float[] v = batch.mesh().vertices();
        float drop = Mth.clamp((batch.furled()[i+1] - v[i+1]) / 45F, 0F, 1F);
        float phase = v[i]*.052F + v[i+2]*.027F - age*(.085F + .09F*pressure);
        float belly = Mth.sin(drop * Mth.PI) * (4.8F + 2.4F * Mth.sin(phase));
        float hem = drop * (2.5F * Mth.sin(phase*1.7F) + 1.4F * Mth.sin(phase - age*.082F));
        return batch.canvasTravel(i, deployed, age) + deployed * pressure * (belly + hem);
    }

    private static int[] clews(DrakkarRenderer.Batch batch) {
        float[] v = batch.mesh().vertices();
        int[] ends = new int[]{0, 0};

        for (int side = 0; side < 2; side++) {
            float best = -Float.MAX_VALUE;

            for (int i = 0; i < v.length; i += 5) {
                float score = (side == 0 ? -v[i] : v[i]) - v[i + 1] * 0.45F;
                if (score > best) {
                    best = score;
                    ends[side] = i;
                }
            }
        }

        return ends;
    }

    private ResourceLocation material(String file) {
        return this.textures.computeIfAbsent(file, f -> ResourceLocation.fromNamespaceAndPath("yblk_ships", DIR + f + ".png"));
    }

    public ResourceLocation getTextureLocation(Brig b) {
        return ShipWood.planks(b.wood());
    }

    public boolean shouldRender(Brig ship, Frustum frustum, double x, double y, double z) {
        return ship.shouldRender(x, y, z) && frustum.isVisible(ship.getBoundingBox().inflate(12.0).expandTowards(0.0, -ship.anchorTravel(1.0F), 0.0));
    }

    public static void renderDeck(WeatherDeck deck, PoseStack pose, MultiBufferSource buffers, int light, float yaw, float partial) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        SeaMotion.apply(deck.ship(), partial, pose);

        for (int i = 0; i < deck.size(); i++) {
            if (!deck.passengerPlace(i) && deck.fitting(i).getItem() instanceof BlockItem block) {
                Vec3 at = deck.point(i);
                if (block instanceof BedItem) {
                    pose.pushPose();
                    pose.translate(at.x - 0.5, at.y, at.z);
                    Minecraft.getInstance()
                        .getBlockRenderer()
                        .renderSingleBlock(block.getBlock().defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                } else {
                    pose.pushPose();
                    float scale = i >= 4 ? 0.9F : 0.75F;
                    pose.translate(at.x - scale / 2.0F, at.y, at.z - scale / 2.0F);
                    pose.scale(scale, scale, scale);
                    ShipStationRenderer.draw(deck.ship(), i, block, partial, pose, buffers, light);
                    pose.popPose();
                }
            }
        }

        pose.popPose();
    }

    public void render(Brig b, float yaw, float tick, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (b.assembly().ready()) {
            SeaMotion.apply(b, tick, pose);
            IronBow.draw(b,pose,buffers,light);
        }

        if (b.assembly().ready()) {
            CannonGeometry.drawMounted(b.hardware(), b.raider(), pose, buffers, light);
        }

        if (!b.assembly().ready()) {
            ShipyardScaffold.BRIG.draw(pose, buffers, light);
        }

        pose.scale(0.0625F, 0.0625F, 0.0625F);
        if (b.assembly().stage() >= 7) {
            Vec3 lead = new Vec3(50.25, 45.4, 78.78);
            windlass.draw(b.wood(),lead, 0F, 1.0F, b.anchorTravel(tick) / 0.0625F, pose, buffers, light);
            ShipAnchor.working(b, tick, lead, 37.6, 11.5, 0.0625F, pose, buffers, light);
        }

        if (b.assembly().stage() > 0 && !b.isUnderWater()) {
            VertexConsumer out = buffers.getBuffer(RenderType.waterMask());
            Matrix4f mat = pose.last().pose();
            out.addVertex(mat, -24.0F, 19.9F, -36.0F);
            out.addVertex(mat, -24.0F, 19.9F, 44.0F);
            out.addVertex(mat, 24.0F, 19.9F, 44.0F);
            out.addVertex(mat, 24.0F, 19.9F, -36.0F);

            OceanMotion.protectDeck(b,out,mat,DECK_MASK);
            for (int i = 1; i < WATER.length; i++) {
                float[] a = WATER[i - 1];
                float[] c = WATER[i];
                out.addVertex(mat, -a[1], 1.0F, a[0]);
                out.addVertex(mat, -c[1], 1.0F, c[0]);
                out.addVertex(mat, c[1], 1.0F, c[0]);
                out.addVertex(mat, a[1], 1.0F, a[0]);
            }
        }

        var breeze = com.yab1oko.yblkships.physics.DimensionWind.sample(b.level(), b.blockPosition());
        float pressure = Mth.clamp(breeze.speed(), 0F, 1.25F);
        float age = ViewOptions.sails ? b.tickCount + tick : 0;
        boolean distant = b.assembly().ready() && ShipVertices.distant(b);
        float deployment = b.sailDeployment(tick);
        float drive = b.windSheet(tick) * 4F + deployment * 540F;
        float sheet = Mth.sin(b.windSheet(tick) * Mth.DEG_TO_RAD);
        var lower = com.yab1oko.yblkships.drakkar.SailDesign.read(b,1);
        var upperCanvas = com.yab1oko.yblkships.drakkar.SailDesign.read(b,2);
        var bow = com.yab1oko.yblkships.drakkar.SailDesign.read(b,3);
        for (DrakkarRenderer.Batch original : this.models.get(b.raider())) {
            var batch=CutMesh.apply(b,original,pose,buffers,light);
            DrakkarRenderer.Mesh m = batch.mesh();
            if (ShipVertices.hiddenProp(m.part(), b, distant)) continue;
            if (distant && ShipVertices.fineDetail(m.part())) continue;
            if (b.assembly().stage() == 0 == m.part().equals("yard_frame") && m.buildStep() <= b.assembly().stage()) {
                ResourceLocation tex = ShipWood.select(batch.texture(), b.wood());
                if (!m.part().startsWith("gun")) {
                    if (!b.raider()) {
                        tex = switch (m.stage()) {
                            case 17, 18, 19, 20 -> this.material(b.wood().getSerializedName() + "/" + m.stage());
                            default -> tex;
                            case 7 -> this.material("paint/" + SeaView.accent(b).getName());
                        };
                    }

                    pose.pushPose();

                    if (m.part().equals("trim_gear")) {
                        float[] center = m.pivot();
                        pose.translate(0, center[1], center[2]);
                        pose.mulPose(Axis.XP.rotationDegrees(drive));
                        pose.translate(0, -center[1], -center[2]);
                    }
                    float payout = m.part().equals("trim_line") ? drive / 2880F : 0;
                    boolean fore = m.part().startsWith("fore_");
                    boolean square = fore || m.part().startsWith("main_");
                    if (square) {
                        float pivot = fore ? 58.0F : -45.0F;
                        pose.translate(0.0F, 0.0F, pivot);
                        pose.mulPose(Axis.YP.rotationDegrees(11.5F + Mth.clamp(b.windSheet(tick), -40.0F, 40.0F)));
                        pose.translate(0.0F, 0.0F, -pivot);
                    }

                    if (m.part().equals("door")) {
                        pose.translate(29.12, 0.0, -100.5);
                        pose.mulPose(Axis.YP.rotationDegrees(90.0F * b.doorAngle(tick)));
                        pose.translate(-29.12, 0.0, 100.5);
                    }
                    SailFabric.Panel pattern = null;
                    var design = m.part().equals("jib") ? bow : m.part().endsWith("_top_cloth") ? upperCanvas : lower;
                    if (b.raider() && batch.furled()!=null) {
                        // Same woven canvas and panel projection as a player-made sail.
                        design = switch (m.part()) {
                            case "main_top_cloth" -> new com.yab1oko.yblkships.drakkar.SailDesign(15,0,11);
                            case "main_cloth","fore_cloth" -> new com.yab1oko.yblkships.drakkar.SailDesign(14,0,0);
                            default -> new com.yab1oko.yblkships.drakkar.SailDesign(0,15,0);
                        };
                    }
                    if (batch.furled()!=null) {
                        if (!b.raider() && design.motif()==0 && design.base()==b.sail().getId()) {
                            design=new com.yab1oko.yblkships.drakkar.SailDesign(SeaView.preview(b,b.sail().getId(),true),0,0);
                        }
                        pattern = panels.computeIfAbsent(batch, key -> SailFabric.Panel.of(key.mesh().vertices(), key.mesh().part().equals("jib")));
                        tex = SailFabric.brig(design,pattern);
                    }
                    VertexConsumer out = HempLine.material(buffers, tex, b.wood());
                    float shade = m.part().equals("hold") ? 180F / 255F : 1F;
                    float deployed = m.part().equals("jib") ? b.jibDeployment(tick) : b.sailDeployment(tick);

                    float[] vx = m.vertices();
                    if (batch.furled() == null) {
                        // Paint uses a 256px sheet. The bare strake behind a livery uses 16px planks.
                        float uvScale = m.stage() == 7 && tex.equals(ShipWood.planks(b.wood())) ? 16F : 1F;
                        ShipVertices.rigid(out, pose.last(), batch, payout, shade, light,
                            b.isInWater() && m.part().equals("fixed") ? 1F : Float.NEGATIVE_INFINITY, uvScale);
                    } else {
                        float[] n = batch.normals();
                        for (int i = 0; i < vx.length; i += 5) {
                            int j = i / 20 * 3;
                            float travel = billow(batch, i, deployed, age, pressure);
                            float lean = square ? 0F : (vx[i+1] - batch.furled()[i+1]) * .35F * deployed * sheet;
                            ShipVertices.emit(out, pose.last(),
                                batch.sailVertex(i, deployed) + lean + .6F * travel,
                                batch.sailVertex(i + 1, deployed) + .2F * travel,
                                batch.sailVertex(i + 2, deployed) + travel,
                                pattern == null ? vx[i+3] : pattern.u(vx[i],vx[i+2]),
                                pattern == null ? vx[i+4] + payout : pattern.v(vx[i+1]), n[j], n[j+1], n[j+2], shade, light);
                        }
                    }

                    if (m.part().equals("helm")) {
                        float turn = b.wheelTurn(tick);
                        drawWheel(b.wood(), m.pivot(), Mth.clamp(turn * 18.0F, -65.0F, 65.0F), pose, buffers, light);
                    }

                    if (m.part().equals("fixed") && (m.stage() == 0 || m.stage() == 1 || m.stage() == 7 || m.stage() >= 12 && m.stage() <= 15)) {
                        HullLiveryRenderer.draw(SeaView.preview(b,b.livery(),false), batch, 10.0F, 10, pose, buffers, light);
                    }

                    if (m.pattern() != null || m.part().equals("fixed")) {
                        HullCracks.draw(b, batch, pose, buffers, light);
                    }

                    pose.popPose();
                    if (!Gunnery.scoped(b) && m.part().equals("jib") && b.assembly().stage() >= 6) {
                        int i = this.clews.computeIfAbsent(batch, cloth -> {
                            float[] v = vx;
                            int nearest = 0;

                            for (int k = 5; k < v.length; k += 5) {
                                if (v[k + 2] + v[k + 1] < v[nearest + 2] + v[nearest + 1]) {
                                    nearest = k;
                                }
                            }

                            return new int[]{nearest};
                        })[0];
                        float travel = billow(batch, i, deployed, age, pressure);
                        float lean = (vx[i + 1] - batch.furled()[i + 1]) * 0.35F * deployed * sheet;
                        Vector3f end = new Vector3f(
                            batch.sailVertex(i, deployed) + lean + 0.6F * travel,
                            batch.sailVertex(i + 1, deployed) + 0.2F * travel,
                            batch.sailVertex(i + 2, deployed) + travel
                        );

                        for (int sign : new int[]{-1, 1}) {
                            CoasterRenderer.sheet(b.wood(),pose, buffers, light, end, sign * 48.25F, 39.4F, 57.5F, pressure, age);
                        }
                    }

                    if (!Gunnery.scoped(b) && square && m.part().endsWith("_cloth") && b.assembly().stage() >= 6) {
                        int[] ends = this.clews.computeIfAbsent(batch, BrigRenderer::clews);
                        float pivot = fore ? 58.0F : -45.0F;
                        float angle = (11.5F + Mth.clamp(b.windSheet(tick), -40.0F, 40.0F)) * (float) (Math.PI / 180.0);
                        boolean upper = m.part().contains("_top");

                        for (int s = 0; s < 2; s++) {
                            int i = ends[s];
                            int sign = s == 0 ? -1 : 1;
                            float travel = billow(batch, i, deployed, age, pressure);
                            Vector3f end = new Vector3f(
                                    batch.sailVertex(i, deployed) + 0.6F * travel,
                                    batch.sailVertex(i + 1, deployed) + 0.2F * travel,
                                    batch.sailVertex(i + 2, deployed) + travel - pivot
                                )
                                .rotateY(angle);
                            end.z += pivot;
                            Vector3f lead = upper
                                ? new Vector3f(sign * (fore ? 65 : 70) * 1.12F, fore ? 103.0F : 123.0F, sign * 13).rotateY(angle).add(0.0F, 0.0F, pivot)
                                : new Vector3f(sign * (fore ? 50.5F : 49.25F), fore ? 39.15F : 40.2F, fore ? 35.0F : -75.0F);
                            CoasterRenderer.sheet(b.wood(),pose, buffers, light, end, lead.x, lead.y, lead.z, pressure, age);
                        }
                    }
                }
            }
        }

        if (!b.assembly().ready()) {
            int[] work = com.yab1oko.yblkships.shipyard.WorkPoint.BRIG.point(b.assembly().stage() + 1);
            ShipyardHammer.at(work[0], work[1], work[2], b.tickCount + tick, pose, buffers, light);
        }

        pose.popPose();
        renderDeck(b.weatherDeck(), pose, buffers, light, -yaw, tick);
        if (b.raider()) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(-yaw));
            SeaMotion.apply(b, tick, pose);
            pose.translate(Brig.BERTH.x - 0.5, Brig.BERTH.y, Brig.BERTH.z);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(Blocks.RED_BED.defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        SternLettering.draw(b, yaw, tick, pose, buffers, light);
        HullCleatRenderer.draw(b, yaw, tick, pose, buffers, light);
        this.growthRenderer.draw(b.growth(), b.wood().getSerializedName(), yaw, tick, pose, buffers, light);
        if (b.assembly().stage() >= 4) {
            MastheadBanner.drawAt(b, yaw, b.raider() ? MastheadBanner.raiderFlag() : b.flag(false), pose, buffers, light, 11.0625, -2.875);
        }

        if (b.assembly().stage() >= 3) {
            MastheadBanner.drawAt(b, yaw, b.raider() ? MastheadBanner.raiderFlag() : b.flag(true), pose, buffers, light, 9.8125, 3.5625);
        }

        BoardingLine.draw(b, tick, pose, buffers, light);
        HaulAnimation.line(b, tick, pose, buffers, light);
        super.render(b, yaw, tick, pose, buffers, light);
    }
}
