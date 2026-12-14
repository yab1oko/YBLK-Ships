package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.client.LanternLight;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.BlockLightEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(BlockLightEngine.class)
abstract class LampEmission {
    @Inject(method={"getEmission","method_15474"},at=@At("RETURN"),cancellable=true,remap=false,require=1)
    private void yblkShips$lamp(long pos,BlockState state,CallbackInfoReturnable<Integer> result){
        int value=LanternLight.emission(this,pos);
        if(value>result.getReturnValueI())result.setReturnValue(value);
    }
}
