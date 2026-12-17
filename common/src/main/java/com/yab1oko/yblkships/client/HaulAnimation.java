package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.WeakHashMap;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class HaulAnimation {
    private record Pull(int start, boolean right, int station) {}
    private static final WeakHashMap<LivingEntity, Pull> pulls = new WeakHashMap<>();

    private HaulAnimation() {}

    public static void begin(int id, boolean main, int station) {
        var level = Minecraft.getInstance().level;
        if (level != null && level.getEntity(id) instanceof Player actor) {
            if(level.getEntity(station) instanceof com.yab1oko.yblkships.drakkar.HullEquipment) {
                HammerPose.begin(actor,level.getEntity(station));
                return;
            }
            pulls.put(actor, new Pull(actor.tickCount, (actor.getMainArm() == HumanoidArm.RIGHT) == main, station));
        }
    }

    static void line(Entity ship, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (pulls.isEmpty()) return;
        for (var entry : pulls.entrySet()) {
            LivingEntity actor = entry.getKey();
            Pull pull = entry.getValue();
            if (actor == null || actor.level() != ship.level()) continue;
            float t = actor.tickCount - pull.start() + partial;
            if (t < 0 || t >= 36 || !(ship.level().getEntity(pull.station()) instanceof CabinEntrance station)
                || !station.belongsTo(ship) || actor.distanceToSqr(station) > 36) continue;
            var client = net.minecraft.client.Minecraft.getInstance();
            if (actor == client.player && client.options.getCameraType().isFirstPerson()) continue;
            Vec3 origin = RowingAnimation.renderPosition(ship, partial);
            Vec3 lead = RowingAnimation.renderPosition(station, partial).subtract(origin).add(0, 0.36, 0);
            float yaw = Mth.rotLerp(partial, actor.yBodyRotO, actor.yBodyRot);
            Vec3 forward = Vec3.directionFromRotation(0, yaw);
            Vec3 shoulder = RowingAnimation.renderPosition(actor, partial).subtract(origin).add(0, actor.getEyeHeight() - 0.24, 0);
            float reach = weight(t);
            Vec3 grip = shoulder.add(forward.scale(.49 + .05 * Math.sin(t * .26)))
                .add(0, -.09 + .12 * height(actor, t, true), 0);
            Vec3 top = lead.lerp(grip.add(0, 0.32, 0), reach);
            Vec3 tail = lead.lerp(grip.add(0, -0.49, 0), reach);
            HempLine.drawCurve(pose, buffers, lead, top, 0.023, 0.08 * reach, light, light,null,ShipWood.of(ship));
            HempLine.drawCurve(pose, buffers, top, tail, 0.023, 0, light, light,null,ShipWood.of(ship));
        }
    }

    private static float age(LivingEntity actor, float partial) {
        Pull pull = pulls.get(actor);
        if (pull == null) return -1;
        float t = actor.tickCount - pull.start() + partial;
        if (t >= 36 || t < 0) {
            pulls.remove(actor);
            return -1;
        }
        return t;
    }

    private static float weight(float t) {
        return Mth.clamp(Math.min(t, 36 - t) / 4, 0, 1);
    }

    private static float height(LivingEntity actor, float t, boolean right) {
        return Mth.cos(t * Mth.PI / 12) * (right == pulls.get(actor).right() ? 1 : -1);
    }

    static boolean arms(PlayerModel<?> model, LivingEntity actor, float partial) {
        if(HammerPose.arms(model,actor,partial))return true;
        float t = age(actor, partial);
        if (t < 0) return false;
        arm(model.rightArm, weight(t), height(actor, t, true), -1);
        arm(model.leftArm, weight(t), height(actor, t, false), 1);
        model.rightSleeve.copyFrom(model.rightArm);
        model.leftSleeve.copyFrom(model.leftArm);
        return true;
    }

    private static void arm(ModelPart arm, float w, float y, int sign) {
        arm.xRot = Mth.lerp(w, arm.xRot, -1.45F - y * 0.69F);
        arm.yRot = Mth.lerp(w, arm.yRot, sign * 0.34F);
        arm.zRot = Mth.lerp(w, arm.zRot, sign * 0.07F);
    }

    public static void hand(Player actor, float partial, InteractionHand hand, PoseStack pose) {
        if(HammerPose.hand(actor,partial,hand,pose))return;
        float t = age(actor, partial);
        if (t < 0) return;
        boolean right = (actor.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
        float w = weight(t);
        float y = height(actor, t, right);
        pose.translate((right ? -0.25 : 0.25) * w, (0.16 + y * 0.23) * w, -(0.12 + 0.09 * y) * w);
        pose.mulPose(Axis.XP.rotationDegrees(14 * y * w));
    }
}
