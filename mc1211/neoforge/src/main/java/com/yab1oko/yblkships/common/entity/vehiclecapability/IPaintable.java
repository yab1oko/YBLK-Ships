package com.yab1oko.yblkships.common.entity.vehiclecapability;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractYblkBoatEntity;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.Tags.Items;

public interface IPaintable {
    void clearPaint();

    void setPaintColor(DyeColor var1);

    @Nullable
    default InteractionResult interactPaint(Player player, InteractionHand hand) {
        ItemStack heldItem = player.getItemInHand(hand);
        if (heldItem.is(Items.DYES)) {
            DyeColor dyeColor = DyeColor.getColor(heldItem);
            if (dyeColor != null) {
                Optional<DyeColor> paintColor = this.getPaintColor();
                if (paintColor.isEmpty() || paintColor.get() != dyeColor) {
                    heldItem.shrink(1);
                    this.setPaintColor(dyeColor);
                    player.swing(hand);

                    return InteractionResult.SUCCESS;
                }
            }
        }

        if (heldItem.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
            this.clearPaint();
            player.swing(hand);
            return InteractionResult.SUCCESS;
        } else {
            return null;
        }
    }

    Optional<DyeColor> getPaintColor();
}
