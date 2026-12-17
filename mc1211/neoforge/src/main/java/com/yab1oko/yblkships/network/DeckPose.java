package com.yab1oko.yblkships.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

public record DeckPose(int walker, int ship, Vec3 local, float lift) {
    DeckPose(FriendlyByteBuf in) {
        this(in.readVarInt(), in.readVarInt(), in.readBoolean() ? new Vec3(in.readDouble(), in.readDouble(), in.readDouble()) : null, in.readFloat());
    }

    void write(FriendlyByteBuf out) {
        out.writeVarInt(this.walker).writeVarInt(this.ship).writeBoolean(this.local != null);
        if (this.local != null) {
            out.writeDouble(this.local.x).writeDouble(this.local.y).writeDouble(this.local.z);
        }
        out.writeFloat(lift);
    }
}
