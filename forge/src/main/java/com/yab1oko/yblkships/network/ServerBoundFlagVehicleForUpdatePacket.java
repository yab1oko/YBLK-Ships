package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent.Context;

public class ServerBoundFlagVehicleForUpdatePacket {
    private final boolean flag;
    private final int entityID;

    public ServerBoundFlagVehicleForUpdatePacket(boolean flag, int entityID) {
        this.flag = flag;
        this.entityID = entityID;
    }

    public ServerBoundFlagVehicleForUpdatePacket(FriendlyByteBuf buffer) {
        this.flag = buffer.readBoolean();
        this.entityID = buffer.readInt();
    }

    public void encoder(FriendlyByteBuf buffer) {
        buffer.writeBoolean(this.flag);
        buffer.writeInt(this.entityID);
    }

    public void handle(Supplier<Context> context) {
        Context network = context.get();
        network.enqueueWork(() -> {
            ServerPlayer viewer = network.getSender();
            if (this.flag && viewer != null) {
                if (viewer.level().getEntity(this.entityID) instanceof AbstractVehicle ship && viewer.distanceToSqr(ship) < 4096.0) {
                    ship.resyncPassengers(viewer);
                }
            }
        });
        network.setPacketHandled(true);
    }
}
