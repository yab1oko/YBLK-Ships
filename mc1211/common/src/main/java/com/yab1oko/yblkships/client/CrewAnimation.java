package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.DamageControl;
import com.yab1oko.yblkships.drakkar.CrewPost;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import net.minecraft.world.entity.HumanoidArm;
import java.util.WeakHashMap;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.IllagerModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractIllager;

/** Apply the deck stance after the model sets up its vanilla or custom animation,
 * before the renderer copies it to clothing, equipment and held-item layers. */
public final class CrewAnimation {
    private static final WeakHashMap<Mob, Integer> landing = new WeakHashMap<>();

    private static final WeakHashMap<Mob,Integer> overboard=new WeakHashMap<>();
    private CrewAnimation() {}

    static void jump(Mob mob, WoodenShip ship) {
        landing.put(mob, mob.tickCount + CrewPost.timeToLand(ship, mob));
    }

    public static void apply(Mob mob, EntityModel<?> model, float partial) {
        WoodenShip ship = mob.getVehicle() instanceof WoodenShip b ? b : null;
        if(ship==null && overboard.containsKey(mob)) {
            float t=mob.tickCount-overboard.get(mob)+partial;
            if(t>18 || mob.isInWater() || mob.onGround() || mob.isPassenger())overboard.remove(mob);
            else if(model instanceof PlayerModel<?> sailor) {
                float lift=Mth.sin(Mth.clamp(t/16,0,1)*Mth.PI);
                sailor.rightArm.zRot=.14F+lift*1.12F;
                sailor.leftArm.zRot=-.14F-lift*1.12F;
                sailor.rightLeg.xRot=-lift*.72F;
                sailor.leftLeg.xRot=lift*.43F;
                sailor.leftSleeve.copyFrom(sailor.leftArm);sailor.rightSleeve.copyFrom(sailor.rightArm);
                sailor.leftPants.copyFrom(sailor.leftLeg);sailor.rightPants.copyFrom(sailor.rightLeg);
                return;
            }
        }
        if (ship == null && !landing.containsKey(mob)) return;
        if (!CrewFacing.sailor(mob)) return;
        var job=ship==null?null:DamageControl.assignment(ship,mob);
        if(job!=null) {
            if(DamageControl.leaving(ship))overboard.put(mob,mob.tickCount);
            float tick=DamageControl.elapsed(ship,job,partial);
            float run=job.getInt("Walk");
            float step=Mth.sin(tick*.65F)*.73F*Mth.clamp(Math.min(tick,run-tick)/3F,0,1);
            if(model instanceof PlayerModel<?> hand) {
                hand.rightLeg.xRot=step;hand.leftLeg.xRot=-step;
                hand.leftArm.xRot=step*.64F;
                hand.rightArm.xRot=-step*.64F;
                hand.hat.copyFrom(hand.head);hand.jacket.copyFrom(hand.body);
                hand.leftSleeve.copyFrom(hand.leftArm);hand.rightSleeve.copyFrom(hand.rightArm);
                hand.leftPants.copyFrom(hand.leftLeg);hand.rightPants.copyFrom(hand.rightLeg);
            } else if(model instanceof IllagerModel<?> guard) {
                guard.root().getChild("right_leg").xRot=step;
                guard.root().getChild("left_leg").xRot=-step;
            }
            return;
        }
        if (ship instanceof Brig && model instanceof IllagerModel<?> guard && mob instanceof AbstractIllager) {
            // Vanilla bends both knees as if riding a horse. Retain the active
            // arm and item animation, with feet planted on the deck instead.
            var root = guard.root();
            plant(root.getChild("right_leg"), .09F);
            plant(root.getChild("left_leg"), -.09F);
            return;
        }
        if (!(model instanceof PlayerModel<?> sailor)) return;
        float t = ship != null && CrewPost.crossing(ship, mob) ? CrewPost.progress(ship, mob, partial) : -1;
        float brace;
        if (ship == null) {
            float elapsed = mob.tickCount - 1 + partial - landing.get(mob);
            if (elapsed > 6) landing.remove(mob);
            if (elapsed < 0 || elapsed > 6) return;
            brace = Mth.sin(elapsed * Mth.PI / 6);
        } else {
            float step = t < 0 && CrewPost.crossing(ship, mob) ? CrewPost.approachStep(ship,mob,partial) : 0;
            if (t < -.15F && step == 0) return;
            sailor.rightLeg.xRot += step * .69F;
            sailor.leftLeg.xRot -= step * .69F;
            if (sailor.attackTime == 0 && !mob.isUsingItem()) {
                sailor.rightArm.xRot -= step * .44F;
                sailor.leftArm.xRot += step * .44F;
            }
            brace = t < 0 ? Mth.sin(Mth.clamp(1 + t / .15F, 0, 1) * Mth.PI) : 0;
            if (t >= 0 && t <= 1) {
                float air = Mth.sin(t * Mth.PI);
                float swing = Mth.cos(t * Mth.PI);
                sailor.rightLeg.xRot = air * (-.68F + .78F * swing);
                sailor.leftLeg.xRot = air * (.31F + .70F * swing);
                sailor.body.xRot = air * (.10F + .21F * swing);
            }
            // The off hand grips the line through the fast part of the swing.
            float grip = BoardingLine.grip(t);
            if (grip > 0) {
                boolean left = mob.getMainArm() == HumanoidArm.RIGHT;
                ModelPart hand = left ? sailor.leftArm : sailor.rightArm;
                ModelPart free = left ? sailor.rightArm : sailor.leftArm;
                hand.xRot = Mth.lerp(grip, hand.xRot, BoardingLine.ANGLE);
                hand.yRot *= 1 - grip;
                hand.zRot *= 1 - grip;
                if (sailor.attackTime == 0 && !mob.isUsingItem()) {
                    free.xRot = Mth.lerp(grip, free.xRot, .48F * Mth.cos(Mth.PI * t));
                    free.zRot = Mth.lerp(grip, free.zRot, left ? .55F : -.55F);
                }
            }
        }
        if (brace > 0) {
            // Minecraft limbs have no knee joint. Let the shoulders dip while
            // the legs stay on the deck and the normal attack swing continues.
            sailor.body.xRot += .21F * brace;
            sailor.body.y += brace;
            sailor.head.y += 1.15F * brace;
            sailor.leftArm.y += brace;
            sailor.rightArm.y += brace;
            sailor.leftArm.xRot += .13F * brace;
            sailor.rightArm.xRot += .13F * brace;
        }
        sailor.hat.copyFrom(sailor.head);
        sailor.jacket.copyFrom(sailor.body);
        sailor.leftPants.copyFrom(sailor.leftLeg);
        sailor.rightPants.copyFrom(sailor.rightLeg);
        sailor.leftSleeve.copyFrom(sailor.leftArm);
        sailor.rightSleeve.copyFrom(sailor.rightArm);
    }

    private static void plant(ModelPart foot, float yaw) {
        foot.xRot = foot.zRot = 0;
        foot.yRot = yaw;
    }
}