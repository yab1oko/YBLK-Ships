package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.CompartmentCloneable;
import com.yab1oko.yblkships.network.PacketHandler;
import com.yab1oko.yblkships.network.ServerBoundPickCompartmentPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent.InteractionKeyMappingTriggered;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;
import net.minecraftforge.network.PacketDistributor;

@EventBusSubscriber(
    modid = "yblk_ships",
    bus = Bus.FORGE,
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
                                                PacketDistributor.SERVER.noArg(),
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
        itemStack.addTagElement("BlockEntityTag", compartment.saveForItemStack());
        CompoundTag compoundTag = new CompoundTag();
        ListTag listtag = new ListTag();
        listtag.add(StringTag.valueOf("\"(+NBT)\""));
        compoundTag.put("Lore", listtag);
        itemStack.addTagElement("display", compoundTag);
    }
}
