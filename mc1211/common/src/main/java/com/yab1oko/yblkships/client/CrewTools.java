package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.drakkar.DamageControl;
import com.yab1oko.yblkships.drakkar.ShipRepair;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import java.util.ArrayList;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Render-only tools. A carpenter never gives up their actual weapon or shield. */
public final class CrewTools {
    private CrewTools() {}
    private record Saved(ModelPart part,PartPose pose,boolean visible) {}
    private static final WeakHashMap<LivingEntity,ArrayList<Saved>> workers=new WeakHashMap<>();
    private static final float PALM=.625F, SIZE=.96F;
    private static final Vector3f GRIP=new Vector3f(0,-.171875F,0);
    // Flat face of the item, in model coordinates relative to the grip.
    private static final Vector3f HEAD=new Vector3f(-.25F,.303125F,0).sub(GRIP).mul(SIZE);

    public static boolean active(LivingEntity e) { return workers.containsKey(e); }

    public static void restore(LivingEntity e) {
        var parts=workers.remove(e);
        if(parts!=null)for(var state:parts) {
            state.part.loadPose(state.pose);
            state.part.visible=state.visible;
        }
    }

    private static void save(ArrayList<Saved> saved,ModelPart... parts) {
        for(var part:parts)saved.add(new Saved(part,part.storePose(),part.visible));
    }

    private static Vector3f target(Mob mob,WoodenShip ship,Vec3 local,float partial,float scale) {
        float boat=Mth.rotLerp(partial,ship.yRotO,ship.getYRot())*Mth.DEG_TO_RAD;
        float body=Mth.rotLerp(partial,mob.yBodyRotO,mob.yBodyRot)*Mth.DEG_TO_RAD;
        Vec3 p=ship.getPosition(partial).add(local.yRot(-boat)).subtract(mob.getPosition(partial)).yRot(body);
        return new Vector3f((float)p.x/scale,1.501F-(float)p.y/scale,(float)-p.z/scale);
    }

    private static void angle(ModelPart arm,Quaternionf rotation) {
        Vector3f e=rotation.getEulerAnglesZYX(new Vector3f());
        arm.xRot=e.x;arm.yRot=e.y;arm.zRot=e.z;
    }

    public static void pose(Mob mob,EntityModel<?> model,float partial,PoseStack pose,
                            MultiBufferSource buffers,int light) {
        if(!(mob.getVehicle() instanceof WoodenShip ship) || !mob.isAlive() || mob.isInvisible())return;
        var job=DamageControl.assignment(ship,mob);
        if(job==null || !job.contains("Fit") || !job.contains("TargetX") || !job.contains("Plank"))return;
        float elapsed=DamageControl.elapsed(ship,job,partial);
        float walk=job.getInt("Walk");
        if(elapsed<walk-5)return;
        var id=ResourceLocation.tryParse(job.getString("Plank"));
        if(id==null)return;
        var hammer=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.tryParse("yblk_ships:shipwright_hammer")));
        var board=new ItemStack(BuiltInRegistries.ITEM.get(id));
        if(board.isEmpty() || hammer.isEmpty())return;
        ModelPart head,body,right,left;
        var saved=new ArrayList<Saved>();
        if(model instanceof PlayerModel<?> m) {
            head=m.head;body=m.body;right=m.rightArm;left=m.leftArm;
            save(saved,m.hat,m.jacket,m.rightSleeve,m.leftSleeve);
        } else if(model instanceof IllagerModel<?> m) {
            var root=m.root();
            head=root.getChild("head");body=root.getChild("body");
            right=root.getChild("right_arm");left=root.getChild("left_arm");
            var folded=root.getChild("arms");
            save(saved,folded);
            folded.visible=false;
        } else return;
        save(saved,head,body,right,left);
        workers.put(mob,saved);
        right.visible=left.visible=true;
        float t=DamageControl.stroke(ship,job,partial);
        // Fit advances by one cycle immediately after a board on a multi-board leak.
        if(t<0 && elapsed>=walk+ShipRepair.SECOND-1)t+=ShipRepair.END;
        float ready=HammerPose.ease((elapsed-walk+5)/9);
        if(job.getBoolean("Done"))ready*=HammerPose.ease((ShipRepair.END-t)/7);
        float hit=HammerPose.blow(t)*ready;
        float scale=pose.last().pose().getScale(new Vector3f()).y;
        Vector3f aim=target(mob,ship,DamageControl.target(job),partial,Math.max(scale,.01F));
        float low=HammerPose.ease((aim.y-.57F)/.91F);
        boolean rail=job.getInt("Hole")>=0;
        float lean=ready*low*(rail ? .35F+.70F*hit : .43F+.84F*hit);
        float drop=.75F*(1-Mth.cos(lean));
        float forward=-.75F*Mth.sin(lean);
        // Deep side holes require a crouch as well as a bend at the hips.
        float duck=Math.max(0,aim.y-1.49F)*hit;
        float height=.125F+drop+duck;
        Vector3f shoulder=new Vector3f(-.3125F,height,forward);
        Vector3f ray=new Vector3f(aim).sub(shoulder);
        float reach=ray.length();
        if(reach>PALM+HEAD.length() && hit>0) {
            float extra=(reach-PALM-HEAD.length())*hit;
            Vector3f shift=new Vector3f(ray).mul(extra/reach);
            shoulder.add(shift);
            ray.sub(shift);
        }
        body.xRot=lean;body.yRot=0;body.y=(drop+duck)*16;body.z=forward*16;
        head.y=body.y;head.z=body.z;head.yRot*=1-ready;
        head.xRot=Mth.lerp(ready,head.xRot,.30F+.63F*low);
        right.setPos(shoulder.x*16,shoulder.y*16,shoulder.z*16);
        left.setPos(5,height*16,forward*16);
        // Brace the spare board on the inboard side of the rail.
        left.xRot=Mth.lerp(ready,left.xRot,rail ? .42F+1.00F*hit : -.70F+low*1.10F);
        left.yRot=0;left.zRot=-.35F*ready;

        // Two rigid links, shoulder to palm and grip to striking face. Bend
        // outwards so the backswing clears the face and the supply hand.
        float distance=Math.max(ray.length(),.001F);
        Vector3f axis=new Vector3f(ray).div(distance);
        float projection=Mth.clamp((distance*distance+PALM*PALM-HEAD.lengthSquared())/(2*distance),-PALM,PALM);
        Vector3f elbow=new Vector3f(-.57F,.35F,rail ? -1 : 1);
        elbow.fma(-elbow.dot(axis),axis);
        if(elbow.lengthSquared()<.0001F)elbow.set(-1,0,0);
        Vector3f contact=new Vector3f(axis).mul(projection)
                .fma((float)Math.sqrt(Math.max(0,PALM*PALM-projection*projection)),elbow.normalize());
        Quaternionf strike=new Quaternionf().rotationTo(new Vector3f(0,PALM,0),contact);
        Quaternionf lift=new Quaternionf().rotateZ(.30F).rotateY(.31F).rotateX(-1.85F+.79F*low);
        Quaternionf arm=new Quaternionf().rotateX(-.37F).slerp(lift,ready).slerp(strike,hit);
        angle(right,arm);
        Vector3f palm=new Vector3f(0,PALM,0).rotate(arm).add(shoulder);
        Quaternionf tool=new Quaternionf().rotateX(-Mth.HALF_PI).rotateY(Mth.HALF_PI);
        Quaternionf finish=new Quaternionf().rotationTo(new Vector3f(HEAD).rotate(tool),
                new Vector3f(ray).sub(contact)).mul(tool);
        tool.premul(arm).slerp(finish,hit);
        if(model instanceof PlayerModel<?> m) {
            m.hat.copyFrom(head);m.jacket.copyFrom(body);
            m.rightSleeve.copyFrom(right);m.leftSleeve.copyFrom(left);
        }
        var renderer=Minecraft.getInstance().getItemRenderer();
        pose.pushPose();
        pose.translate(palm.x,palm.y,palm.z);
        pose.mulPose(tool);
        pose.scale(SIZE,SIZE,SIZE);
        pose.translate(-GRIP.x,-GRIP.y,-GRIP.z);
        renderer.renderStatic(mob,hammer,ItemDisplayContext.NONE,false,pose,buffers,mob.level(),light,
                OverlayTexture.NO_OVERLAY,mob.getId());
        pose.popPose();
        pose.pushPose();
        left.translateAndRotate(pose);
        pose.translate(.08F,.64F,-.14F);
        pose.scale(.39F,.39F,.39F);
        renderer.renderStatic(mob,board,ItemDisplayContext.NONE,true,pose,buffers,mob.level(),light,
                OverlayTexture.NO_OVERLAY,mob.getId());
        pose.popPose();
    }
}
