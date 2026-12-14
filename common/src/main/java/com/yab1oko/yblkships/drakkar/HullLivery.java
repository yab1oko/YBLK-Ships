package com.yab1oko.yblkships.drakkar;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class HullLivery {
    private HullLivery() {
    }

    public static int readColor(int saved) {
        return saved >= 0 && saved < 48 ? saved & 15 : -1;
    }

    public static InteractionResult apply(Entity ship, EntityDataAccessor<Integer> key, Player player, InteractionHand hand) {
        return apply(ship, key, player, hand, -1);
    }

    public static int hint(Entity ship, Player player) {
        if (ship == null || !player.mayBuild() || player.isSpectator() || ship instanceof Brig b && b.raider()) return -1;
        ItemStack held = player.getMainHandItem();
        if (held.getItem() instanceof DyeItem) return 13;
        if (!held.is(Items.WATER_BUCKET)) return -1;
        if (ship instanceof Brig b && player.getOffhandItem().is(Items.BRUSH))
            return b.paint() == net.minecraft.world.item.DyeColor.CYAN ? -1 : 35;
        if (ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat) return boat.livery() >= 0 ? 35 : -1;
        return ship instanceof WoodenShip wood && (wood.livery() >= 0 || wood instanceof Drakkar d && d.paint() >= 0) ? 35 : -1;
    }

    public static boolean tool(ItemStack stack) {
        return stack.getItem() instanceof DyeItem || stack.is(Items.WATER_BUCKET);
    }

    public static InteractionResult apply(Entity ship, EntityDataAccessor<Integer> key, Player player, InteractionHand hand, int original) {
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.WATER_BUCKET) && player.mayBuild() && !player.isSpectator()) {
            if (ship.getEntityData().get(key) == original) return InteractionResult.PASS;
            if (!ship.level().isClientSide) {
                ship.getEntityData().set(key, original);
                if (!player.getAbilities().instabuild) player.setItemInHand(hand, new ItemStack(Items.BUCKET));
                ship.playSound(net.minecraft.sounds.SoundEvents.BUCKET_EMPTY, 1F, 1F);
            }
            return InteractionResult.sidedSuccess(ship.level().isClientSide);
        }
        if (player.mayBuild() && held.getItem() instanceof DyeItem dye) {
            if (!ship.level().isClientSide) {
                int color = dye.getDyeColor().getId();
                int old = (Integer)ship.getEntityData().get(key);
                if (color == old) {
                    return InteractionResult.CONSUME;
                }

                ship.getEntityData().set(key, color);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }

            return InteractionResult.sidedSuccess(ship.level().isClientSide);
        } else {
            return InteractionResult.PASS;
        }
    }
}
