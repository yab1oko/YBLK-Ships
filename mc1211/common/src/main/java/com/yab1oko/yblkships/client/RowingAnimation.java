package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.physics.RowingSeat;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class RowingAnimation {
    private RowingAnimation() {
    }

    public static void oar(ModelPart part, int side, float phase, Entity hull, Entity pilot, float partial, float modelHeight) {
        part.resetPose();
        if (Float.isFinite(phase) && pilot instanceof AbstractClientPlayer player) {
            int sign = side == 0 ? 1 : -1;
            boolean slim = player.getSkin().model()==net.minecraft.client.resources.PlayerSkin.Model.SLIM;
            Vector3f palm = new Vector3f(-sign * (slim ? 0.5F : 1.0F), 8.5F, 0.0F).rotateX(pitch(phase)).rotateY(yaw(phase, sign)).rotateZ(roll(phase, sign));
            palm.add(-5 * sign, slim ? 2.5F : 2.0F, 0.0F);
            double scale = 0.05859375;
            float bodyYaw = Mth.rotLerp(partial, player.yBodyRotO, player.yBodyRot) * (float) (Math.PI / 180.0);
            Vec3 hand = new Vec3(palm.x * scale, (24.016 - palm.y) * scale, -palm.z * scale)
                .yRot(-bodyYaw)
                .add(renderPosition(player, partial))
                .subtract(renderPosition(hull, partial))
                .yRot(Mth.lerp(partial, hull.yRotO, hull.getYRot()) * (float) (Math.PI / 180.0));
            float x = (float)(hand.x * 16.0);
            float y = (float)((modelHeight - hand.y) * 16.0);
            float z = (float)(-hand.z * 16.0);
            Vector3f axis = new Vector3f(part.x - x, part.y - y, part.z - z).normalize().mul(sign);
            part.yRot = (float)Math.asin(Mth.clamp(-axis.z, -1.0F, 1.0F));
            part.zRot = (float)Math.atan2(axis.y, axis.x);
            part.x = x + 8.625F * sign * axis.x;
            part.y = y + 8.625F * sign * axis.y;
            part.z = z + 8.625F * sign * axis.z;
        }
    }

    // Rotate the shaft about its lock and match its inboard length to the animated palm.
    static boolean grip(com.mojang.blaze3d.vertex.PoseStack pose, Entity boat, Entity rider, float tick,
                        float yaw, float unit, float lift, int hand, float phase, Vector3f lock, Vector3f end) {
        if (!(rider instanceof AbstractClientPlayer player) || !Float.isFinite(phase)) return false;
        int sign = hand == 0 ? 1 : -1;
        boolean slim = player.getSkin().model()==net.minecraft.client.resources.PlayerSkin.Model.SLIM;
        Vector3f palm = new Vector3f(-sign * (slim ? .5F : 1F), 8.5F, 0)
            .rotateX(pitch(phase)).rotateY(yaw(phase, sign)).rotateZ(roll(phase, sign));
        palm.add(-5 * sign, slim ? 2.5F : 2F, 0);
        float body = Mth.rotLerp(tick, player.yBodyRotO, player.yBodyRot);
        Vec3 point = new Vec3(palm.x, 24.016 - palm.y, -palm.z).scale(.05859375)
            .yRot(-body * Mth.DEG_TO_RAD).add(renderPosition(player, tick))
            .subtract(renderPosition(boat, tick)).add(0, -lift, 0).yRot(yaw * Mth.DEG_TO_RAD).scale(1 / unit);
        Vector3f target = new Vector3f((float)point.x, (float)point.y, (float)point.z).sub(lock);
        Vector3f source = end.sub(lock);
        if (target.lengthSquared() < .01F) return false;
        // The hand and blade lie on opposite sides of the lock. Limit the pull
        // by blade depth, using the actual outboard length of each model.
        float blade = boat instanceof com.yab1oko.yblkships.rowboat.YblkRowboat ? 17.57F : 23.84F;
        float reach = source.length() / blade;
        float water = boat instanceof com.yab1oko.yblkships.rowboat.YblkRowboat ? .24F
            : boat instanceof com.yab1oko.yblkships.drakkar.FishingLaunch ? .57F : .65F;
        float depth = .06F - .34F * Mth.sin(phase);
        if (!(boat instanceof com.yab1oko.yblkships.drakkar.FishingLaunch)) target.y = (lock.y + (lift - water + depth) / unit) * reach;
        float scale = Mth.clamp(target.length() / source.length(), .55F, 1.85F);
        pose.translate(lock.x, lock.y, lock.z);
        var axis = new org.joml.Quaternionf().rotationTo(new Vector3f(1, 0, 0), source.normalize());
        pose.mulPose(new org.joml.Quaternionf().rotationTo(new Vector3f(1, 0, 0), target.normalize()));
        pose.scale(scale, 1, 1);
        pose.mulPose(axis.conjugate());
        pose.translate(-lock.x, -lock.y, -lock.z);
        return true;
    }

    public static Vec3 renderPosition(Entity entity, float partial) {
        return new Vec3(
            Mth.lerp(partial, entity.xOld, entity.getX()), Mth.lerp(partial, entity.yOld, entity.getY()), Mth.lerp(partial, entity.zOld, entity.getZ())
        );
    }

    private static float pitch(float phase) {
        return -0.92F + 0.53F * Mth.sin(phase);
    }

    private static float yaw(float phase, int sign) {
        return sign * (0.18F + 0.12F * Mth.sin(phase));
    }

    private static float roll(float phase, int sign) {
        return sign * (0.12F + 0.12F * Mth.cos(phase));
    }

    public static void arms(PlayerModel<?> model, LivingEntity player, float partialTick) {
        if (HaulAnimation.arms(model, player, partialTick)) return;
        // A standing NPC may keep a station reserved during a crossing. Never
        // apply the player's seated pose to that NPC's shared PlayerModel.
        if (player instanceof AbstractClientPlayer
                && player.getVehicle() instanceof com.yab1oko.yblkships.drakkar.SidePassenger seat && seat.isSidePassenger(player)) {
            model.leftLeg.xRot = model.rightLeg.xRot = -1.24F;
            model.leftPants.copyFrom(model.leftLeg);
            model.rightPants.copyFrom(model.rightLeg);
            if (!player.isUsingItem() && !player.swinging && player.getMainHandItem().isEmpty() && player.getOffhandItem().isEmpty()) {
                float breath = 0.025F * Mth.sin((player.tickCount + partialTick) * 0.09F);
                model.leftArm.xRot = model.rightArm.xRot = -0.74F + breath;
                model.leftArm.zRot = -0.18F;
                model.rightArm.zRot = 0.18F;
                model.leftSleeve.copyFrom(model.leftArm);
                model.rightSleeve.copyFrom(model.rightArm);
            }
            return;
        }
        if (player.getVehicle() instanceof com.yab1oko.yblkships.rowboat.YblkRowboat skiff && skiff.getControllingPassenger() == player) {
            if (skiff.sloop()) {
                float rudder = skiff.tiller(partialTick);
                // Transform the moving tiller grip into the helmsman's shoulder frame.
                float angle = rudder * 14F * Mth.DEG_TO_RAD;
                float across = 8F + 19.2F*Mth.sin(angle) - 5*.9375F;
                float forward = 54F - (68.85F - 19.2F*Mth.cos(angle));
                float below = 22F - .24F*16 + 22*.9375F - 29;
                model.leftArm.xRot = -(float)Math.atan2(forward,Math.hypot(across,below));
                model.leftArm.yRot = 0;
                model.leftArm.zRot = -(float)Math.atan2(across,below);
                model.leftSleeve.copyFrom(model.leftArm);
            } else {
                arm(model.rightArm, model.rightSleeve, skiff.getRowingTime(0, partialTick), 1);
                arm(model.leftArm, model.leftSleeve, skiff.getRowingTime(1, partialTick), -1);
            }
        } else if (player.getVehicle() instanceof com.yab1oko.yblkships.drakkar.Drakkar longship && longship.rowingBench(player)) {
            arm(model.rightArm, model.rightSleeve, longship.getRowingTime(0, partialTick), 1);
            arm(model.leftArm, model.leftSleeve, longship.getRowingTime(1, partialTick), -1);
        } else if (player.getRootVehicle() instanceof RowingSeat boat && boat.isRower(player)) {
            arm(model.rightArm, model.rightSleeve, boat.strokePhase(0, partialTick), 1);
            arm(model.leftArm, model.leftSleeve, boat.strokePhase(1, partialTick), -1);
        }
    }

    private static void arm(ModelPart arm, ModelPart sleeve, float phase, int mirror) {
        if (!Float.isNaN(phase)) {
            arm.x = arm.getInitialPose().x;
            arm.y = arm.getInitialPose().y;
            arm.z = arm.getInitialPose().z;
            arm.xRot = pitch(phase);
            arm.yRot = yaw(phase, mirror);
            arm.zRot = roll(phase, mirror);
            sleeve.copyFrom(arm);
        }
    }
}
