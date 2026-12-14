package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.drakkar.CabinEntrance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({LivingEntity.class})
abstract class ShipLadder {
    @Shadow
    protected boolean field_6282;

    @Inject(
        method = {"onClimbable"},
        at = {@At("RETURN")},
        cancellable = true
    )
    private void shipLadderContact(CallbackInfoReturnable<Boolean> result) {
        if (!(Boolean)result.getReturnValue() && (Object)this instanceof Player p && CabinEntrance.ladderAt(p) != null) {
            result.setReturnValue(true);
        }
    }

    @Inject(
        method = {"aiStep"},
        at = {@At("TAIL")}
    )
    private void ascendShipLadder(CallbackInfo info) {
        if ((Object)this instanceof Player player && player.isControlledByLocalInstance()) {
            CabinEntrance ladder = CabinEntrance.ladderAt(player);
            if (ladder != null) {
                ladder.continueBoarding(player, this.field_6282 || player.zza > .01F);
            }
        }
    }
}
