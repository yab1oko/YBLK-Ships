package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.ShipRepair;
import static com.yab1oko.yblkships.drakkar.ShipRepair.FIRST;
import static com.yab1oko.yblkships.drakkar.ShipRepair.SECOND;
import static com.yab1oko.yblkships.drakkar.ShipRepair.END;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

public final class HammerPose {
    private HammerPose() {}
    private static boolean drawingHand;
    private record Stroke(int start,int ship,Vec3 point) {}
    private static final WeakHashMap<LivingEntity,Stroke> strokes=new WeakHashMap<>();

    static void begin(Player p,Entity ship) {
        Vec3 eye=p.getEyePosition();
        Vec3 contact=ShipRepair.aim(ship,eye,eye.add(p.getLookAngle().scale(6)));
        if(contact==null)contact=eye.add(p.getLookAngle().scale(2));
        strokes.put(p,new Stroke(p.tickCount,ship.getId(),ShipRepair.local(ship,contact)));
    }

    // A stationary player's body can trail their look direction by 50 degrees.
    // Turn the visible stance into the work during the wind-up, never the camera.
    static void tick(net.minecraft.client.multiplayer.ClientLevel level) {
        if(strokes.isEmpty())return;
        strokes.entrySet().removeIf(entry -> {
            LivingEntity p=entry.getKey();
            Stroke stroke=entry.getValue();
            int t=p.tickCount-stroke.start;
            if(p.level()!=level || !p.isAlive() || t<0 || t>=END)return true;
            if(p.isPassenger() || t>=SECOND)return false;
            Vec3 to=delta(p,1,stroke);
            if(to.lengthSqr()<1.e-6 || (p==Minecraft.getInstance().player
                    && to.normalize().dot(p.getLookAngle())<.90))return true;
            float yaw=to.horizontalDistanceSqr()<.01 ? p.getYRot()
                    : (float)Math.atan2(-to.x,to.z)*Mth.RAD_TO_DEG;
            p.yBodyRot=Mth.approachDegrees(p.yBodyRot,yaw,10);
            return false;
        });
    }

    private static Vec3 delta(LivingEntity p,float partial,Stroke stroke) {
        var ship=p.level().getEntity(stroke.ship);
        if(ship==null)return Vec3.ZERO;
        float angle=Mth.rotLerp(partial,ship.yRotO,ship.getYRot())*Mth.DEG_TO_RAD;
        return ship.getPosition(partial).add(stroke.point.yRot(-angle)).subtract(p.getEyePosition(partial));
    }

    private static float age(LivingEntity p,float partial) {
        Stroke stroke=strokes.get(p);
        if(stroke==null)return -1;
        float t=p.tickCount-stroke.start+partial;
        if(t<0 || t>=END || t<SECOND && p instanceof Player player && (!ShipRepair.equipped(player)
                || player==Minecraft.getInstance().player && delta(p,partial,stroke).normalize().dot(p.getLookAngle())<.90)) {
            strokes.remove(p);
            return -1;
        }
        return t;
    }

    static float ease(float t) {
        float v=Mth.clamp(t,0,1);
        return v*v*(3-2*v);
    }
    private static float weight(float t) { return ease(t/6)*ease((END-t)/7); }
    static float blow(float t) {
        float dt=t<FIRST+8?t-FIRST:t-SECOND;
        // Six ticks down, a short rebound, then let the wrist lift again.
        if(dt<0) {
            float swing=Mth.clamp(1+dt/6,0,1);
            return swing*swing*(2-swing);
        }
        return 1-.17F*ease(dt/2)-.83F*ease(dt/8);
    }

    /** Rotate around the striking face of the shipwright hammer model.
     * Project the moving deck contact into the hand camera, and derive the
     * wrist from the grip using exactly the same transform as the tool. */
    public static boolean render(AbstractClientPlayer p,float partial,InteractionHand hand,ItemStack held,
                                 PoseStack pose,MultiBufferSource buffers,int light) {
        if(hand!=InteractionHand.MAIN_HAND)return false;
        float t=age(p,partial);
        if(t<0)return false;
        int dir=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        float w=weight(t),hit=blow(t);
        var mc=Minecraft.getInstance();
        Vec3 ray=delta(p,partial,strokes.get(p));
        Vec3 sight=ray.yRot(p.getViewYRot(partial)*Mth.DEG_TO_RAD).xRot(p.getViewXRot(partial)*Mth.DEG_TO_RAD);
        float depth=Mth.clamp((float)ray.length()*.18F+.70F,.91F,1.30F);
        float x=(float)(-sight.x/Math.max(.4,sight.z))*depth;
        float y=(float)(sight.y/Math.max(.4,sight.z))*depth;
        float size=.68F;
        var rest=new Quaternionf().rotateY(-90*Mth.DEG_TO_RAD).rotateZ(25*Mth.DEG_TO_RAD);
        var work=new Quaternionf()
                .rotateZ(dir*(5+35*hit)*Mth.DEG_TO_RAD)
                .rotateY(-dir*(79-21*hit)*Mth.DEG_TO_RAD)
                .rotateX((16-19*hit)*Mth.DEG_TO_RAD);
        // Keep the broad face, not the peen, down for either dominant hand.
        if(dir<0)work.rotateY(Mth.PI);
        var rotation=new Quaternionf(rest).slerp(work,w);
        var face=new Vector3f(-.25F,.303125F,0);
        var tip=new Vector3f(face).mul(size).rotate(rest).add(dir*.630625F,-.32F,-.649375F);
        tip.lerp(new Vector3f(dir*.365F,.115F,-.91F)
                .lerp(new Vector3f(x,y,-depth),hit),w);
        float arc=Mth.sin(hit*Mth.PI)*w;
        tip.add(dir*.035F*arc,.095F*arc,-.044F*arc);
        // Handle centre at y=5.25. The palm stays pinned to it through recovery.
        var grip=new Vector3f(0,-.171875F,0).sub(face).mul(size).rotate(rotation).add(tip);
        if(!p.isInvisible() && mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer skin) {
            pose.pushPose();
            // Vanilla hides the arm for an idle held item. Bring the palm in along
            // the shaft before the swing, then withdraw it only after recovery.
            float approach=1-ease(t/4)*ease((END-t)/4);
            grip.add(new Vector3f(0,-.34F*approach,0).rotate(rotation));
            pose.translate(grip.x,grip.y,grip.z);
            pose.mulPose(Axis.ZP.rotationDegrees(dir*(32+19*hit)));
            pose.mulPose(Axis.XP.rotationDegrees(-53-10*hit));
            pose.translate(dir*.375,-.625,0);
            // renderRightHand/LeftHand call setupAnim, including our player pose hook.
            drawingHand=true;
            try {
                if(dir==1)skin.renderRightHand(pose,buffers,light,p);
                else skin.renderLeftHand(pose,buffers,light,p);
            } finally {
                drawingHand=false;
                pose.popPose();
            }
        }
        pose.pushPose();
        pose.translate(tip.x,tip.y,tip.z);
        pose.mulPose(rotation);
        pose.scale(size,size,size);
        pose.translate(-face.x,-face.y,0);
        mc.getItemRenderer().renderStatic(p,held,ItemDisplayContext.NONE,dir<0,pose,buffers,p.level(),
                light,OverlayTexture.NO_OVERLAY,p.getId());
        pose.popPose();
        return true;
    }

    static boolean hand(Player p,float partial,InteractionHand hand,PoseStack pose) {
        float t=age(p,partial);
        if(t<0 || hand!=InteractionHand.OFF_HAND)return false;
        // Stow the supply stack outside the work area before the downswing.
        float w=ease(t/4)*ease((END-t)/5);
        pose.translate((p.getMainArm()==HumanoidArm.RIGHT?-.19:.19)*w,-.53*w,.04*w);
        return true;
    }

    // Vanilla resets arm pivots and torso height in setupAnim, but leaves
    // head/body Z intact. Restore those two before the shared model is reused.
    private record Offset(float head,float body,float applied) {}
    private static final WeakHashMap<PlayerModel<?>,Offset> bends=new WeakHashMap<>();

    static boolean arms(PlayerModel<?> model,LivingEntity p,float partial) {
        var old=bends.remove(model);
        if(old!=null) {
            if(model.head.z==old.applied)model.head.z=old.head;
            if(model.body.z==old.applied)model.body.z=old.body;
            model.hat.z=model.head.z;
            model.jacket.z=model.body.z;
        }
        if(drawingHand) {
            var arm=p.getMainArm()==HumanoidArm.RIGHT?model.rightArm:model.leftArm;
            arm.xRot=arm.yRot=arm.zRot=0;
            (arm==model.rightArm?model.rightSleeve:model.leftSleeve).copyFrom(arm);
            return true;
        }
        float t=age(p,partial);
        if(t<0)return false;
        int dir=p.getMainArm()==HumanoidArm.RIGHT?1:-1;
        var hammer=dir==1?model.rightArm:model.leftArm;
        var spare=dir==1?model.leftArm:model.rightArm;
        float w=weight(t),hit=blow(t);
        Vec3 ray=delta(p,partial,strokes.get(p));
        float pitch=(float)Math.atan2(-ray.y,ray.horizontalDistance());
        float down=p.isPassenger()?0:ease((pitch-.12F)/.68F);
        float close=ease((pitch-.70F)/.54F);
        float bend=w*down*(.68F+.48F*hit);
        if(bend>0) {
            float z=-12*Mth.sin(bend);
            float drop=12*(1-Mth.cos(bend));
            bends.put(model,new Offset(model.head.z,model.body.z,z));
            model.head.z=model.body.z=z;
            model.body.y+=drop;
            model.head.y+=drop;
            model.head.xRot=Mth.lerp(w,model.head.xRot,pitch*.68F);
            model.body.xRot=Mth.lerp(w,model.body.xRot,0)+bend;
            hammer.y+=drop*.86F;
            spare.y+=drop*.86F;
            hammer.z+=z*.86F;
            spare.z+=z*.86F;
            model.hat.copyFrom(model.head);
            model.jacket.copyFrom(model.body);
        }
        // Lift outside the cheek. Bring the shoulder in only on the downswing.
        float start=-2.34F+1.36F*down;
        float finish=-1.52F+Mth.clamp(pitch,-.55F,1.35F)+down*(.56F+.17F*close);
        hammer.xRot=Mth.lerp(w,hammer.xRot,Mth.lerp(hit,start,finish));
        hammer.yRot=Mth.lerp(w,hammer.yRot,dir*(.28F-.57F*hit));
        hammer.zRot=Mth.lerp(w,hammer.zRot,dir*(.25F-.54F*hit));
        spare.xRot=Mth.lerp(w,spare.xRot,.15F+.60F*down);
        spare.zRot=Mth.lerp(w,spare.zRot,-dir*.26F);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        return true;
    }
}
