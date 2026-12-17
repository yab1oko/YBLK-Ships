package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.CrewPost;
import java.util.WeakHashMap;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;

/** Blend a surface stroke into humanoid NPCs that float without a vanilla
 * swimming pose. Never alter navigation, hit boxes or a rider's deck pose. */
public final class SwimPose {
    private SwimPose() {}
    private record Phase(float tick,float weight) {}
    private static final WeakHashMap<Mob,Phase> states=new WeakHashMap<>();

    public static boolean apply(Mob mob,EntityModel<?> model,float partial,PoseStack pose) {
        if(!(model instanceof PlayerModel<?> m) || !CrewPost.standing(mob))return false;
        if(!mob.isAlive() || mob.isPassenger() || mob.isSleeping() || mob.isVisuallySwimming()) {
            states.remove(mob);
            return false;
        }
        boolean afloat=mob.isInWater() && !mob.onGround();
        float t=mob.tickCount+partial;
        Phase prev=states.get(mob);
        if(!afloat && prev==null)return false;
        float w=prev==null?.04F:Mth.approach(prev.weight,afloat?1:0,Mth.clamp(t-prev.tick,0,4)/7);
        if(w<=0) {states.remove(mob);return false;}
        states.put(mob,new Phase(t,w));
        float a=t*.245F+mob.getId();
        float reach=Mth.cos(a),sweep=Mth.sin(a);
        float tilt=(1.15F+.055F*reach)*w;
        pose.translate(0,.68F+(.54F-.038F*reach)*w,0);
        pose.mulPose(Axis.XP.rotation(tilt));
        pose.translate(0,-.68F,0);
        m.head.xRot=Mth.lerp(w,m.head.xRot,-.96F+.08F*reach);
        m.head.yRot*=1-.7F*w;
        m.body.xRot*=1-w;
        m.leftArm.xRot=Mth.lerp(w,m.leftArm.xRot,-2.14F-.83F*reach);
        m.rightArm.xRot=m.leftArm.xRot;
        m.rightArm.zRot=Mth.lerp(w,m.rightArm.zRot,-.83F+.73F*sweep);
        m.leftArm.zRot=-m.rightArm.zRot;
        m.rightArm.yRot=Mth.lerp(w,m.rightArm.yRot,-.44F+.38F*sweep);
        m.leftArm.yRot=-m.rightArm.yRot;
        m.rightLeg.xRot=Mth.lerp(w,m.rightLeg.xRot,.30F*Mth.sin(a*2));
        m.leftLeg.xRot=-m.rightLeg.xRot;
        m.hat.copyFrom(m.head);m.jacket.copyFrom(m.body);
        m.rightSleeve.copyFrom(m.rightArm);m.leftSleeve.copyFrom(m.leftArm);
        m.rightPants.copyFrom(m.rightLeg);m.leftPants.copyFrom(m.leftLeg);
        return true;
    }
}
