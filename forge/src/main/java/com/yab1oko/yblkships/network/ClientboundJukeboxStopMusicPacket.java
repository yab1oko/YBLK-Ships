package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.client.JukeboxCompartmentMusicManager;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.JukeboxCompartmentEntity;
import com.yab1oko.yblkships.util.ClientHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.level.Level;

public final class ClientboundJukeboxStopMusicPacket {
    private final int entityId;

    public ClientboundJukeboxStopMusicPacket(JukeboxCompartmentEntity jukeboxCompartment) {
        this.entityId = jukeboxCompartment.getId();
    }

    ClientboundJukeboxStopMusicPacket(FriendlyByteBuf friendlyByteBuf) {
        this.entityId = friendlyByteBuf.readVarInt();
    }

    void encoder(FriendlyByteBuf friendlyByteBuf) {
        friendlyByteBuf.writeVarInt(this.entityId);
    }

    void handle() {
        Level level = ClientHelper.getLevel();
        if (level != null) {
            if (level.getEntity(this.entityId) instanceof JukeboxCompartmentEntity jukeboxCompartment) {
                JukeboxCompartmentMusicManager.stopMusic(jukeboxCompartment);
            }
        }
    }
}
