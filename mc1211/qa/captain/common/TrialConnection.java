package com.yab1oko.yblkships.drakkar;

import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;

/** GameTest players have neither a network channel nor a client to negotiate custom packets. */
final class TrialConnection extends ServerGamePacketListenerImpl {
    TrialConnection(ServerPlayer player) {
        super(player.serverLevel().getServer(), new Connection(PacketFlow.SERVERBOUND), player,
            CommonListenerCookie.createInitial(player.getGameProfile(), false));
    }
    @Override public void send(Packet<?> packet, PacketSendListener listener) {}
}
