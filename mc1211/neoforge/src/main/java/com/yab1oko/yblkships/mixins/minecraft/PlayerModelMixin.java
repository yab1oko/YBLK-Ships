package com.yab1oko.yblkships.mixins.minecraft;

import com.yab1oko.yblkships.client.CabinDoorReach;
import com.yab1oko.yblkships.client.RowingAnimation;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({PlayerModel.class})
public abstract class PlayerModelMixin<T extends LivingEntity> extends HumanoidModel<T> {
    @Shadow
    @Final
    public ModelPart rightPants;
    @Shadow
    @Final
    public ModelPart leftPants;

    public PlayerModelMixin(ModelPart pRoot) {
        super(pRoot);
    }

    @Inject(
        method = {"setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V"},
        at = {@At("TAIL")}
    )
    void injectRidingPoseChange(T pEntity, float pLimbSwing, float pLimbSwingAmount, float pAgeInTicks, float pNetHeadYaw, float pHeadPitch, CallbackInfo ci) {
        CabinDoorReach.pose((PlayerModel<?>)(Object)this, pEntity, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        RowingAnimation.arms((PlayerModel<?>)(Object)this, pEntity, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
        if (this.riding && pEntity.getVehicle() instanceof AbstractCompartmentEntity compartment) {
            if (compartment.getRidingPose() == AbstractCompartmentEntity.RidingPose.STANDING) {
                this.rightLeg.setPos(-1.9F, 12.0F, 0.0F);
                this.leftLeg.setPos(1.9F, 12.0F, 0.0F);
                this.rightPants.setPos(-1.9F, 12.0F, 0.0F);
                this.leftPants.setPos(1.9F, 12.0F, 0.0F);
                this.rightLeg.xRot = 0.0F;
                this.rightLeg.yRot = 0.0F;
                this.rightLeg.zRot = 0.0F;
                this.leftLeg.xRot = 0.0F;
                this.leftLeg.yRot = 0.0F;
                this.leftLeg.zRot = 0.0F;
                this.rightPants.xRot = 0.0F;
                this.rightPants.yRot = 0.0F;
                this.rightPants.zRot = 0.0F;
                this.leftPants.xRot = 0.0F;
                this.leftPants.yRot = 0.0F;
                this.leftPants.zRot = 0.0F;
            } else if (compartment.getRidingPose() == AbstractCompartmentEntity.RidingPose.COMPACT) {
                this.rightLeg.xRot = -1.570796F;
                this.rightLeg.yRot = 0.0F;
                this.rightLeg.zRot = 0.0F;
                this.leftLeg.xRot = -1.570796F;
                this.leftLeg.yRot = -0.002F;
                this.leftLeg.zRot = -0.002F;
                this.rightPants.xRot = -1.570796F;
                this.rightPants.yRot = 0.0F;
                this.rightPants.zRot = 0.0F;
                this.leftPants.xRot = -1.570796F;
                this.leftPants.yRot = -0.002F;
                this.leftPants.zRot = -0.002F;
                this.rightLeg.setPos(-1.9F, 11.5F, 0.0F);
                this.leftLeg.setPos(1.9F, 11.5F, 0.0F);
                this.rightPants.setPos(-1.9F, 11.6F, 0.0F);
                this.leftPants.setPos(1.9F, 11.6F, 0.0F);
            } else if (compartment.getRidingPose() == AbstractCompartmentEntity.RidingPose.ULTRA_COMPACT) {
                this.rightLeg.xRot = -1.570796F;
                this.rightLeg.yRot = -0.1570796F;
                this.rightLeg.zRot = 0.0F;
                this.leftLeg.xRot = -1.570796F;
                this.leftLeg.yRot = 0.1570796F;
                this.leftLeg.zRot = -0.0F;
                this.rightPants.xRot = -1.570796F;
                this.rightPants.yRot = -0.1570796F;
                this.rightPants.zRot = 0.0F;
                this.leftPants.xRot = -1.570796F;
                this.leftPants.yRot = 0.1570796F;
                this.leftPants.zRot = -0.0F;
                this.rightLeg.setPos(-1.9F, 13.6F, 1.0F);
                this.leftLeg.setPos(1.9F, 13.6F, 1.0F);
                this.rightPants.setPos(-1.9F, 13.6F, 1.0F);
                this.leftPants.setPos(1.9F, 13.6F, 1.0F);
            }
        }
    }
}
