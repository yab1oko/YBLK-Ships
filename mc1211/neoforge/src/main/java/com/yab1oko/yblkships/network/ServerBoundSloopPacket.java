package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public class ServerBoundSloopPacket {
    private final float sheetLength;
    private final float boomRotation;
    private final float rudderAngle;
    private final int entityID;

    public ServerBoundSloopPacket(float sheetLength, float boomRotation, float rudderAngle, int entityID) {
        this.sheetLength = sheetLength;
        this.boomRotation = boomRotation;
        this.rudderAngle = rudderAngle;
        this.entityID = entityID;
    }

    public ServerBoundSloopPacket(FriendlyByteBuf buffer) {
        this.sheetLength = buffer.readFloat();
        this.boomRotation = buffer.readFloat();
        this.rudderAngle = buffer.readFloat();
        this.entityID = buffer.readInt();
    }

    public void encoder(FriendlyByteBuf buffer) {
        buffer.writeFloat(this.sheetLength);
        buffer.writeFloat(this.boomRotation);
        buffer.writeFloat(this.rudderAngle);
        buffer.writeInt(this.entityID);
    }

    public void handle(Supplier<IPayloadContext> context) {
        context.get().enqueueWork(() -> {
            ServerPlayer player = (ServerPlayer)context.get().player();
            if (player != null && Float.isFinite(this.sheetLength) && Float.isFinite(this.boomRotation) && Float.isFinite(this.rudderAngle)) {
                if (player.level().getEntity(this.entityID) instanceof SloopEntity sloop && sloop.getControllingPassenger() == player) {
                    sloop.setMainsheetLength(this.sheetLength);
                    sloop.setMainBoomRotation(this.boomRotation);
                    sloop.setRudderRotation(this.rudderAngle);
                }
            }
        });
    }
}
