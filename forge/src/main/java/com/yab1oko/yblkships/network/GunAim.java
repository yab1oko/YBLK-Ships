package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;

public record GunAim(int shipId, int slot, int action, int elevation, int traverse, int powder) {
    public GunAim(FriendlyByteBuf in) {
        this(in.readVarInt(), in.readByte(), in.readByte(), in.readByte(), in.readByte(), in.readByte());
    }

    void write(FriendlyByteBuf out) {
        out.writeVarInt(this.shipId);
        out.writeByte(this.slot);
        out.writeByte(this.action);
        out.writeByte(this.elevation);
        out.writeByte(this.traverse);
        out.writeByte(this.powder);
    }

    void apply(ServerPlayer sender) {
        if (sender == null) {
            return;
        }

        if (this.slot < 0) {
            if (sender.level().getEntity(this.shipId) instanceof CannonEntity cannon) {
                if (action == ShipHardware.LEAVE_SEAT) {
                    if (sender.getVehicle() == cannon) sender.stopRiding();
                } else if (action == ShipHardware.GUN_AIM) {
                    // Absolute bearing in hundredths of a degree spans the last two bytes.
                    cannon.aim(sender, elevation, (short)((traverse << 8) | (powder & 255)));
                } else cannon.gunCommand(sender, this.action, powder);
            }

            return;
        }

        if (sender.level().getEntity(this.shipId) instanceof ShipHardware.Owner owner) {
            owner.hardware().gunCommand(sender, this.slot, this.action, this.elevation, this.traverse, this.powder);
        }
    }
}
