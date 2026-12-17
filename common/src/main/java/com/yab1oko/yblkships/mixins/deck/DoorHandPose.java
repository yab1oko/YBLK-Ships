package com.yab1oko.yblkships.mixins.deck;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.client.CabinDoorReach;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ItemInHandRenderer.class})
abstract class DoorHandPose {
    @Inject(method="renderArmWithItem",at=@At("HEAD"),cancellable=true)
    private void strikeTimber(AbstractClientPlayer player,float partial,float pitch,InteractionHand hand,
            float swing,ItemStack held,float equip,PoseStack pose,MultiBufferSource buffers,int light,CallbackInfo ci) {
        if(com.yab1oko.yblkships.client.HammerPose.render(player,partial,hand,held,pose,buffers,light))ci.cancel();
    }

    @Inject(
        method = {"renderArmWithItem"},
        at = {@At(
            value = "INVOKE",
            target = "Lcom/mojang/blaze3d/vertex/PoseStack;pushPose()V",
            ordinal = 0,
            shift = Shift.AFTER
        )}
    )
    private void reach(
        AbstractClientPlayer player,
        float partial,
        float pitch,
        InteractionHand hand,
        float swing,
        ItemStack held,
        float equip,
        PoseStack pose,
        MultiBufferSource buffers,
        int light,
        CallbackInfo ci
    ) {
        com.yab1oko.yblkships.client.HaulAnimation.hand(player, partial, hand, pose);
        float amount = CabinDoorReach.amount(player, hand, partial);
        boolean right = player.getMainArm() == HumanoidArm.RIGHT == (hand == InteractionHand.MAIN_HAND);
        pose.translate((right ? -0.18 : 0.18) * amount, 0.12 * amount, -0.23 * amount);
    }
}
