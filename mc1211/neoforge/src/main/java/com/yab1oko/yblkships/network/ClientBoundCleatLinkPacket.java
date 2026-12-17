package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import com.yab1oko.yblkships.util.ClientHelper;
import javax.annotation.Nullable;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

public class ClientBoundCleatLinkPacket {
    private final int cleatId;
    private final int designationId;

    public ClientBoundCleatLinkPacket(CleatEntity cleat, @Nullable Entity designation) {
        this.cleatId = cleat.getId();
        this.designationId = designation != null ? designation.getId() : 0;
    }

    public ClientBoundCleatLinkPacket(FriendlyByteBuf byteBuf) {
        this.cleatId = byteBuf.readInt();
        this.designationId = byteBuf.readInt();
    }

    public void encoder(FriendlyByteBuf byteBuf) {
        byteBuf.writeInt(this.cleatId);
        byteBuf.writeInt(this.designationId);
    }

    public void handle() {
        Level level = ClientHelper.getLevel();
        if (level != null) {
            if (level.getEntity(this.cleatId) instanceof CleatEntity cleat) {
                cleat.setDelayedLeashHolderId(this.designationId);
            }
        }
    }
}
