package com.yab1oko.yblkships.commands;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ShipNames {
    public static String limit(String text) {
        return text.substring(0, text.offsetByCodePoints(0, Math.min(16, text.codePointCount(0, text.length()))));
    }

    private ShipNames() {
    }

    public static InteractionResult apply(Entity ship, Player player, InteractionHand hand) {
        ItemStack tag = player.getItemInHand(hand);
        if (tag.is(Items.NAME_TAG) && tag.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) && ship.isAlive()) {
            String text = tag.getHoverName().getString().strip();
            if (text.isEmpty()) {
                return InteractionResult.FAIL;
            } else {
                MutableComponent name = Component.literal(limit(text));
                if (!ship.level().isClientSide() && !name.equals(ship.getCustomName())) {
                    ship.setCustomName(name);
                    if (!player.getAbilities().instabuild) {
                        tag.shrink(1);
                    }
                }

                return InteractionResult.sidedSuccess(ship.level().isClientSide());
            }
        } else {
            return InteractionResult.PASS;
        }
    }
}
