package com.yab1oko.yblkships.client;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.drakkar.NetFishing;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.core.registries.BuiltInRegistries;
import java.io.BufferedReader;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class FishingLaunchRenderer extends EntityRenderer<FishingLaunch> {
    private static final Map<DyeColor, ResourceLocation> DYED_SAILS = new EnumMap<>(DyeColor.class);
    private static final float[][] WATERLINE;
    private final HullGrowthRenderer growth;
    private final DrakkarRenderer.Batch[] batches;

    public FishingLaunchRenderer(Context ctx) {
        super(ctx);
        this.growth = new HullGrowthRenderer(ctx, "fishing_launch");
        ResourceLocation model = ResourceLocation.fromNamespaceAndPath("yblk_ships", "geometry/fishing_launch.json");

        try (BufferedReader in = ctx.getResourceManager().openAsReader(model)) {
            this.batches = Arrays.<DrakkarRenderer.Mesh>stream((DrakkarRenderer.Mesh[])new Gson().fromJson(in, DrakkarRenderer.Mesh[].class))
                .map(DrakkarRenderer::bake)
                .toArray(DrakkarRenderer.Batch[]::new);
        } catch (IOException var8) {
            throw new IllegalStateException(model.toString(), var8);
        }

        this.shadowRadius = 0.9F;
    }

    public ResourceLocation getTextureLocation(FishingLaunch launch) {
        return ShipWood.select(this.batches[0].texture(), launch.wood());
    }

    private static void rotateX(PoseStack pose, float angle, float x, float y, float z) {
        pose.translate(x, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        pose.translate(-x, -y, -z);
    }

    public boolean shouldRender(FishingLaunch launch, Frustum camera, double x, double y, double z) {
        return launch.shouldRender(x, y, z) && camera.isVisible(launch.getBoundingBox().inflate(3.0, 5.0, 3.0));
    }

    private static final RenderType PAINT = RenderType.entityCutoutNoCull(
        ResourceLocation.fromNamespaceAndPath("yblk_ships","textures/entity/watercraft/brig/paint/white.png"));

    private static Vector3f onNet(FishingLaunch launch, float tick, float payout, float x, float y, float z) {
        float free = Mth.clamp((24.7F-y)/18.7F,0,1);
        // Pay out the free end while the mesh still on the axle rotates.
        float edge=Math.min(free,1-payout);
        float radius=2.35F-.95F*payout-.55F*edge;
        float angle=((1-payout)-edge)*10.4F;
        float loose=free-edge;
        float ripple=Mth.sin((launch.tickCount+tick)*.11F+free*5F+x*.12F);
        // The transom reaches z=-35.19. Lead the hanging panel over the aft
        // tangent of the roll and keep the first span clear even in reverse.
        float drop=loose*(34F+.8F*ripple);
        float trail=Math.max(0,6F+launch.netTrail(tick)*3F+launch.meshOffset(x,free,tick));
        float aft=-33.4F-radius*Mth.cos(angle)-loose*trail;
        if (loose>0) aft=Math.min(aft,-35.95F-.075F*drop);
        return new Vector3f(x+loose*(launch.netSwing(tick)*2.5F+.45F*ripple),
            24.7F+radius*Mth.sin(angle)-drop,aft);
    }

    // Keep render-only fish local to the renderer. Never add them to the client world.
    private final java.util.List<java.lang.ref.WeakReference<Mob>> catchModels =
        new java.util.ArrayList<>(java.util.Collections.nCopies(NetFishing.CAPACITY, new java.lang.ref.WeakReference<>(null)));

    private void drawHaul(FishingLaunch boat, float tick, float payout,
                                 PoseStack pose, MultiBufferSource buffers, int light) {
        for (int i=0;i<catchModels.size();i++) {
            var stack = boat.netFish(i);
            if (stack.isEmpty()) continue;
            float side = i%2==0 ? -1 : 1;
            float y = 7.25F + (i/2)*3.45F;
            if ((24.7F-y)/18.7F < 1-payout) continue;
            var at = onNet(boat,tick,payout,side*3.85F,y,-22.56F - (i/2)*3.08F);
            float twitch = Mth.sin((boat.tickCount+tick)*.23F+i*3F);
            pose.pushPose();
            pose.translate(at.x,at.y+.09F*twitch,at.z-.38F);
            pose.mulPose(Axis.XP.rotationDegrees(34F-54F*payout));
            if (side<0) pose.mulPose(Axis.YP.rotationDegrees(180F));
            float angle = switch (i) {
                case 0 -> 29F;
                case 1 -> -12F;
                case 2 -> 16F;
                default -> -27F;
            };
            pose.mulPose(Axis.ZP.rotationDegrees(angle + 2F*twitch));
            var id=NetFishing.modelId(BuiltInRegistries.ITEM.getKey(stack.getItem()));
            var type=BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
            var fish=catchModels.get(i).get();
            if (fish==null || fish.level()!=boat.level() || fish.getType()!=type) {
                boolean extra = NetFishing.extraFish(id) && stack.is(net.minecraft.tags.ItemTags.FISHES);
                if (type==null || !extra && type.getCategory()!=net.minecraft.world.entity.MobCategory.WATER_AMBIENT
                        && type.getCategory()!=net.minecraft.world.entity.MobCategory.WATER_CREATURE
                        || !(type.create(boat.level()) instanceof Mob model) || !extra && !(model instanceof AbstractFish)) {
                    pose.scale(6,6,6);
                    net.minecraft.client.Minecraft.getInstance().getItemRenderer().renderStatic(stack,
                        net.minecraft.world.item.ItemDisplayContext.FIXED,light,0,pose,buffers,boat.level(),i);
                    pose.popPose();
                    continue;
                }
                fish=model;
                catchModels.set(i,new java.lang.ref.WeakReference<>(fish));
            }
            if (fish != null) {
                fish.tickCount = boat.tickCount / 3 + i*7;
                float scale = id.getNamespace().equals("minecraft") ? (stack.is(net.minecraft.world.item.Items.SALMON) ? 4.1F : 6.3F)
                    : Mth.clamp(2.6F/Math.max(fish.getBbHeight(),fish.getBbWidth()),.45F,6F);
                // Fish models point down local Z. Keep four pockets fore-and-aft.
                pose.mulPose(Axis.YP.rotationDegrees((i%3==2 ? 68F : 0F) + side*7));
                scale *= 1.22F;
                pose.mulPose(Axis.ZP.rotationDegrees(-90));
                pose.scale(scale,scale,scale);
                pose.translate(0,-.2,0);
                var dispatcher = net.minecraft.client.Minecraft.getInstance().getEntityRenderDispatcher();
                dispatcher.getRenderer(fish).render(fish,0,(boat.tickCount%3+tick)/3F,pose,buffers,light);
            }
            pose.popPose();
        }
    }

    public void render(FishingLaunch launch, float yaw, float tick, PoseStack pose, MultiBufferSource buffers, int light) {
        var originPose = OarRipples.origin(launch,pose);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (launch.assembly().ready()) {
            SeaMotion.apply(launch, tick, pose);
            IronBow.draw(launch,pose,buffers,light);
        }

        if (!launch.assembly().ready()) {
            ShipyardScaffold.FISHING_LAUNCH.draw(pose, buffers, light);
            pose.translate(0.0, -0.65, 0.0);
        }

        pose.translate(0.0F, 0.54F, 0.0F);
        pose.scale(0.0625F, 0.0625F, 0.0625F);
        if (launch.assembly().ready()) {
            ;
        }

        if (launch.assembly().stage() > 0 && !launch.isUnderWater()) {
            VertexConsumer mask = buffers.getBuffer(RenderType.waterMask());

            OceanMotion.protect(launch,mask,pose.last().pose(),WATERLINE,.0625F,.54F);
            for (int i = 1; i < WATERLINE.length; i++) {
                float[] a = WATERLINE[i - 1];
                float[] b = WATERLINE[i];
                Matrix4f mat = pose.last().pose();
                mask.addVertex(mat, -a[1], 3.8F, a[0]);
                mask.addVertex(mat, -b[1], 3.8F, b[0]);
                mask.addVertex(mat, b[1], 3.8F, b[0]);
                mask.addVertex(mat, a[1], 3.8F, a[0]);
            }
        }

        float time = launch.fold(tick) * 1.35F;
        // The folded spar must clear the inboard shaft throughout the port stroke.
        float mastAngle = -72F * Mth.clamp((time - .6F) / .75F, 0, 1);
        float extension = launch.net(tick);

        int paint=SeaView.preview(launch,launch.livery(),false);
        float[] dye=paint<0?null:com.yab1oko.yblkships.client.ShipColors.tint(DyeColor.byId(paint));
        float payout = extension;
        payout *= payout * (3 - 2 * payout);

        for (DrakkarRenderer.Batch original : this.batches) {
            var batch=CutMesh.apply(launch,original,pose,buffers,light);
            DrakkarRenderer.Mesh mesh = batch.mesh();
            if (launch.assembly().stage() == 0 == mesh.part().equals("yard_frame") && mesh.buildStep() <= launch.assembly().stage()) {
                pose.pushPose();
                String part = mesh.part();
                if (part.equals("mast") || part.equals("yard") || part.equals("cloth")) {
                    rotateX(pose, mastAngle, 13.0F, 12.6F, 23.0F);
                    if (!part.equals("mast")) {
                        pose.translate(13.0F, 0.0F, 23.0F);
                        pose.mulPose(Axis.YP.rotationDegrees(launch.windSheet(tick) * (1.0F - launch.fold(tick))));
                        pose.translate(-13.0F, 0.0F, -23.0F);
                    }

                    if (!part.equals("mast")) {
                        rotateX(pose, -22.0F - 70.0F * Mth.clamp((time - 0.32F) / 0.28F, 0.0F, 1.0F), 13.0F, 64.0F, 23.0F);
                    }

                    if (part.equals("cloth")) {
                        pose.translate(0.0F, 64.0F, 0.0F);
                        pose.scale(1.0F, 1.0F - 0.84F * Mth.clamp(time / 0.32F, 0.0F, 1.0F), 1.0F);
                        pose.translate(0.0F, -64.0F, 0.0F);
                    }

                } else if (part.startsWith("oar_")) {
                    boolean port = part.equals("oar_port");
                    float phase = 1.57F + launch.getRowingTime(port ? 1 : 0, tick);
                    float x = port ? 14.5F : -14.5F;
                    if (!RowingAnimation.grip(pose, launch, launch.getControllingPassenger(), tick, yaw, .0625F, .54F,
                        port ? 1 : 0, launch.getRowingTime(port ? 1 : 0, tick), new Vector3f(x,12.84F,-2.77F),
                        new Vector3f(port ? 3.29F : -3.29F,12.84F,-12.27F))) {
                    pose.translate(x, 12.84, -2.77);
                    pose.mulPose(Axis.YP.rotationDegrees((port ? 1 : -1) * (10F + 28F * Mth.sin(phase))));
                    pose.mulPose(Axis.ZP.rotationDegrees((port ? -1 : 1) * (37F - 14F * Mth.cos(phase))));
                    pose.mulPose(Axis.YP.rotationDegrees((port ? 1 : -1) * 39F));
                    pose.translate(-x, -12.84, 2.77);
                    }
                }

                if (part.startsWith("oar_")) {
                    int sign=part.equals("oar_port")?1:-1;
                    OarRipples.sample(launch,tick,originPose,pose,sign>0?1:0,0,sign*34.14F,12.84F,10.74F);
                }
                float[] v = mesh.vertices();
                float[] n = batch.normals();
                ResourceLocation texture = ShipWood.select(batch.texture(), launch.wood());
                if (part.equals("cloth") && launch.sail() != DyeColor.WHITE) {
                    texture = DYED_SAILS.get(launch.sail());
                }

                VertexConsumer out = HempLine.material(buffers, texture, launch.wood());
                if (!part.equals("fore") && !part.equals("aft")) {
                    boolean strake=dye!=null && part.equals("paintable_hull") && batch.texture().getPath().endsWith("/oak_planks.png");
                    if (strake) {
                        // Replace only the outer plank faces, keeping the inside in its original wood.
                        for (int pass=0;pass<2;pass++) {
                            boolean painted=pass==1;
                            if (painted) out=buffers.getBuffer(PAINT);
                            for (int i=0;i<v.length;i+=20) {
                                int j=i/20*3;
                                float uv=painted?1F/16:1;
                                boolean exterior=(i<68*20 || i>=76*20) && Math.abs(n[j+1])<.75F && v[i]*n[j]+v[i+2]*n[j+2]>0;
                                if (exterior!=painted) continue;
                                for (int k=i;k<i+20;k+=5)
                                    ShipVertices.emitColor(out,pose.last(),v[k],v[k+1],v[k+2],v[k+3]*uv,v[k+4]*uv,n[j],n[j+1],n[j+2],
                                        painted?.10F+.90F*dye[0]:1,painted?.10F+.90F*dye[1]:1,painted?.12F+.88F*dye[2]:1,light);
                            }
                        }
                    } else for (int i = 0; i < v.length; i += 5) {
                        int j = i / 20 * 3;
                        float x = v[i];
                        float y = v[i + 1];
                        float z = v[i + 2];
                        if (part.equals("cloth")) {
                            float span = Mth.clamp((z + 36.4F) / 70.8F, 0.0F, 1.0F);
                            float below = Mth.clamp((63.6F - y) / 28.7F, 0.0F, 1.0F);
                            float belly = Mth.sin(span * (float) Math.PI) * below * (1.0F - launch.fold(tick));
                            float wind = Mth.sin(launch.windSheet(tick) * (float) (Math.PI / 180.0));
                            float age = ViewOptions.sails ? launch.tickCount + tick : 0;
                            x += launch.fold(tick) * Mth.sin(y * .8F) * 1.15F;
                            x -= belly * (5.6F + 3.8F * wind + 1.2F * Mth.sin(age * 0.068F + span * 2.0F));
                            y += belly * 0.3F * Mth.sin(age * 0.06F + span * 2.0F);
                        } else if (part.equals("net")) {
                            if (launch.torn()) {
                                int column = i/20%6;
                                int rows = switch(column) { case 0,4 -> 9; case 1,5 -> 7; case 2 -> 4; default -> 5; };
                                if (i/120 >= rows) continue;
                                payout = Math.max(.54F,payout);
                            }
                            var point = onNet(launch,tick,payout,x,y,z);
                            x=point.x; y=point.y; z=point.z;
                        }

                        ShipVertices.emit(out, pose.last(), x, y, z,
                            v[i+3],
                                part.equals("net") ? (24.7F - v[i+1]) * (.018F + payout * .014F) : v[i+4],
                            n[j], n[j+1], n[j+2], launch.isInWater() && part.equals("paintable_hull") ? ShipVertices.wet(y,3.8F) : 1F, light);
                    }

                    if (part.equals("paintable_hull")) {
                        HullLiveryRenderer.draw(-1, batch, 4.0F, 7, pose, buffers, light);
                    }

                    if ((part.equals("fixed") || part.equals("paintable_hull")) && mesh.buildStep() == 0) {
                        HullCracks.draw(launch, batch, pose, buffers, light);
                    }

                    pose.popPose();
                } else {
                    boolean fore = part.equals("fore");
                    Vec3 pin = fore ? new Vec3(5.8, 16.0, 33.0) : new Vec3(12.4, 14.7, -28.0);
                    Vector3f eye = new Vector3f(-2.08F, 0.0F, fore ? 11.6F : -59.6F)
                        .rotateX((-22.0F - 70.0F * Mth.clamp((time - 0.32F) / 0.28F, 0.0F, 1.0F)) * (float) (Math.PI / 180.0))
                        .rotateY(launch.windSheet(tick) * (1.0F - launch.fold(tick)) * (float) (Math.PI / 180.0));
                    eye.y += 51.4F;
                    eye.rotateX(mastAngle * (float) (Math.PI / 180.0)).add(13.0F, 12.6F, 23.0F);
                    pose.scale(16.0F, 16.0F, 16.0F);
                    HempLine.drawCurve(
                        pose,
                        buffers,
                        pin.scale(0.0625),
                        new Vec3(eye.x / 16.0F, eye.y / 16.0F, eye.z / 16.0F),
                        0.025,
                        0.16 + 0.22 * launch.fold(tick),
                        light,light,null,launch.wood()
                    );
                    pose.popPose();
                }
            }
        }

        if (launch.assembly().stage() >= 3 && !launch.flag(false).isEmpty()) {
            pose.pushPose();
            rotateX(pose, mastAngle, 13.0F, 12.6F, 23.0F);
            pose.translate(13.0F, 69.0F, 23.0F);
            pose.scale(16.0F, 16.0F, 16.0F);
            float wrap = Mth.clamp(time / .6F, 0, 1);
            MastheadBanner.drawAt(launch, 0F, launch.flag(false), pose, buffers, light, 0, 0, wrap*wrap*(3-2*wrap));
            pose.popPose();
        }

        if (!launch.assembly().ready()) {
            int[] work = com.yab1oko.yblkships.shipyard.WorkPoint.LAUNCH.point(launch.assembly().stage() + 1);
            ShipyardHammer.at(work[0], work[1], work[2], launch.tickCount + tick, pose, buffers, light);
        }

        if (launch.assembly().ready()) drawHaul(launch,tick,payout,pose,buffers,light);
        if (launch.fitting().getItem() instanceof BlockItem block) {
            Vec3 station = FishingLaunch.BOW_STATION;
            pose.translate(station.x * 16.0 - 8.0, (station.y - 0.54F) * 16.0, station.z * 16.0 - 8.0);
            pose.scale(16.0F, 16.0F, 16.0F);
            ShipStationRenderer.draw(launch, 0, block, tick, pose, buffers, light);
        }

        pose.popPose();
        if (launch.assembly().ready()) HullCleatRenderer.draw(launch, yaw, tick, pose, buffers, light);
        this.growth.draw(launch.growth(), launch.wood().getSerializedName(), yaw, tick, pose, buffers, light);
        SternLettering.draw(launch, yaw, tick, pose, buffers, light);
        HaulAnimation.line(launch, tick, pose, buffers, light);
        super.render(launch, yaw, tick, pose, buffers, light);
    }

    static {
        for (DyeColor dye : DyeColor.values()) {
            DYED_SAILS.put(dye, ResourceLocation.fromNamespaceAndPath("yblk_ships", "textures/entity/watercraft/fishing_launch/sails/" + dye.getName() + ".png"));
        }

        WATERLINE = new float[][]{{-35.0F, 3.8F}, {-25.0F, 8.0F}, {-16.0F, 9.0F}, {15.0F, 9.0F}, {24.0F, 7.0F}, {31.0F, 3.9F}, {37.0F, 0.45F}};
    }
}
