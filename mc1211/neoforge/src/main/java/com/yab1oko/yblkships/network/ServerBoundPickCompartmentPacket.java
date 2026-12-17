package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.CompartmentCloneable;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ServerBoundPickCompartmentPacket {
    private final int compartmentID;
    private final ItemStack itemStack;
    private final int slotIndex;

    public ServerBoundPickCompartmentPacket(int compartmentID, ItemStack itemStack, int slotIndex) {
        this.compartmentID = compartmentID;
        this.itemStack = itemStack.copy();
        this.slotIndex = slotIndex;
    }

    protected ServerBoundPickCompartmentPacket(RegistryFriendlyByteBuf byteBuf) {
        this.compartmentID = byteBuf.readInt();
        this.itemStack = ItemStack.OPTIONAL_STREAM_CODEC.decode(byteBuf);
        this.slotIndex = byteBuf.readInt();
    }

    public void encoder(RegistryFriendlyByteBuf byteBuf) {
        byteBuf.writeInt(this.compartmentID);
        ItemStack.OPTIONAL_STREAM_CODEC.encode(byteBuf,this.itemStack);
        byteBuf.writeInt(this.slotIndex);
    }

    public void handle(Supplier<IPayloadContext> context) {
        context.get()
            .enqueueWork(
                () -> {
                    ServerPlayer player = (ServerPlayer)context.get().player();
                    if (player != null) {
                        if (player.gameMode.isCreative()) {
                            if (this.itemStack.isItemEnabled(player.level().enabledFeatures())) {
                                if (!this.itemStack.isEmpty() && player.level().getEntity(this.compartmentID) instanceof CompartmentCloneable compartment) {
                                    compartment.copyToStack(this.itemStack);
                                }

                                boolean validSlot = this.slotIndex >= 1 && this.slotIndex <= 45;
                                boolean nonEmptyStack = this.itemStack.isEmpty()
                                    || this.itemStack.getDamageValue() >= 0 && this.itemStack.getCount() <= 64 && !this.itemStack.isEmpty();
                                if (validSlot && nonEmptyStack) {
                                    player.inventoryMenu.getSlot(this.slotIndex).setByPlayer(this.itemStack);
                                    player.inventoryMenu.broadcastChanges();
                                } else if (this.slotIndex < 0 && nonEmptyStack) {
                                    player.drop(this.itemStack, true);
                                }
                            }
                        }
                    }
                }
            );
    }
}
