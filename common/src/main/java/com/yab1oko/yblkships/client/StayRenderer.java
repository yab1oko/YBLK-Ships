package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.*;
import com.yab1oko.yblkships.physics.DimensionWind;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.phys.Vec3;

public final class StayRenderer {
    private static final net.minecraft.client.model.geom.ModelPart BELL =
        net.minecraft.client.renderer.blockentity.BellRenderer.createBodyLayer().bakeRoot().getChild("bell_body");
    private static final java.util.Map<Entity, Swing> motion = new java.util.WeakHashMap<>();

    private static final class Swing {
        int tick = -1;
        double vx, vz;
        float old, angle, velocity;

        float sample(Entity ship, float yaw, float wind, float partial) {
            if (tick != ship.tickCount) {
                double x = ship.getX()-ship.xo, z = ship.getZ()-ship.zo;
                if (tick != ship.tickCount-1) { vx=x; vz=z; velocity=angle=0; }
                double accel = (x-vx)*Mth.cos(yaw*Mth.DEG_TO_RAD) + (z-vz)*Mth.sin(yaw*Mth.DEG_TO_RAD);
                vx=x;
                vz=z;
                tick=ship.tickCount;
                float target = Mth.clamp(wind*4+Mth.wrapDegrees(ship.getYRot()-ship.yRotO)*1.5F
                    + Mth.sin(tick*.095F)*1.5F - (float)accel*95,-13,13);
                old=angle;
                velocity = .82F*velocity + .11F*(target-angle);
                angle = Mth.clamp(angle+velocity,-14,14);
            }
            return Mth.lerp(partial,old,angle);
        }
    }

    private static int preview = -1, vessel = -1;
    static boolean bellTarget;
    private static boolean down;
    public static void tick(Minecraft mc, Consumer<ChartCourse> send) {
        LanternLight.tick(mc);
        if (mc.screen==null && ShipSettings.KEY.consumeClick()) mc.setScreen(new ShipSettings());
        preview = vessel = -1;
        bellTarget = false;
        var player = mc.player;
        if (player == null || mc.screen != null) return;
        boolean pressed = mc.options.keyUse.isDown();
        boolean click = pressed && !down;
        down = pressed;
        var held = player.getMainHandItem();
        if (!(held.isEmpty() || held.is(Items.LANTERN) || held.is(Items.SOUL_LANTERN) || held.is(Items.BELL))) return;
        for (Entity e : mc.level.getEntities(player,player.getBoundingBox().inflate(10),Rigging::ready)) {
            int id = Rigging.target(player,e);
            if (id < 0) continue;
            bellTarget = id == Rigging.BELL;
            vessel = e.getId();
            preview = held.isEmpty() ? -1 : id;
            boolean queued = mc.options.keyUse.consumeClick();
            if (queued || click) {
                mc.options.keyUse.setDown(false);
                send.accept(new ChartCourse(vessel,null,ChartCourse.Action.RIG,id,"",0));
            }
            return;
        }
    }

    static <T extends Entity & ShipHardware.Owner> void draw(T e,float yaw,float partial,PoseStack pose,MultiBufferSource buffers,int light) {
        if (Gunnery.scoped(e)) return;
        boolean raider = e instanceof Brig brig && brig.raider() && brig.assembly().ready();
        if (!raider && !Rigging.ready(e)) return;
        var h = e.hardware();
        var data = h.equipment();
        int ghost = vessel == e.getId() ? preview : -1;
        boolean far = ShipVertices.distant(e);
        if (far && data.isEmpty()) return;
        var mc = Minecraft.getInstance();
        float age = e.tickCount + partial;
        var wind = DimensionWind.sample(e.level(),e.blockPosition());
        float cross = Mth.sin((wind.yaw()-yaw)*Mth.DEG_TO_RAD)*wind.speed();
        float roll = far ? 0 : motion.computeIfAbsent(e, ignored -> new Swing()).sample(e,yaw,cross,partial);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        if (e instanceof net.minecraft.world.entity.vehicle.Boat boat) SeaMotion.apply(boat,partial,pose);
        if (!far && (e instanceof Brig || e instanceof Coaster)) {
            Vec3 center = e instanceof Brig ? new Vec3(-1.06,1.284,3.22) : new Vec3(-1.64,1.924,.4);
            Vec3 last = center;
            for (int i=0; i<=28; i++) {
                double angle = i*Math.PI/5, radius = .084+i*.007;
                Vec3 end = center.add(Math.cos(angle)*radius,0,Math.sin(angle)*radius*1.22);
                if (i>0) HempLine.drawCurve(pose,buffers,last,end,.031,0,light,light,null,ShipWood.of(e));
                last = end;
            }
            HempLine.drawCurve(pose,buffers,last,last.add(.29,0,-.08),.031,0,light,light,null,ShipWood.of(e));
        }
        if (data.contains("Bell") || ghost == Rigging.BELL) {
            Vec3 bell = Rigging.bell(e, h);
            boolean small=e instanceof Drakkar;
            Vec3 hook = bell.add(0,small ? .22 : .38,0);
            Vec3 foot = small ? new Vec3(bell.x, .69, bell.z) : h.cleats().get(0);
            Vec3 post = new Vec3(small ? -.78 : foot.x,hook.y,foot.z);
            HempLine.drawCurve(pose,buffers,new Vec3(post.x, foot.y-.04, post.z),post,small ? .035 : .055,0,light,light,null,ShipWood.of(e));
            HempLine.drawCurve(pose,buffers,post,hook.add(-Math.signum(bell.x)*(small ? .12 : .23),0,0),small ? .035 : .055,0,light,light,null,ShipWood.of(e));
            pose.pushPose();
            HempLine.drawCurve(pose,buffers,post.add(0,-.32,0),post.lerp(hook,.78),.035,0,light,light,null,ShipWood.of(e));
            HempLine.drawCurve(pose,buffers,hook,hook.add(0,-.26,0),.04,0,light,light,null,ShipWood.of(e));
            pose.translate(hook.x,hook.y,hook.z);
            float elapsed = e.level().getGameTime()-data.getLong("Ring")+partial;
            if (elapsed>=0 && elapsed<40 && data.contains("Ring"))
                pose.mulPose(Axis.XP.rotationDegrees(30*Mth.sin(elapsed*.65F)*(1-elapsed/40)));
            float size=small ? .68F : 1.15F;
            pose.scale(size,size,size);
            pose.translate(-.5,-.81,-.5);
            BELL.render(pose,net.minecraft.client.renderer.blockentity.BellRenderer.BELL_RESOURCE_LOCATION
                .buffer(buffers,net.minecraft.client.renderer.RenderType::entitySolid),light,OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }

        int segments = far ? 3 : ViewOptions.rigging ? 10 : 4;
        var rope = ShipWood.of(e);
        Vec3[] curve = new Vec3[segments+1];
        for (int i=0;i<h.cleats().size();i++) {
            // The raider carries one pair of stays per mast, at the two inner cleat stations.
            if (raider && (i % 4 == 0 || i % 4 == 3)) continue;
            Vec3 foot=h.cleats().get(i), head=Rigging.head(e,foot,partial);
            int count=0;
            if (!data.isEmpty()) for (int j=5;j<=25;j++) if(data.contains("Lamp"+(i*32+j))) count++;
            if (far && count==0) continue;
            float set = e instanceof Brig b ? b.sailDeployment(partial) : e instanceof Drakkar d ? d.sailDeployment(partial)
                : e instanceof Coaster coaster ? coaster.sailDeployment(partial) : 1;
            double sag=.10+.06*(1-set)+Math.min(.14,count*.045);
            double sway=0;
            if (!far && ViewOptions.rigging) {
                double phase=age*.087 + i*.79 + e.getId();
                double slack=(1-.48*set)/(1+.18*count);
                double gust=Math.sin(phase)+.32*Math.sin(phase*2.43);
                sway=roll*.008 + slack*(.048+.036*Math.abs(cross))*gust;
                sag+=slack*.028*Math.cos(phase*.83);
            }
            for (int j=0;j<=segments;j++) curve[j]=Rigging.point(foot,head,j/(double)segments,sag,sway);
            HempLine.drawCurve(pose,buffers,foot,head,.019,0,light,light,curve,rope);
            if (count==0 && ghost<0) continue;
            for (int j=5;j<=25;j++) {
                int id=i*32+j;
                int type=data.getInt("Lamp"+id);
                if (type==0 && id!=ghost) continue;
                boolean soul = type==0 ? mc.player.getMainHandItem().is(Items.SOUL_LANTERN) : Math.abs(type)==2;
                var state=(soul ? Blocks.SOUL_LANTERN : Blocks.LANTERN).defaultBlockState().setValue(LanternBlock.HANGING,true);
                Vec3 v=Rigging.point(foot,head,j/32.,sag,sway);
                pose.pushPose();
                pose.translate(v.x,v.y,v.z);
                if (!far && ViewOptions.lanterns) pose.mulPose(Axis.ZP.rotationDegrees(roll+2*Mth.sin(age*.14F+j)));
                pose.scale(.8F,.8F,.8F);
                if (type==0) {
                    pose.translate(0,-.5,0);
                    ShipyardHammer.ghost(mc.getBlockRenderer().getBlockModel(state).getQuads(state,null,net.minecraft.util.RandomSource.create(42)),pose,buffers);
                } else {
                    pose.translate(-.5,-1,-.5);
                    mc.getBlockRenderer().renderSingleBlock(state,pose,buffers,15728880,OverlayTexture.NO_OVERLAY);
                }
                pose.popPose();
            }
        }
        pose.popPose();
    }
}
