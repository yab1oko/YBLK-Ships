package com.yab1oko.yblkships.client;

import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

public final class CabinDoorReach {
    private static Player actor;
    private static int started;
    private static InteractionHand hand;

    public static void begin(Player player, InteractionHand used) {
        actor = player;
        started = player.tickCount;
        hand = used;
    }

    public static float amount(LivingEntity who, InteractionHand used, float partial) {
        if (who == actor && used == hand) {
            float age = who.tickCount - started + partial;
            if (!(age < 0.0F) && !(age >= 9.0F)) {
                return Mth.sin(age * (float) Math.PI / 9.0F);
            } else {
                actor = null;
                return 0.0F;
            }
        } else {
            return 0.0F;
        }
    }

    public static void pose(PlayerModel<?> model, LivingEntity entity, float partial) {
        float reach = amount(entity, hand, partial);
        if (!(reach <= 0.0F)) {
            boolean right = entity.getMainArm() == HumanoidArm.RIGHT == (hand == InteractionHand.MAIN_HAND);
            ModelPart arm = right ? model.rightArm : model.leftArm;
            float pitch = entity.getXRot() * (float) (Math.PI / 180.0);
            arm.xRot = Mth.lerp(reach, arm.xRot, -1.74F + pitch);
            arm.yRot = Mth.lerp(reach, arm.yRot, right ? -0.22F : 0.22F);
            (right ? model.rightSleeve : model.leftSleeve).copyFrom(arm);
        }
    }

    private CabinDoorReach() {
    }
}
