package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.yab1oko.yblkships.util.VanillaWood;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.WindField;
import com.yab1oko.yblkships.rowboat.RaiderSloop;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat.Type;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

public final class DinghyRenderer extends EntityRenderer<YblkRowboat> {
    private static final float[][] SLOOP_WATER = {{-63,1},{-47,12},{-24,18},{22,18},{49,15},{62,11}};
    private static final float[][] WATERLINE = new float[][]{
        {-24.5F, 0.01F, 10.1F},
        {-19.0F, 3.91F, 9.7F},
        {-14.56F, 7.32F, 9.3F},
        {-9.15F, 11.55F, 8.95F},
        {-2.5F, 12.15F, 8.8F},
        {7.28F, 12.15F, 8.8F},
        {15.6F, 11.7F, 9.05F},
        {20.8F, 10.2F, 9.45F}
    };
    private final java.util.Map<YblkRowboat,float[]> canvas = new java.util.WeakHashMap<>();
    // Store the deployment at the last change, allowing reversal part way through a transition.
    private float sheet(YblkRowboat boat,int channel,boolean set,float time) {
        float[] state=canvas.computeIfAbsent(boat,b -> new float[]{0,0,b.sailSet()?1:0,0,0,b.jibSet()?1:0});
        int i=channel*3;
        float progress=Mth.clamp((time-state[i])/(channel==0 ? 34F : 20F),0,1);
        float value=Mth.lerp(progress*progress*(3-2*progress),state[i+1],state[i+2]);
        if(state[i+2]!=(set?1:0)) {state[i]=time;state[i+1]=value;state[i+2]=set?1:0;}
        return value;
    }
    private final HullGrowthRenderer growth;
    private final Windlass windlass;
    private final DrakkarRenderer.Batch[] parts;
    private final Map<VanillaWood, ResourceLocation[]> materials = new EnumMap<>(VanillaWood.class);
    private final Map<DrakkarRenderer.Batch, float[]> sailNormals = new IdentityHashMap<>();

    private static float[] smooth(DrakkarRenderer.Batch part) {
        float[] v = part.mesh().vertices();
        float[] result = new float[v.length / 5 * 3];
        HashMap<Vector3f, Vector3f> sums = new HashMap<>();

        for (int i = 0; i < v.length; i += 5) {
            Vector3f key = new Vector3f(v[i], v[i + 1], v[i + 2]);
            int n = i / 20 * 3;
            sums.computeIfAbsent(key, k -> new Vector3f()).add(part.normals()[n], part.normals()[n + 1], part.normals()[n + 2]);
        }

        for (int i = 0; i < v.length; i += 5) {
            Vector3f normal = new Vector3f((Vector3fc)sums.get(new Vector3f(v[i], v[i + 1], v[i + 2])));
            if (normal.lengthSquared() > 1.0E-8F) {
                normal.normalize();
            }

            int j = i / 5 * 3;
            result[j] = normal.x;
            result[j + 1] = normal.y;
            result[j + 2] = normal.z;
        }

        return result;
    }

    public DinghyRenderer(Context context) {
        this(context, false);
    }

    public DinghyRenderer(Context context, boolean sloop) {
        super(context);
        windlass = sloop ? new Windlass(context) : null;
        growth = new HullGrowthRenderer(context, sloop ? "sloop" : "rowboat");
        this.shadowRadius = 0.85F;

        try {
            try (BufferedReader reader = context.getResourceManager()
                    .openAsReader(new ResourceLocation("yblk_ships", sloop ? "geometry/sailing_sloop.json" : "geometry/rowing_dinghy.json"))) {
                this.parts = Arrays.<DrakkarRenderer.Mesh>stream((DrakkarRenderer.Mesh[])new Gson().fromJson(reader, DrakkarRenderer.Mesh[].class))
                    .map(DrakkarRenderer::bake)
                    .toArray(DrakkarRenderer.Batch[]::new);

                for (VanillaWood wood : VanillaWood.values()) {
                    ResourceLocation[] textures = new ResourceLocation[this.parts.length];

                    for (int i = 0; i < this.parts.length; i++) {
                        textures[i] = ShipWood.select(this.parts[i].texture(), wood);
                    }

                    this.materials.put(wood, textures);
                }

                for (DrakkarRenderer.Batch part : this.parts) {
                    if (part.mesh().part().equals("trim_cloth") || part.mesh().part().equals("jib")) {
                        this.sailNormals.put(part, smooth(part));
                    }
                }
            }
        } catch (IOException var16) {
            throw new IllegalStateException("Cannot load rowing dinghy", var16);
        }
    }

    public boolean shouldRender(YblkRowboat boat, Frustum camera, double x, double y, double z) {
        return boat.shouldRender(x, y, z)
            && camera.isVisible(boat.getBoundingBox().inflate(boat.sloop() ? 6.0 : 1.0).expandTowards(0.0, boat.sloop() ? 7.0 : 0.0, 0.0).expandTowards(0,-boat.anchorTravel(1),0));
    }

    public ResourceLocation getTextureLocation(YblkRowboat boat) {
        return this.materials.get(boat.wood())[0];
    }

    public void render(YblkRowboat boat, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var originPose = OarRipples.origin(boat,pose);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180.0F - yaw));
        SeaMotion.apply(boat, partial, pose);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(180));
        IronBow.draw(boat,pose,buffers,light);
        pose.popPose();
        pose.scale(0.0625F, 0.0625F, 0.0625F);
        if (boat.sloop()) {
            windlass.sloop(boat.wood(),boat.anchorTravel(partial), pose, buffers, light);
        }

        WindField wind = DimensionWind.sample(boat.level(), boat.blockPosition());
        boolean remote=ShipVertices.distant(boat);
        float time=boat.tickCount+partial;
        float main=sheet(boat,0,boat.sailSet(),time), jib=sheet(boat,1,boat.jibSet(),time);
        SloopGaff gaff = new SloopGaff(main);
        Vector3f moving = new Vector3f();
        float crosswind = Mth.sin((wind.yaw()-yaw)*Mth.DEG_TO_RAD);
        float breeze = Math.copySign(.38F + .62F*Math.abs(crosswind),crosswind)
            * Mth.clamp(wind.speed()+.25F,.35F,1F);
        float trim = boat.sloop() ? main * Mth.sin((wind.yaw() - yaw) * (float) (Math.PI / 180.0)) * Math.min(22.0F, wind.speed() * 22.0F) : 0.0F;
        ResourceLocation[] textures = this.materials.get(boat.wood());

        for (int index = 0; index < this.parts.length; index++) {
            DrakkarRenderer.Batch batch = this.parts[index];
            pose.pushPose();
            DrakkarRenderer.Mesh mesh = batch.mesh();
            if (jib>.02F || !mesh.part().equals("jib_sheet")) {
                boolean mainsail = mesh.part().equals("trim_cloth");
                boolean trimRig = mesh.part().equals("trim");
                boolean spars = trimRig && batch.texture().getPath().endsWith("/stripped_oak_log.png");
                boolean halyard = trimRig && batch.texture().getPath().endsWith("/3.png");
                boolean wet=boat.isInWater() && mesh.part().equals("hull");
                if (mesh.part().equals("tiller")) {
                    float steer = boat.tiller(partial);
                    pose.translate(0, 0, 68.85);
                    pose.mulPose(Axis.YP.rotationDegrees(steer * 14F));
                    pose.translate(0, 0, -68.85);
                }
                if (mesh.part().startsWith("trim")) {
                    pose.translate(0.0, 22.0, -24.32);
                    pose.mulPose(Axis.YP.rotationDegrees(trim));
                    pose.translate(0.0, -22.0, 24.32);
                }

                if (mesh.part().equals("left") || mesh.part().equals("right")) {
                    int side = mesh.part().equals("left") ? 1 : -1;
                    float phase = 1.57F + boat.getRowingTime(side > 0 ? 1 : 0, partial);
                    if (!RowingAnimation.grip(pose, boat, boat.getControllingPassenger(), partial, yaw - 180, .0625F, 0,
                        side > 0 ? 1 : 0, phase - 1.57F, new Vector3f(side*12.3F,10.52F,1.44F),
                        new Vector3f(side*4F,10.52F,-5.6F))) {
                    pose.translate(side * 12.3, 10.52, 1.44);
                    pose.mulPose(Axis.YP.rotationDegrees(side * (12F + 28F * Mth.sin(phase))));
                    pose.mulPose(Axis.ZP.rotationDegrees(-side * (18F - 13F * Mth.cos(phase))));
                    pose.mulPose(Axis.YP.rotationDegrees(side * 39F));
                    pose.translate(-side * 12.3, -10.52, -1.44);
                    }
                }

                if (!remote && (mesh.part().equals("mainsheet") || mesh.part().equals("jib_sheet"))) {
                    boolean fore=mesh.part().equals("jib_sheet");
                    Vector3f clew;
                    if (fore) {
                        float t=Mth.clamp(((-30.8F+87.52F)*62F+(38F-33.4F)*67.6F)/8414F,0,1);
                        clew=new Vector3f(0,Mth.lerp(jib,Mth.lerp(.94F,38F,33.4F+t*67.6F),38F),
                            Mth.lerp(jib,Mth.lerp(.94F,-30.8F,-87.52F+t*62F),-30.8F));
                    } else {
                        clew=new Vector3f(0,53.5F,43.2F+24.32F).rotateY(trim*Mth.DEG_TO_RAD);
                        clew.z-=24.32F;
                    }
                    for(int sign:new int[]{-1,1}) CoasterRenderer.sheet(boat.wood(),pose,buffers,light,clew,sign*(fore?18:14),
                        fore?22:24.25F,fore?-10.7F:50.1F,breeze,ViewOptions.rigging?time:0);
                    pose.popPose();
                    continue;
                }
                VertexConsumer buffer = HempLine.material(buffers, textures[index], boat.wood());
                int dye = boat.color(mesh.part(), batch.texture().getPath());
                float[] tint = dye >= 0 && (dye != 0 || !this.sailNormals.containsKey(batch)) ? DyeColor.byId(dye).getTextureDiffuseColors() : null;
                if (mesh.part().equals("left") || mesh.part().equals("right")) {
                    int sign=mesh.part().equals("left")?1:-1;
                    OarRipples.sample(boat,partial,originPose,pose,sign>0?1:0,0,sign*25.68F,10.52F,12.83F);
                }
                float[] vertices = mesh.vertices();
                float[] normals = this.sailNormals.getOrDefault(batch, batch.normals());
                int stride = this.sailNormals.containsKey(batch) ? 5 : 20;

                for (int i = 0; i < vertices.length; i += 5) {
                    int n = i / stride * 3;
                    float x = vertices[i];
                    float y = vertices[i + 1];
                    float z = vertices[i + 2];
                    float foldShade = 1;
                    if (mainsail || (spars && y>90 && z>-23.1f) || (halyard && y>90)) {
                        moving.set(x,y,z);
                        if (mainsail) {
                            float flutter = ViewOptions.sails ? Mth.sin(time*.09F+z*.08F) : 0;
                            gaff.gather(moving,breeze*(2+flutter));
                            float span = Mth.clamp((z+24F)/72F,0,1);
                            moving.x += main * span * breeze * (2.4F + flutter * 1.65F);
                            foldShade -= .22f*(1-main)*Mth.clamp(-moving.x/2,0,1);
                        } else {
                            gaff.spar(moving);
                        }
                        x=moving.x;
                        y=moving.y;
                        z=moving.z;
                    } else if (mesh.part().equals("jib")) {
                        float ox=x,oy=y,oz=z;
                        float t = Mth.clamp(((z + 87.52F)*62F + (y-33.4F)*67.6F) / 8414F,0,1);
                        z = Mth.lerp(.94F, z, -87.52F + t*62F);
                        y = Mth.lerp(.94F, y, 33.4F + t*67.6F);
                        x += .8F*Mth.sin(t*42F);
                        float belly=Mth.clamp((oz+87.52F)/62F,0,1);
                        float flutter=ViewOptions.sails ? Mth.sin(time*.09F+oz*.08F) : 0;
                        x=Mth.lerp(jib,x,ox+belly*breeze*(2+flutter)); y=Mth.lerp(jib,y,oy); z=Mth.lerp(jib,z,oz);
                    }
                    if (mesh.part().equals("mainsheet") && y > 32.0F) {
                        Vector3f end = new Vector3f(x, y, z + 24.32F).rotateY(trim * (float) (Math.PI / 180.0));
                        x = end.x;
                        z = end.z - 24.32F;
                    }

                    float shade=wet ? ShipVertices.wet(y,boat.sloop()?19F:9F) : foldShade;
                    ShipVertices.emitColor(buffer, pose.last(), x, y, z, vertices[i+3], vertices[i+4],
                            normals[n], normals[n+1], normals[n+2],
                            tint == null ? shade : shade*tint[0], tint == null ? shade : shade*tint[1],
                            tint == null ? shade : shade*tint[2], light);
                }

                if (mesh.part().equals("hull")) HullCracks.draw(boat.damageFraction(), boat.wood().getSerializedName(), batch, pose, buffers, light);
                if (mesh.part().equals("hull") && batch.texture().getPath().endsWith("/soft.png")) {

                    HullLiveryRenderer.draw(SeaView.preview(boat,boat.livery(),false), batch, boat.sloop() ? 8.6F : 2.4F, boat.sloop() ? 12 : 5, pose, buffers, light);
                }

                pose.popPose();
            } else {
                pose.popPose();
            }
        }

        for (int i = 1; i < boat.bayCount(); i++) {
            if (i < boat.seatCount() && boat instanceof RaiderSloop raid && raid.hasGun(i)) {
                Vec3 at = boat.point(i);
                pose.pushPose();
                pose.translate(-16.0 * at.x, 16.0 * at.y, -16.0 * at.z);
                pose.mulPose(Axis.YP.rotationDegrees(at.x > 0.0 ? 90.0F : -90.0F));
                pose.scale(12.0F, -12.0F, 12.0F);
                pose.translate(0.0, -1.5, 0.0);
                CannonGeometry.drawLevel(pose, buffers, light);
                pose.popPose();
            } else if (boat.fitting(i).getItem() instanceof BlockItem block) {
                Vec3 at = boat.point(i);
                pose.pushPose();
                pose.translate(-16.0 * at.x, 16.0 * at.y, -16.0 * at.z);
                float size = boat.sloop() ? 13.5F : 10.5F;
                pose.scale(size, size, size);
                pose.translate(-0.5, 0.0, -0.5);
                ShipStationRenderer.draw(block, boat.facing(i), boat.burning(i), boat.lid(i, partial), pose, buffers, light);
                pose.popPose();
            }
        }

        if (boat.sloop() && !boat.isUnderWater()) {
            VertexConsumer mask = buffers.getBuffer(RenderType.waterMask());
            Matrix4f matrix = pose.last().pose();
            OceanMotion.protect(boat,mask,matrix,SLOOP_WATER,.0625F,0);
            mask.vertex(matrix, -9.6F, 19.0F, -8.4F).endVertex();
            mask.vertex(matrix, -9.6F, 19.0F, 23.1F).endVertex();
            mask.vertex(matrix, 9.6F, 19.0F, 23.1F).endVertex();
            mask.vertex(matrix, 9.6F, 19.0F, -8.4F).endVertex();
        }

        if (!boat.sloop() && !boat.isUnderWater()) {
            VertexConsumer mask = buffers.getBuffer(RenderType.waterMask());
            Matrix4f matrix = pose.last().pose();

            OceanMotion.protect(boat,mask,matrix,WATERLINE,.0625F,0);
            for (int ix = 1; ix < WATERLINE.length; ix++) {
                float[] a = WATERLINE[ix - 1];
                float[] b = WATERLINE[ix];
                mask.vertex(matrix, -a[1], a[2], a[0]).endVertex();
                mask.vertex(matrix, -b[1], b[2], b[0]).endVertex();
                mask.vertex(matrix, b[1], b[2], b[0]).endVertex();
                mask.vertex(matrix, a[1], a[2], a[0]).endVertex();
            }
        }

        pose.scale(16F, 16F, 16F);
        if (boat instanceof RaiderSloop || !boat.flag().isEmpty()) {
            // This model faces -Z. Cancel its half turn so the banner follows world wind.
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(180F));
            MastheadBanner.drawAt(boat, 0, boat instanceof RaiderSloop ? MastheadBanner.raiderFlag() : boat.flag(), pose, buffers, light, 119 / 16.0, 24.32 / 16.0);
            pose.popPose();
        }
        growth.draw(boat.growth(), boat.wood().getSerializedName(), 0F, 0F, pose, buffers, light);
        pose.popPose();
        SternLettering.draw(boat, yaw, partial, pose, buffers, light);
        HullCleatRenderer.draw(boat, yaw, partial, pose, buffers, light);
        HaulAnimation.line(boat, partial, pose, buffers, light);
        super.render(boat, yaw, partial, pose, buffers, light);
    }
}
