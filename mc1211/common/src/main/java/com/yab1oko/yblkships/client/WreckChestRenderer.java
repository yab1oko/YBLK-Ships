package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.WreckChest;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemDisplayContext;

public final class WreckChestRenderer extends EntityRenderer<WreckChest> {
    private final ItemRenderer items;
    private final EntityRendererProvider.Context context;
    private final HullGrowthRenderer[] coats=new HullGrowthRenderer[7];
    private HullGrowthRenderer coat(int hull) {
        if(coats[hull]==null)coats[hull]=new HullGrowthRenderer(context,switch(hull) {
            case 1->"rowboat"; case 2->"sloop"; case 3->"drakkar"; case 4->"coaster";
            case 5->"brig"; default->"fishing_launch";
        });
        return coats[hull];
    }
    private static final ResourceLocation[] WOOL = java.util.Arrays.stream(net.minecraft.world.item.DyeColor.values())
        .map(color->ResourceLocation.withDefaultNamespace("block/"+color.getName()+"_wool")).toArray(ResourceLocation[]::new);
    private static final java.util.Map<String,ResourceLocation> PLANKS = new java.util.HashMap<>();

    public WreckChestRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.context=context;
        items = context.getItemRenderer();
    }

    @Override public void render(WreckChest entity, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (entity.hull()>0) {
            pose.pushPose();
            float sink=entity.burial(partial);
            pose.translate(0,-sink*6,0);
            pose.mulPose(Axis.XP.rotationDegrees(sink*8));
            renderHull(entity,yaw,pose,buffers,light);
            pose.popPose();
            return;
        }
        if (entity.debris()) {
            renderFragments(entity, partial, pose, buffers, light);
            return;
        }
        double wave = (entity.tickCount + partial) * .115 + entity.getId();
        pose.pushPose();
        float sink=entity.burial(partial);
        pose.translate(0, .48 + .075 * Math.sin(wave)-sink*3, 0);
        pose.mulPose(Axis.XP.rotationDegrees(sink*57));
        pose.scale(1-sink,1-sink,1-sink);
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        var cargo=entity.display();
        pose.mulPose(Axis.ZP.rotationDegrees(7+(float)Math.sin(wave*.8)*4));
        pose.mulPose(Axis.XP.rotationDegrees((float)Math.cos(wave)*4));
        if(cargo.is(net.minecraft.world.item.Items.BREWING_STAND)) {
            // The inventory icon is flat. Use the same model as the mounted station.
            pose.translate(-.5,-.5,-.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                net.minecraft.world.level.block.Blocks.BREWING_STAND.defaultBlockState(),pose,buffers,light,OverlayTexture.NO_OVERLAY);
        } else items.renderStatic(cargo,ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,buffers,entity.level(),entity.getId());
        pose.popPose();
        super.render(entity, yaw, partial, pose, buffers, light);
    }

    @Override public boolean shouldRender(WreckChest entity, net.minecraft.client.renderer.culling.Frustum camera,
                                          double x, double y, double z) {
        if (entity.hull()>0) {
            int radius=switch(entity.hull()){case 5 -> 12; case 4 -> 10; case 2,3 -> 7; default -> 4;};
            int limit=Math.min(56,24+radius*3);
            return entity.distanceToSqr(x,y,z)<limit*limit && camera.isVisible(entity.getBoundingBox().inflate(radius,5,radius));
        }
        if (entity.debris()) return entity.distanceToSqr(x,y,z) < 48*48
            && camera.isVisible(entity.getBoundingBox().inflate(12, 1, 12));
        return super.shouldRender(entity, camera, x, y, z);
    }

    private final java.util.Map<WreckChest, DebrisDrift> drift = new java.util.WeakHashMap<>();

    private final java.util.Map<Integer,WreckMesh> wrecks = new java.util.HashMap<>();

    private void renderHull(WreckChest entity,float yaw,PoseStack pose,MultiBufferSource buffers,int light) {
        double d2=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(entity.position());
        wrecks.computeIfAbsent(entity.hull(), key ->
            new WreckMesh(Minecraft.getInstance().getResourceManager(),key))
            .draw(entity,yaw,pose,buffers,light,d2>22*22,entity.natural()&&d2<22*22?coat(entity.hull()):null);
        if(entity.natural() && d2<21*21)seabed(entity,yaw,pose,buffers,light);
        if(entity.natural()) {
            return; // The generated chest is an actual block.
        }
        pose.pushPose();
        pose.translate(0,.37,0);
        pose.scale(.94F,.94F,.94F);
        items.renderStatic(entity.display(),ItemDisplayContext.NONE,light,OverlayTexture.NO_OVERLAY,pose,buffers,entity.level(),entity.getId());
        pose.popPose();
    }

    private record Prop(double x,double y,double z,float yaw,net.minecraft.world.level.block.Block block){}
    private record Bed(long refresh,net.minecraft.core.BlockPos origin,java.util.List<Prop> props){}
    private final java.util.Map<WreckChest,Bed> beds=new java.util.WeakHashMap<>();

    private static Bed survey(WreckChest entity,float yaw) {
        var level=entity.level();
        var props=new java.util.ArrayList<Prop>();
        long seed=entity.getUUID().getLeastSignificantBits();
        double a=Math.toRadians(yaw),cos=Math.cos(a),sin=Math.sin(a);
        boolean big=entity.hull()==4||entity.hull()==5;
        int count=big?6:entity.hull()==1?2:4;
        double reach=big?9:entity.hull()==1?2:4;
        for(int i=0;i<count;i++){
            if(i%3==0)continue;
            int side=(i%2==0?1:-1);
            double x=side*((big?3.5:1.55)+((seed>>(i*3))&3)*.35);
            double z=((i+.5)/count-.5)*reach;
            var at=net.minecraft.core.BlockPos.containing(entity.getX()+x*cos-z*sin,entity.getY(),entity.getZ()+x*sin+z*cos);
            if(!level.hasChunkAt(at)) continue;
            for(int j=0;j<3&&level.getBlockState(at.below()).is(net.minecraft.world.level.block.Blocks.WATER);j++)at=at.below();
            if(!level.getBlockState(at).is(net.minecraft.world.level.block.Blocks.WATER)
                    ||!level.getBlockState(at.below()).isSolidRender(level,at.below()))continue;
            var block=net.minecraft.world.level.block.Blocks.SEAGRASS;
            props.add(new Prop(at.getX()+.5-entity.getX(),at.getY()-entity.getY(),at.getZ()+.5-entity.getZ(),
                yaw+((seed>>(i+11))&127)-64,block));
        }
        return new Bed(level.getGameTime()+28+(entity.getId()&15),entity.blockPosition(),props);
    }

    private void seabed(WreckChest entity,float yaw,PoseStack pose,MultiBufferSource buffers,int light) {
        var bed=beds.get(entity);
        if (bed==null || bed.refresh()<=entity.level().getGameTime() || !bed.origin().equals(entity.blockPosition())) {
            bed=survey(entity,yaw);
            beds.put(entity,bed);
        }
        var renderer=Minecraft.getInstance().getBlockRenderer();
        for(var p:bed.props()){
            pose.pushPose();
            pose.translate(p.x(),p.y(),p.z());
            pose.mulPose(Axis.YP.rotationDegrees(p.yaw()));
            pose.translate(-.5,0,-.5);
            renderer.renderSingleBlock(p.block().defaultBlockState(),pose,buffers,light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    private void renderFragments(WreckChest field, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        double age = Math.max(0, field.level().getGameTime() - field.debrisStart() + partial);
        double spread = DebrisDrift.spread(age);
        var atlas = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS);
        var out = buffers.getBuffer(RenderType.entityCutoutNoCull(InventoryMenu.BLOCK_ATLAS));
        DebrisDrift water = drift.get(field);
        if (water == null || water.pieces.length != field.fragments()) {
            water = new DebrisDrift(field);
            drift.put(field, water);
        }
        double d2=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceToSqr(field.position());
        double distance=Math.sqrt(d2);
        if(distance<18)water.update(field, Math.floor(age));
        double splash=.13*Math.exp(-age/9);
        float[] dye = field.paint() >= 0 ? com.yab1oko.yblkships.client.ShipColors.tint(net.minecraft.world.item.DyeColor.byId(field.paint())) : null;
        var pos = new net.minecraft.core.BlockPos.MutableBlockPos();
        var timber=atlas.apply(PLANKS.computeIfAbsent(field.timber(),name->ResourceLocation.parse("block/"+name+"_planks")));
        // The extra particles share the wreck marker, including its despawn clock.
        for (int i = 0; i < water.pieces.length; i++) {
            // Keep a mix of cloth, boards and chips at every distance. An even
            // stride used to hide every scrap of cloth at the same time.
            int rank=(i^(i>>3))&7;
            double limit=i%8==0 ? 40 : i%16==1 ? (i%32==1?40:26)
                : rank==0?38:rank<2?30:rank<4?19:12;
            double fade=1-(limit+(i*7%5)-distance)/3;
            if(fade>=1)continue;
            double left = (i % WreckChest.WAVES + 1) * WreckChest.MINUTE - age - (i * 13 % 34);
            if (left <= 0) continue;
            double sink = Math.max(0, 1 - left / 80);
            var piece = water.pieces[i];
            double angle = piece.angle(age, i);
            double radius = piece.radius * spread;
            double x = radius * Math.cos(angle) + piece.prevX + (piece.x - piece.prevX) * partial;
            double z = radius * Math.sin(angle) + piece.prevZ + (piece.z - piece.prevZ) * partial;
            pos.set(field.getX()+x, field.getY()-.12, field.getZ()+z);
            if (!field.level().getFluidState(pos).is(net.minecraft.tags.FluidTags.WATER)) continue;
            boolean fabric = field.cloth() >= 0 && i % 16 == 1;
            boolean board = i % 8 == 0;
            boolean chip = !fabric && !board;
            double bob = Math.sin(age*.105 + i);
            pose.pushPose();
            pose.translate(x, splash - Math.max(0,fade)*.36 + (chip ? .023 + .009*bob : .014 + .026*bob) - sink*sink*1.35, z);
            pose.mulPose(Axis.YP.rotation((float)(angle + i*.79 + .1*bob)));
            pose.mulPose(Axis.ZP.rotation((float)(.09*bob + sink*.85)));
            pose.mulPose(Axis.XP.rotation((float)(.1*Math.cos(age*.085+i))));
            var sprite = fabric ? atlas.apply(WOOL[field.cloth()>>((i/16%3)*4)&15]) : timber;
            pose.scale(1/16F, 1/16F, 1/16F);
            if (board) {
                plank(out, pose, sprite, i/8, light);
            } else {
                Cutout[] patterns = fabric ? CLOTH : SPLINTERS;
                int seed = fabric ? i/16 : i + i/6;
                float[] paint = chip && i % 5 == 2 ? dye : null;
                patterns[seed % patterns.length].draw(out, pose.last(), sprite, i, light, fabric ? 1F : .71F+.07F*((i*7)%5), paint);
            }
            pose.popPose();
        }
    }

    // One four-pixel course from the 16x16 block texture. Never scale the
    // whole tile onto a face or shrink the wood as it slips below the surface.
    private static void plank(VertexConsumer out, PoseStack pose, TextureAtlasSprite sprite, int seed, int light) {
        int length = 16 - 2*(seed%3);
        float tone=.76F+.08F*((seed*3)%4);
        int u = (seed%2)*(16-length), v = (seed%4)*4;
        for (int side=0; side<4; side++) {
            boolean end = side%2!=0;
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(90*side));
            pose.translate(0, 0, end ? length*.5F : 2);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            patch(out, pose.last(), sprite, end ? (side==1 ? u+length-4 : u) : u,
                v+1, end ? 4 : length, 1, tone*(end ? .71F : .84F), light);
            pose.popPose();
        }
        pose.translate(0, .5, 0);
        patch(out, pose.last(), sprite, u, v, length, 4, tone, light);
        pose.translate(0, -1, 0);
        pose.mulPose(Axis.XP.rotationDegrees(180));
        patch(out, pose.last(), sprite, u, v, length, 4, tone*.8F, light);
    }

    // Each # occupies one block texel. Keep the two tips of a split
    // on the same UV grid so the grain continues across the notch.
    private static final Cutout[] SPLINTERS = {
        new Cutout(".##....", ".######", "######.", "..##..."),
        new Cutout("###.....", "######..", ".#######", "..#..##."),
        new Cutout("......##", "..######", "######..", "..##.###"),
        new Cutout("#...", "####", ".##."),
        new Cutout("##...", ".####", "..#.."),
        new Cutout(".###.", "#####", ".#..#")
    };
    private static final Cutout[] CLOTH = {
        new Cutout("..###.....", "..###...##", ".#########", "..#######.",
                   "#########.", ".######...", "...###....", "...##....."),
        new Cutout("####.......", "####.......", "#########..", "#########..",
                   "..#########", "..####.####", "..##....##."),
        new Cutout(".........##", "...##..####", "...########", ".########..",
                   "########...", ".#########.", "....##..###", ".........#.")
    };

    private static final class Cutout {
        private record Run(int start, int end, int row) {}
        private final Run[] runs;
        private final int width, height;

        Cutout(String... rows) {
            width = rows[0].length();
            height = rows.length;
            var spans = new java.util.ArrayList<Run>();
            for (int z=0; z<height; z++) {
                String row = rows[z];
                if (row.length()!=width || width>16 || height>16) throw new IllegalArgumentException(row);
                for (int x=0; x<width;) {
                    if (row.charAt(x)!='#') { x++; continue; }
                    int start = x++;
                    while (x<width && row.charAt(x)=='#') x++;
                    spans.add(new Run(start, x, z));
                }
            }
            runs = spans.toArray(Run[]::new);
        }

        void draw(VertexConsumer out, PoseStack.Pose matrix, TextureAtlasSprite sprite, int seed, int light, float tone, float[] paint) {
            int u = seed*7 % (17-width), v = seed*5 % (17-height);
            for (Run run : runs) {
                for (int j=0; j<4; j++) {
                    int x = j>=2 ? run.end : run.start;
                    int z = run.row + (j==1 || j==2 ? 1 : 0);
                    ShipVertices.emitColor(out, matrix, x-width*.5F, 0, z-height*.5F,
                        atlasU(sprite,u+x), atlasV(sprite,v+z), 0, 1, 0,
                        paint == null ? tone : paint[0], paint == null ? tone : paint[1], paint == null ? tone : paint[2], light);
                }
            }
        }
    }

    // 1.20 expects sprite pixels, 1.21 expects fractions. Interpolating the
    // atlas boundaries directly keeps both versions on the same vanilla tile.
    private static float atlasU(TextureAtlasSprite sprite, int pixel) {
        return net.minecraft.util.Mth.lerp(pixel / 16F, sprite.getU0(), sprite.getU1());
    }

    private static float atlasV(TextureAtlasSprite sprite, int pixel) {
        return net.minecraft.util.Mth.lerp(pixel / 16F, sprite.getV0(), sprite.getV1());
    }

    private static void patch(VertexConsumer out, PoseStack.Pose matrix, TextureAtlasSprite sprite,
                              int u, int v, int width, int depth, float shade, int light) {
        for (int j = 0; j < 4; j++) {
            int dx = j >= 2 ? width : 0;
            int dz = j == 1 || j == 2 ? depth : 0;
            ShipVertices.emit(out, matrix, dx-width*.5F, 0, dz-depth*.5F,
                atlasU(sprite,u+dx), atlasV(sprite,v+dz), 0, 1, 0, shade, light);
        }
    }

    @Override public ResourceLocation getTextureLocation(WreckChest entity) {
        return ResourceLocation.parse("textures/entity/chest/normal.png");
    }
}
