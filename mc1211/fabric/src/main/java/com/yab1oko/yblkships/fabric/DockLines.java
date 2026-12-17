package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.common.block.CleatBlock;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class DockLines {
    private static final String PENDING = "yblk_ships:line";

    static void register() {
        UseBlockCallback.EVENT
            .register(
                (UseBlockCallback)(player, world, hand, hit) -> {
                    InteractionResult tied = ShipHardware.tie(player, hand, hit.getBlockPos());
                    if (tied != InteractionResult.PASS) {
                        return tied;
                    } else {
                        ItemStack lead = player.getItemInHand(hand);
                        CompoundTag custom = lead.getOrDefault(DataComponents.CUSTOM_DATA,CustomData.EMPTY).copyTag();
                        CompoundTag data = custom.contains(PENDING,10)?custom.getCompound(PENDING):null;
                        if (lead.is(Items.LEAD) && data != null && world.getBlockState(hit.getBlockPos()).getBlock() instanceof CleatBlock) {
                            if (world instanceof ServerLevel level) {
                                if (!data.hasUUID("ship")
                                    || !level.dimension().location().toString().equals(data.getString("dimension"))
                                    || !(level.getEntity(data.getUUID("ship")) instanceof SailingShip ship)
                                    || ship.position().distanceTo(Vec3.atCenterOf(hit.getBlockPos())) > 12.0
                                    || ship.linePost().isPresent()) {
                                    return InteractionResult.FAIL;
                                }

                                ship.tieLine(hit.getBlockPos());
                                CustomData.update(DataComponents.CUSTOM_DATA,lead,tag->tag.remove(PENDING));
                                if (!player.getAbilities().instabuild) {
                                    lead.shrink(1);
                                }
                            }

                            return InteractionResult.sidedSuccess(world.isClientSide());
                        } else {
                            return InteractionResult.PASS;
                        }
                    }
                }
            );
    }

    static void select(SailingShip ship, Player player, ItemStack lead) {
        if (ship.linePost().isPresent()) {
            ship.releaseLine(!player.getAbilities().instabuild);
        } else {
            CompoundTag data = new CompoundTag();
            data.putUUID("ship", ship.getUUID());
            data.putString("dimension", ship.level().dimension().location().toString());
            CustomData.update(DataComponents.CUSTOM_DATA,lead,tag->tag.put(PENDING,data));
            player.displayClientMessage(Component.translatable("message.yblk_ships.tie_to_cleat"), true);
        }
    }

    static Vec3 restrain(Vec3 here, Vec3 velocity, BlockPos post, double length) {
        Vec3 offset = here.add(velocity).subtract(Vec3.atCenterOf(post)).multiply(1.0, 0.0, 1.0);
        double distance = offset.length();
        return distance <= length ? velocity : velocity.subtract(offset.scale(Math.min(distance - length, 0.45) / distance));
    }
}
