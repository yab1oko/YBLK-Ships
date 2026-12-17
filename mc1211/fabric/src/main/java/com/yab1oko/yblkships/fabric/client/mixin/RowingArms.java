package com.yab1oko.yblkships.fabric.client.mixin;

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
public abstract class RowingArms {
    @Inject(
        method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},
        at = {@At("TAIL")}
    )
    private void row(LivingEntity player, float swing, float stride, float age, float yaw, float pitch, CallbackInfo ci) {
        CabinDoorReach.pose((PlayerModel<?>)(Object)this, player, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        RowingAnimation.arms((PlayerModel<?>)(Object)this, player, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
    }
}
