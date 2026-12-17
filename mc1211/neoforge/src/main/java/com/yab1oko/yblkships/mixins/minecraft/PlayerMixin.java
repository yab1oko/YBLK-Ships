package com.yab1oko.yblkships.mixins.minecraft;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.SimpleBlockMenuCompartment;
import java.util.OptionalInt;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({Player.class})
public abstract class PlayerMixin extends LivingEntity {
    protected PlayerMixin(EntityType<? extends LivingEntity> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    @Inject(
        method = {"interactOn"},
        at = {@At(
            value = "RETURN",
            ordinal = 0
        )}
    )
    public void inject$interactOn(Entity entityToInteractOn, InteractionHand pHand, CallbackInfoReturnable<InteractionResult> callbackInfo) {
        if (!(entityToInteractOn instanceof MenuProvider) && entityToInteractOn instanceof SimpleBlockMenuCompartment compartment) {
            this.openMenu(compartment.getMenuProvider());
        }
    }

    @Shadow
    public abstract OptionalInt openMenu(@Nullable MenuProvider var1);
}
