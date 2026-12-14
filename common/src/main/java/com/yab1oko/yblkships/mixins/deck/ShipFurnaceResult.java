package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.drakkar.ShipFurnace;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.FurnaceResultSlot;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({FurnaceResultSlot.class})
abstract class ShipFurnaceResult {
    @Inject(
        method = {"onTake"},
        at = {@At("TAIL")}
    )
    private void awardShipExperience(Player player, ItemStack result, CallbackInfo ci) {
        if (((Slot)(Object)this).container instanceof ShipFurnace furnace) {
            furnace.awardExperience(player.position());
        }
    }
}
