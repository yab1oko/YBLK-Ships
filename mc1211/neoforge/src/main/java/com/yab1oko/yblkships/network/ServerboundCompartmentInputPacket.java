package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ServerboundCompartmentInputPacket {
    private final boolean inputLeft;
    private final boolean inputRight;
    private final boolean inputUp;
    private final boolean inputDown;
    private final int entityID;

    public ServerboundCompartmentInputPacket(boolean inputLeft, boolean inputRight, boolean inputUp, boolean inputDown, int id) {
        this.inputLeft = inputLeft;
        this.inputRight = inputRight;
        this.inputUp = inputUp;
        this.inputDown = inputDown;
        this.entityID = id;
    }

    public ServerboundCompartmentInputPacket(FriendlyByteBuf buffer) {
        this.inputLeft = buffer.readBoolean();
        this.inputRight = buffer.readBoolean();
        this.inputUp = buffer.readBoolean();
        this.inputDown = buffer.readBoolean();
        this.entityID = buffer.readInt();
    }

    public void encoder(FriendlyByteBuf buffer) {
        buffer.writeBoolean(this.inputLeft);
        buffer.writeBoolean(this.inputRight);
        buffer.writeBoolean(this.inputUp);
        buffer.writeBoolean(this.inputDown);
        buffer.writeInt(this.entityID);
    }

    public void handle(Supplier<IPayloadContext> context) {
        context.get()
            .enqueueWork(
                () -> {
                    ServerPlayer player = (ServerPlayer)context.get().player();
                    if (player != null) {
                        if (player.level().getEntity(this.entityID) instanceof EmptyCompartmentEntity compartment
                            && player.getVehicle() == compartment
                            && compartment.getFirstPassenger() == player) {
                            compartment.setInput(this.inputLeft, this.inputRight, this.inputUp, this.inputDown);
                        }
                    }
                }
            );
    }
}
