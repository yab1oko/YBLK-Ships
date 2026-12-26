package com.yab1oko.yblkships.mixins.minecraft;

import com.yab1oko.yblkships.client.CabinDoorReach;
import com.yab1oko.yblkships.client.RowingAnimation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerModel.class})
public abstract class PlayerModelMixin<T extends LivingEntity> {
    @Inject(
        method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},
        at = {@At("TAIL")}
    )
    void injectRidingPoseChange(T pEntity, float pLimbSwing, float pLimbSwingAmount, float pAgeInTicks, float pNetHeadYaw, float pHeadPitch, CallbackInfo ci) {
        CabinDoorReach.pose((PlayerModel<?>)(Object)this, pEntity, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        RowingAnimation.arms((PlayerModel<?>)(Object)this, pEntity, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
    }
}
