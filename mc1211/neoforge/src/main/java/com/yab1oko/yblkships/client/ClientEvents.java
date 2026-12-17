package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.CompartmentCloneable;
import com.yab1oko.yblkships.network.PacketHandler;
import com.yab1oko.yblkships.network.ServerBoundPickCompartmentPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(
    modid = "yblk_ships",
    bus = Bus.GAME,
    value = {Dist.CLIENT}
)
public final class ClientEvents {
    @SubscribeEvent
    public static void onClickInput(InteractionKeyMappingTriggered event) {
        if (event.isPickBlock()) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.hitResult != null) {
                if (minecraft.player != null) {
                    if (minecraft.gameMode != null) {
                        if (minecraft.player.getAbilities().instabuild) {
                            if (Screen.hasControlDown()) {
                                if (minecraft.hitResult.getType() == Type.ENTITY) {
                                    Entity entity = ((EntityHitResult)minecraft.hitResult).getEntity();
                                    ItemStack pickResult = entity.getPickedResult(minecraft.hitResult);
                                    if (!pickResult.isEmpty()) {
                                        if (entity instanceof CompartmentCloneable compartment) {
                                            addNBTData(pickResult, compartment);
                                            Inventory inventory = minecraft.player.getInventory();
                                            inventory.setPickedItem(pickResult);
                                            PacketHandler.send(
                                                PacketHandler.Server.INSTANCE,
                                                new ServerBoundPickCompartmentPacket(
                                                    entity.getId(), minecraft.player.getMainHandItem(), 36 + inventory.selected
                                                )
                                            );
                                            event.setCanceled(true);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private static void addNBTData(ItemStack itemStack, CompartmentCloneable compartment) {
        compartment.copyToStack(itemStack);
        itemStack.set(net.minecraft.core.component.DataComponents.LORE,new net.minecraft.world.item.component.ItemLore(java.util.List.of(net.minecraft.network.chat.Component.literal("(+NBT)"))));
    }
}
