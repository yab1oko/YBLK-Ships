package com.yab1oko.yblkships.mixins.minecraft;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.AbstractFurnaceCompartmentEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;

@Mixin({FurnaceResultSlot.class})
public class FurnaceResultSlotMixin extends Slot {
    public FurnaceResultSlotMixin(Container pContainer, int pSlot, int pX, int pY) {
        super(pContainer, pSlot, pX, pY);
    }

    @Shadow @Final private Player player;

    @Inject(method = "checkTakeAchievements", at = @At("HEAD"))
    private void yblk_ships$rewardAbstractFurnaceCompartmentXP(ItemStack stack, CallbackInfo ci) {
        if (this.player instanceof ServerPlayer serverPlayer && this.container instanceof AbstractFurnaceCompartmentEntity furnaceCompartment) {
            furnaceCompartment.awardUsedRecipesAndPopExperience(serverPlayer);
        }
    }
}
