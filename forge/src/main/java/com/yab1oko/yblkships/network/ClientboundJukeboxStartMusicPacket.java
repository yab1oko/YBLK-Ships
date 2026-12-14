package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.client.JukeboxCompartmentMusicManager;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.JukeboxCompartmentEntity;
import com.yab1oko.yblkships.util.ClientHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.level.Level;

public final class ClientboundJukeboxStartMusicPacket {
    private final int entityId;
    private final int itemId;

    public ClientboundJukeboxStartMusicPacket(JukeboxCompartmentEntity jukeboxCompartment, Item item) {
        this.entityId = jukeboxCompartment.getId();
        this.itemId = Item.getId(item);
    }

    ClientboundJukeboxStartMusicPacket(FriendlyByteBuf friendlyByteBuf) {
        this.entityId = friendlyByteBuf.readVarInt();
        this.itemId = friendlyByteBuf.readVarInt();
    }

    void encoder(FriendlyByteBuf friendlyByteBuf) {
        friendlyByteBuf.writeVarInt(this.entityId);
        friendlyByteBuf.writeVarInt(this.itemId);
    }

    void handle() {
        Level level = ClientHelper.getLevel();
        if (level != null) {
            if (level.getEntity(this.entityId) instanceof JukeboxCompartmentEntity jukeboxCompartment) {
                if (Item.byId(this.itemId) instanceof RecordItem recordItem) {
                    JukeboxCompartmentMusicManager.playMusic(jukeboxCompartment, recordItem);
                }
            }
        }
    }
}
