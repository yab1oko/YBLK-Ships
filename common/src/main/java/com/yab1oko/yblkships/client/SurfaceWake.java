package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.joml.Matrix4f;
import java.util.ArrayDeque;
import java.util.Map;
import java.util.IdentityHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Leave short-lived foam in world space so the wake follows the path through a turn. */
final class SurfaceWake {
    private static final RenderType FOAM = RenderType.entityTranslucent(new ResourceLocation("minecraft","textures/block/white_concrete.png"));
    // RenderType memoizes by texture name. Recycle slots across stops, worlds and detail changes.
    private static final java.util.BitSet slots=new java.util.BitSet();
    private static final Map<Entity,Wake> TRAILS = new IdentityHashMap<>();
    private record Fleck(Vec3 at, Vec3 out, double speed, int birth, double size, int lane) {}

    static void clear() {
        for (Wake wake : TRAILS.values()) wake.close();
        TRAILS.clear();
    }

    // Drop inactive boats even when the world renderer is hidden.
    static void prune(net.minecraft.world.level.Level level) {
        if (TRAILS.isEmpty()) return;
        var it=TRAILS.entrySet().iterator();
        while (it.hasNext()) {
            var entry=it.next();
            var boat=entry.getKey();
            var wake=entry.getValue();
            if (boat.isRemoved() || boat.level()!=level || wake.trail.isEmpty() || boat.tickCount-wake.trail.getLast().birth>=46) {
                wake.close();
                it.remove();
            }
        }
    }

    static void emit(Entity boat, Vec3 at, Vec3 out, double speed, int lane) {
        var trail = TRAILS.computeIfAbsent(boat, key -> new Wake()).trail;
        while (trail.size() >= 384) trail.removeFirst();
        trail.addLast(new Fleck(at,out,speed,boat.tickCount,.055+boat.level().random.nextFloat()*.085,lane));
    }

    // Translucent foam must blend with the finished water surface, not mask it in the entity pass.
    static void render(PoseStack pose,float partial) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null || ViewOptions.water == 0 || (TRAILS.isEmpty() && !OarRipples.hasEddies())) return;
        var camera = mc.gameRenderer.getMainCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        OceanMotion.beginFoam(mc.level);
        pose.pushPose();
        try {
            pose.translate(-camera.x,-camera.y,-camera.z);
            for (var entry : TRAILS.entrySet()) {
                var boat=entry.getKey();
                if (boat.isRemoved() || boat.level()!=mc.level || boat.distanceToSqr(camera)>1600) continue;
                draw(boat,entry.getValue(),pose,buffers,net.minecraft.client.renderer.LevelRenderer.getLightColor(mc.level,boat.blockPosition().above()));
            }
            if (OarRipples.hasEddies()) {
                OarRipples.render(buffers.getBuffer(FOAM),pose,mc.level.getGameTime()+partial);
                buffers.endBatch(FOAM);
            }
        } finally {
            OceanMotion.endFoam();
            pose.popPose();
        }
    }

    private static void draw(Entity boat, Wake wake, PoseStack pose, MultiBufferSource.BufferSource buffers, int light) {
        var camera=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        boolean distant=boat.distanceToSqr(camera)>324;
        int density=ViewOptions.water>1 ? (distant?8:16) : (distant?4:8);
        if (wake.tick!=boat.tickCount || wake.density!=density) {
            var trail=wake.trail;
            while (!trail.isEmpty() && boat.tickCount-trail.getFirst().birth>=46) trail.removeFirst();
            if (trail.isEmpty()) return;
            wake.begin(density,boat.tickCount);
            rebuild(boat,trail,wake);
        }
        wake.draw(pose,buffers,light);
    }

    private static void rebuild(Entity boat,ArrayDeque<Fleck> trail,Wake wake) {
        // Sample at mid-tick. World-space foam stays anchored while the sea moves every frame.
        float partial=.5F;
        // Separate bow and stern samples for each side. Never bridge dry cells or teleport gaps.
        Section[] last = new Section[8];
        pixels.begin(boat,trail.getFirst().at,trail.getLast().at.y,wake.density);
        var line=SeaView.Waterline.of(boat);
        double scale = Math.min(1,line.bow()*.28);
        double sizeScale=Math.sqrt(scale), opacityScale=Math.pow(scale,.78);
        var block=new BlockPos.MutableBlockPos();
        for (var f : trail) {
            // Spray lanes fade to zero after one third of the lifetime.
            if ((f.lane==4 || f.lane==5) && boat.tickCount-f.birth>=15) continue;
            double t = (boat.tickCount + partial - f.birth)/46.;
            // The rendered hull interpolates one tick behind the last simulation sample.
            double age = Math.max(0, t*46 - 1);
            double distance = age*f.speed;
            double drift = switch(f.lane/2) {
                case 0 -> line.beam()*Math.min(1,distance/(line.bow()*.68)) + distance*.31;
                case 2 -> Math.min(.55,age*.045);
                case 3 -> t*.31;
                default -> distance*.14;
            };
            // Slow variations break up straight tracks without moving old samples with the hull.
            double eddy=Math.sin(f.birth*.43+f.lane*1.7)*Math.min(.24,age*.018);
            Vec3 at = f.at.add(f.out.scale(drift+eddy));
            block.set(at.x,at.y-.05,at.z);
            if (!boat.level().getFluidState(block).is(FluidTags.WATER) || !boat.level().isEmptyBlock(block.above())) { last[f.lane]=null; continue; }
            double radius = (.19 + f.size*.62) * (1.16 + 2.24*t) * sizeScale;
            float alpha = (float)(opacityScale*Math.min(1,f.speed*4.6)*(1-t)*(1-.28*t));
            if (f.lane>=6) radius *= 1.44;
            if (f.lane<2) {
                // Outgoing waves outlive the churn under the stern.
                alpha *= (float)(1+.95*t);
                radius *= .78;
            } else if (f.lane<4) alpha *= .80F;
            if (f.lane==4 || f.lane==5) {
                alpha *= (float)Math.max(0,1-t*3);
            }
            Section current = new Section(at, radius, alpha, f.birth);
            Section previous = last[f.lane];
            last[f.lane] = current;
            if (previous == null || current.tick > previous.tick+3
                    || current.center.distanceToSqr(previous.center)>3.2) continue;
            pixels.stroke(previous,current,f.lane);
        }
        bowWave(boat,partial,trail);
        pixels.flush(wake,boat);
    }

    // Work on a water-aligned grid. Adjacent samples share pixels, so crossing lanes
    // and slow turns cannot stack dozens of translucent layers on the same cell.
    private static final PixelField pixels = new PixelField();
    private record Section(Vec3 center, double radius, float alpha, int tick) {}

    private static final class PixelField {
        private final float[] strength=new float[512*512];
        private final float[] height=new float[strength.length];
        private final int[] used=new int[strength.length];
        private int count, x0, z0, density;
        private double surface;
        // A 512-pixel grid at four pixels/block spans at most 129 blocks per axis.
        private final double[] levels = new double[129*129];
        private final int[] colors = new int[levels.length];
        private final int[] stamps = new int[levels.length];
        private final int[] tiles = new int[levels.length];
        private int pass;

        void begin(Entity boat, Vec3 oldest, double y, int resolution) {
            density=resolution;
            // Leave room for the oldest stern pixels even at full sail.
            var middle=boat.position().lerp(oldest,.5);
            x0=(int)Math.floor(middle.x*density)-256;
            z0=(int)Math.floor(middle.z*density)-256;
            surface=y;
            count=0;
        }

        void stroke(Section a, Section b, int lane) {
            if (a.alpha < .045F && b.alpha < .045F) return;
            double ax=a.center.x*density-x0, az=a.center.z*density-z0;
            double dx=(b.center.x-a.center.x)*density, dz=(b.center.z-a.center.z)*density;
            double len=dx*dx+dz*dz;
            double invLen=len<.001 ? 0 : 1/len;
            double falloff=lane>=6 ? .90 : 1;
            double r=Math.max(1,(a.radius+b.radius)*.54*density);
            int minX=Math.max(0,(int)Math.floor(ax+Math.min(dx,0)-r));
            int minZ=Math.max(0,(int)Math.floor(az+Math.min(dz,0)-r));
            int maxX=Math.min(511,(int)(ax+Math.max(dx,0)+r));
            int maxZ=Math.min(511,(int)(az+Math.max(dz,0)+r));
            double r2=r*r, invRadius2=1/r2;
            for (int z=minZ;z<=maxZ;z++) for (int x=minX;x<=maxX;x++) {
                double sx=x+.5-ax, sz=z+.5-az;
                double t=Math.min(1,Math.max(0,(sx*dx+sz*dz)*invLen));
                sx-=dx*t;
                sz-=dz*t;
                double d2=sx*sx+sz*sz;
                if (d2>=r2) continue;
                double q=d2*invRadius2;
                float value=(float)((a.alpha+(b.alpha-a.alpha)*t)*(1-.88*q)*falloff);
                int index=x+z*512;
                if (value<.045F) continue;
                if (lane<2) height[index]=Math.max(height[index],value*value*(lane<0?.21F:.085F));
                if (value<=strength[index]) continue;
                if (strength[index]==0) used[count++]=index;
                strength[index]=value;
            }
        }

        // Each grid corner is shared by four cells, including at the base of a crest.
        float lift(int x,int z) {
            return x<=0 || x>=512 || z<=0 || z>=512 ? 0 : corner(x+z*512);
        }

        float corner(int i) {
            if (i<513 || i>=height.length || (i&511)==0) return 0;
            return .25F*(height[i]+height[i-1]+height[i-512]+height[i-513]);
        }

        void flush(Wake wake,Entity boat) {
            var cell=new BlockPos.MutableBlockPos();
            var image=wake.texture.getPixels();
            int baseX=Math.floorDiv(x0,density), baseZ=Math.floorDiv(z0,density);
            if (++pass == 0) {
                java.util.Arrays.fill(stamps,0);
                pass=1;
            }
            for (int i=0;i<count;i++) {
                int index=used[i], x=x0+(index&511), z=z0+(index>>9);
                float amount=strength[index];
                strength[index]=0;
                if (amount<.09F) continue;
                // Break dense crests into patches, with finer gaps inside each patch.
                int px=x*(16/density), pz=z*(16/density);
                float churn=.35F*noise(px>>2,pz>>2)+.4F*noise(px>>1,pz>>1)+.25F*noise(px,pz);
                float froth=Math.min(.79F,amount)*.64F+churn-.32F;
                if (froth<.24F) continue;
                float alpha=Math.min(1,amount*2.35F)*Math.min(.88F,(froth-.18F)*1.48F);
                if (alpha<.08F) continue;
                int bx=Math.floorDiv(x,density), bz=Math.floorDiv(z,density);
                int slot=bx-baseX+(bz-baseZ)*129;
                if (stamps[slot]!=pass) {
                    stamps[slot]=pass;
                    cell.set(bx,(int)Math.floor(surface-.06),bz);
                    var water=boat.level().getFluidState(cell);
                    levels[slot]=Double.NaN;
                    tiles[slot]=-1;
                    if (water.is(FluidTags.WATER) && boat.level().isEmptyBlock(cell.above())) {
                        levels[slot]=cell.getY()+water.getHeight(boat.level(),cell)+.018;
                        colors[slot]=net.minecraft.client.renderer.BiomeColors.getAverageWaterColor(boat.level(),cell);
                    }
                }
                if (Double.isNaN(levels[slot])) continue;
                if (tiles[slot]<0) {
                    if (wake.count==Wake.CAPACITY) continue;
                    tiles[slot]=wake.add(bx,bz,levels[slot],bx*density-x0,bz*density-z0);
                }
                int tile=tiles[slot];
                int rgb=palette(froth,colors[slot]);
                int abgr=((int)(255*alpha)<<24) | ((rgb&255)<<16) | (rgb&0xff00) | ((rgb>>16)&255);
                image.setPixelRGBA((tile%32)*density+(x&(density-1)),(tile/32)*density+(z&(density-1)),abgr);
            }
            // Only contiguous slots [0, count) are drawn. Unused rows are never sampled.
            if (wake.count>0) {
                wake.texture.bind();
                image.upload(0,0,0,0,0,image.getWidth(),((wake.count+31)/32)*density,false,false);
            }
            for (int i=0;i<count;i++) height[used[i]]=0;
        }
    }

    // One atlas tile per wet block. The eight foam lanes share the same coverage mask.
    // Four half-block quads follow the sea and the crest instead of emitting up to 256 pixel quads.
    private static final class Wake {
        static final int CAPACITY=32*32;
        final ArrayDeque<Fleck> trail=new ArrayDeque<>();
        final int[] x=new int[CAPACITY], z=new int[CAPACITY];
        final double[] y=new double[CAPACITY];
        final float[] lifts=new float[CAPACITY*9];
        final boolean[] raised=new boolean[CAPACITY];
        int count, density, slot, tick=Integer.MIN_VALUE;
        DynamicTexture texture;
        ResourceLocation id;
        RenderType layer;
        private VertexBuffer mesh;
        private int meshLight;
        private boolean dirty;
        private final Matrix4f modelView=new Matrix4f();

        void close() {
            if (mesh!=null) {
                mesh.close();
                mesh=null;
            }
            if (texture==null) return;
            Minecraft.getInstance().getTextureManager().release(id);
            texture.close();
            slots.clear(slot);
            texture=null;
        }

        void begin(int resolution,int now) {
            if (density!=resolution) {
                close();
                density=resolution;
                texture=new DynamicTexture(32*density,32*density,true);
                slot=slots.nextClearBit(0);
                slots.set(slot);
                id=new ResourceLocation("yblk_ships","dynamic/wake_"+slot);
                Minecraft.getInstance().getTextureManager().register(id,texture);
                layer=RenderType.entityTranslucent(id);
            } else if (count!=0) {
                // Slots are contiguous. Clear only the rows touched by the previous tick.
                texture.getPixels().fillRect(0,0,32*density,((count+31)/32)*density,0);
            }
            dirty=true;
            tick=now;
            count=0;
        }

        int add(int bx,int bz,double level,int gx,int gz) {
            int tile=count++;
            x[tile]=bx; z[tile]=bz; y[tile]=level;
            boolean crest=false;
            for (int i=0;i<9;i++) {
                float lift=pixels.lift(gx+(i%3)*density/2,gz+(i/3)*density/2);
                lifts[9*tile+i]=lift;
                crest |= lift!=0;
            }
            raised[tile]=crest;
            return tile;
        }

        void draw(PoseStack pose,MultiBufferSource.BufferSource buffers,int light) {
            if (count==0) return;
            boolean waves=OceanMotion.hasFoamWaves();
            if (waves || WakeMode.shaderPipeline) {
                emitTiles(buffers.getBuffer(layer),pose,light,waves);
                buffers.endBatch(layer);
                return;
            }

            // The atlas and crest move once per tick. Its tiles never overlap, so a
            // camera move needs only a new transform, not another translucent sort.
            if (mesh==null) mesh=new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
            mesh.bind();
            try {
                if (dirty || meshLight!=light) {
                    var builder=Tesselator.getInstance().getBuilder();
                    builder.begin(VertexFormat.Mode.QUADS,DefaultVertexFormat.NEW_ENTITY);
                    emitTiles(builder,IDENTITY,light,false);
                    mesh.upload(builder.end());
                    meshLight=light;
                    dirty=false;
                }
                layer.setupRenderState();
                try {
                    RenderSystem.getModelViewMatrix().mul(pose.last().pose(),modelView);
                    mesh.drawWithShader(modelView,RenderSystem.getProjectionMatrix(),RenderSystem.getShader());
                } finally {
                    layer.clearRenderState();
                }
            } finally {
                VertexBuffer.unbind();
            }
        }

        private static final PoseStack IDENTITY=new PoseStack();

        private void emitTiles(VertexConsumer out,PoseStack pose,int light,boolean waves) {
            for (int tile=0;tile<count;tile++) {
                // One full UV tile on flat water. Keep half-block vertices along every
                // raised edge and on animated oceans so shared boundaries still match.
                int step=waves || raised[tile] ? 1 : 2;
                for (int row=0;row<2;row+=step) for (int col=0;col<2;col+=step) {
                    for (int i=0;i<4;i++) {
                        int dx=col+(i>=2?step:0), dz=row+(i==1||i==2?step:0);
                        double wx=x[tile]+dx*.5, wz=z[tile]+dz*.5;
                        double wy=y[tile]+lifts[9*tile+dz*3+dx];
                        if (waves) wy+=OceanMotion.foam(wx,y[tile],wz);
                        float u=((tile%32)+dx*.5F)/32F, v=((tile/32)+dz*.5F)/32F;
                        out.vertex(pose.last().pose(),(float)wx,(float)wy,(float)wz)
                            .color(255,255,255,255).uv(u,v)
                            .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.last().normal(),0,1,0).endVertex();
                    }
                }
            }
        }
    }

    static int hash(int x,int z) {
        int n=x*0x45d9f3b+z*0x119de1f3;
        n=(n^(n>>>16))*0x45d9f3b;
        return n^(n>>>16);
    }

    static float noise(int x,int z) { return (hash(x,z)&255)/255F; }

    // Tint the translucent edges with the same blended biome colour as vanilla water.
    static int palette(float foam,int water) {
        float white=foam<.29F ? .08F : foam<.44F ? .28F : foam<.56F ? .54F
             : foam<.67F ? .69F : foam<.8F ? .85F : 1F;
        return net.minecraft.util.FastColor.ARGB32.lerp(white,water,0xffffff);
    }

    static void tile(com.mojang.blaze3d.vertex.VertexConsumer out,PoseStack pose,int light,
                     double x,double y,double z,double size,float foam,float alpha,int water,int index) {
        int rgb=palette(foam,water);
        for(int i=0;i<4;i++) {
            float lift=index<0?0:pixels.corner(index+(i>=2?1:0)+(i==1||i==2?512:0));
            double wx=x+(i>=2?size:0), wz=z+(i==1||i==2?size:0);
            double wave=OceanMotion.foam(wx,y,wz);
            out.vertex(pose.last().pose(),(float)wx,(float)(y+wave+lift),(float)wz)
                .color(rgb>>16,(rgb>>8)&255,rgb&255,(int)(255*alpha)).uv(.5F,.5F)
                .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.last().normal(),0,1,0).endVertex();
        }
    }
    // Build a rolling cross-section against the moving hull, independent of old wake positions.
    private static void bowWave(Entity boat, float partial, ArrayDeque<Fleck> trail) {
        var line = SeaView.Waterline.of(boat);
        var origin = boat.getPosition(partial);
        float yaw = net.minecraft.util.Mth.rotLerp(partial,boat.yRotO,boat.getYRot());
        Vec3 forward = Vec3.directionFromRotation(0,yaw);
        double speed = 0;
        int samples = 0;
        var recent = trail.descendingIterator();
        while (recent.hasNext() && samples<5) {
            var f=recent.next();
            if (boat.tickCount-f.birth>5) break;
            if (f.lane<=1) { speed+=f.speed; samples++; }
        }
        if (samples==0) return;
        double power = Math.min(1,.38+line.bow()*.19)*Math.min(1,speed*4.5/samples)*Math.min(1,samples*.36);
        if (forward.dot(boat.position().subtract(new Vec3(boat.xo,boat.yo,boat.zo)))<0) return;
        double time=boat.tickCount+partial;
        // A short pressure crest breaks at the shoulders. The outer wake peels away
        // from the hull and dissipates on the same water grid as the stern wash.
        int segments=(int)Math.ceil(line.bow()*8);
        double reach=line.bow()+power*Math.min(.44,line.beam()*.36);
        for (int sign=-1;sign<=1;sign+=2) {
            Vec3 side=new Vec3(forward.z*sign,0,-forward.x*sign);
            Section previous=null;
            for (int i=0;i<=segments;i++) {
                double u=(double)i/segments;
                double beat=.5+.5*Math.sin(18*u-time*.25+sign*.8);
                double envelope=Math.min(1,.74+u*2)*Math.min(1,(1-u)*1.65);
                double width=line.beam()*Math.sin(u*1.73)+Math.min(1,line.beam())*
                        (power*.32*Math.min(1,u*7)+u*u*.88+.09*beat*u);
                Vec3 p=origin.add(forward.scale(reach-line.bow()*u)).add(side.scale(width));
                double radius=Math.min(.52,line.beam()*.39)*(.68+.46*beat+.32*u);
                float force=(float)(power*envelope*(.73+.29*beat));
                Section current=new Section(p,radius,force,boat.tickCount);
                if (previous!=null) pixels.stroke(previous,current,-1);
                previous=current;
            }
        }
    }
}
