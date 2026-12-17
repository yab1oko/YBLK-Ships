package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import java.util.ArrayList;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.Tags.Items;

public class SailSwitchEntity extends AbstractSwitchEntity {
    public SailSwitchEntity(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if ((stack.is(Items.DYES) || stack.is(net.minecraft.world.item.Items.WATER_BUCKET)) && this.getRootVehicle() instanceof SloopEntity sloop) {
            int index = this.getVehicle() instanceof VehiclePart part && part.slot() == sloop.getSailSwitchIndices()[1] ? 1 : 0;
            if (index == 0) {
                if (stack.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
                    sloop.clearMainsailDye();
                    return InteractionResult.SUCCESS;
                }

                if (stack.is(Items.DYES)) {
                    DyeColor dyeColor = DyeColor.getColor(stack);
                    if (dyeColor != null && dyeColor != sloop.getMainsailDye()) {
                        sloop.setMainsailDye(dyeColor);
                        stack.shrink(1);
                        player.swing(hand);
                        return InteractionResult.SUCCESS;
                    }
                }
            } else if (index == 1) {
                if (stack.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
                    sloop.clearJibsailDye();
                    return InteractionResult.SUCCESS;
                }

                if (stack.is(Items.DYES)) {
                    DyeColor dyeColor = DyeColor.getColor(stack);
                    if (dyeColor != null && dyeColor != sloop.getJibsailDye()) {
                        sloop.setJibsailDye(dyeColor);
                        stack.shrink(1);
                        player.swing(hand);
                        return InteractionResult.SUCCESS;
                    }
                }
            }
        }

        return super.interact(player, hand);
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        ArrayList<IngameOverlays.IconState> states = new ArrayList<>();
        ItemStack handItem = player.getItemInHand(player.getUsedItemHand());
        if (!handItem.is(Items.DYES) && !handItem.is(net.minecraft.world.item.Items.WATER_BUCKET)) {
            if (this.getRootVehicle() instanceof AbstractVehicle) {
                if (this.getSwitched()) {
                    states.add(IngameOverlays.IconState.SAIL_ARROW_DOWN);
                } else {
                    states.add(IngameOverlays.IconState.SAIL_ARROW_UP);
                }
            }

            return states;
        } else {
            states.add(IngameOverlays.IconState.BRUSH);
            return states;
        }
    }
}
