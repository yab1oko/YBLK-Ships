package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractYblkBoatEntity;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public record DeckKeys(int shipId, int keys) {
    DeckKeys(FriendlyByteBuf in) {
        this(in.readVarInt(), in.readUnsignedByte());
    }

    void write(FriendlyByteBuf out) {
        out.writeVarInt(this.shipId).writeByte(this.keys);
    }

    void apply(ServerPlayer sender) {
        if (sender != null && sender.level().getEntity(this.shipId) instanceof AbstractYblkBoatEntity boat) {
            boat.deck.input(sender, this.keys);
        } else if (sender != null && sender.level().getEntity(this.shipId) instanceof FishingLaunch launch) {
            launch.deck.input(sender, this.keys);
        } else if (sender != null && sender.level().getEntity(this.shipId) instanceof Drakkar d) {
            d.deck.input(sender, this.keys);
        } else if (sender != null && sender.level().getEntity(this.shipId) instanceof Brig brig) {
            brig.deck.input(sender, this.keys);
        } else if (sender != null && sender.level().getEntity(this.shipId) instanceof Coaster coaster) {
            coaster.deck.input(sender, this.keys);
        } else if (sender != null && sender.level().getEntity(this.shipId) instanceof com.yab1oko.yblkships.rowboat.YblkRowboat skiff) {
            skiff.deck.input(sender, this.keys);
        }
    }
}
