package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.client.JukeboxCompartmentMusicManager;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.JukeboxCompartmentEntity;
import com.yab1oko.yblkships.util.ClientHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;

public final class ClientboundJukeboxStartMusicPacket {
    private final int entityId;
    private final int songId;

    public ClientboundJukeboxStartMusicPacket(JukeboxCompartmentEntity jukeboxCompartment) {
        this.entityId = jukeboxCompartment.getId();
        var registries=jukeboxCompartment.registryAccess();
        this.songId=JukeboxSong.fromStack(registries,jukeboxCompartment.getTheItem())
                .map(song -> registries.registryOrThrow(Registries.JUKEBOX_SONG).getId(song.value()))
                .orElse(-1);
    }

    ClientboundJukeboxStartMusicPacket(FriendlyByteBuf friendlyByteBuf) {
        this.entityId = friendlyByteBuf.readVarInt();
        this.songId = friendlyByteBuf.readVarInt();
    }

    void encoder(FriendlyByteBuf friendlyByteBuf) {
        friendlyByteBuf.writeVarInt(this.entityId);
        friendlyByteBuf.writeVarInt(this.songId);
    }

    void handle() {
        Level level = ClientHelper.getLevel();
        if (level != null) {
            if (level.getEntity(this.entityId) instanceof JukeboxCompartmentEntity jukeboxCompartment) {
                var recordItem=level.registryAccess().registryOrThrow(Registries.JUKEBOX_SONG).byId(this.songId);
                if (recordItem!=null) {
                    JukeboxCompartmentMusicManager.playMusic(jukeboxCompartment, recordItem);
                }
            }
        }
    }
}
