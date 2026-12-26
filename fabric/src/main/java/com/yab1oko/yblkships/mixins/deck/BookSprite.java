package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.shipyard.PlanBook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ItemRenderer.class)
abstract class BookSprite {
    @ModifyVariable(method="render", at=@At("HEAD"), argsOnly=true)
    private BakedModel bookSprite(BakedModel model, ItemStack stack, ItemDisplayContext context) {
        if (stack.getItem() instanceof PlanBook && (context==ItemDisplayContext.GUI ||
                context==ItemDisplayContext.GROUND || context==ItemDisplayContext.FIXED))
            return Minecraft.getInstance().getModelManager().getModel(ResourceLocation.tryParse("yblk_ships:item/icon/shipwright_book"));
        return model;
    }
}
