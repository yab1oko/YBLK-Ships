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
import org.spongepowered.asm.mixin.injection.callback.LocalCapture;

@Mixin({FurnaceResultSlot.class})
public class FurnaceResultSlotMixin extends Slot {
    public FurnaceResultSlotMixin(Container pContainer, int pSlot, int pX, int pY) {
        super(pContainer, pSlot, pX, pY);
    }

    @Inject(
        method = {"checkTakeAchievements"},
        locals = LocalCapture.CAPTURE_FAILSOFT,
        at = {@At(
            value = "FIELD",
            target = "Lnet/minecraft/world/inventory/FurnaceResultSlot;container:Lnet/minecraft/world/Container;"
        )}
    )
    private void yblk_ships$rewardAbstractFurnaceCompartmentXP(ItemStack pStack, CallbackInfo ci, Player p, ServerPlayer serverPlayer) {
        if (this.container instanceof AbstractFurnaceCompartmentEntity furnaceCompartment) {
            furnaceCompartment.awardUsedRecipesAndPopExperience(serverPlayer);
        }
    }
}
