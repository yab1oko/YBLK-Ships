package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.drakkar.ChartCourse;
import com.yab1oko.yblkships.drakkar.SailOrder;
import com.yab1oko.yblkships.client.ForgeDeckAvatars;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.NetworkEvent.Context;
import net.minecraftforge.network.PacketDistributor.PacketTarget;
import net.minecraftforge.network.simple.SimpleChannel;

public final class PacketHandler {
    private static final String PROTOCOL_VERSION = ModList.get().getModFileById("yblk_ships").versionString();
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
        new ResourceLocation("yblk_ships", "network"), () -> PROTOCOL_VERSION, PROTOCOL_VERSION::equals, PROTOCOL_VERSION::equals
    );

    public static void send(PacketTarget target, Object message) {
        CHANNEL.send(target, message);
    }

    private record Haul(int actor, boolean main, int station) {}

    public static void init() {
        com.yab1oko.yblkships.shipyard.DeckWork.broadcastHaul = (player, hand, station) ->
            send(net.minecraftforge.network.PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player),
                new Haul(player.getId(), hand == net.minecraft.world.InteractionHand.MAIN_HAND, station));
        int id = 0;
        CHANNEL.messageBuilder(Haul.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder((msg, out) -> {
                out.writeVarInt(msg.actor());
                out.writeBoolean(msg.main());
                out.writeVarInt(msg.station());
            })
            .decoder(in -> new Haul(in.readVarInt(), in.readBoolean(), in.readVarInt()))
            .consumerMainThread((msg, context) -> com.yab1oko.yblkships.client.HaulAnimation.begin(msg.actor(), msg.main(), msg.station()))
            .add();
        CHANNEL.messageBuilder(DeckKeys.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(DeckKeys::write)
            .decoder(DeckKeys::new)
            .consumerMainThread((keys, context) -> keys.apply(((Context)context.get()).getSender()))
            .add();
        CHANNEL.messageBuilder(DeckPose.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(DeckPose::write)
            .decoder(DeckPose::new)
            .consumerMainThread((pose, context) -> ForgeDeckAvatars.receive(pose))
            .add();
        CHANNEL.messageBuilder(WindUpdate.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(WindUpdate::write)
            .decoder(WindUpdate::new)
            .consumerMainThread((packet, context) -> packet.receive())
            .add();
        CHANNEL.messageBuilder(GunAim.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(GunAim::write)
            .decoder(GunAim::new)
            .consumerMainThread((aim, context) -> aim.apply(((Context)context.get()).getSender()))
            .add();
        CHANNEL.messageBuilder(ServerboundCompartmentInputPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(ServerboundCompartmentInputPacket::encoder)
            .decoder(ServerboundCompartmentInputPacket::new)
            .consumerMainThread(ServerboundCompartmentInputPacket::handle)
            .add();
        CHANNEL.messageBuilder(ServerBoundPickCompartmentPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(ServerBoundPickCompartmentPacket::encoder)
            .decoder(ServerBoundPickCompartmentPacket::new)
            .consumerMainThread(ServerBoundPickCompartmentPacket::handle)
            .add();
        CHANNEL.messageBuilder(ClientBoundCleatLinkPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(ClientBoundCleatLinkPacket::encoder)
            .decoder(ClientBoundCleatLinkPacket::new)
            .consumerMainThread((clientBoundCleatLinkPacket, contextSupplier) -> clientBoundCleatLinkPacket.handle())
            .add();
        CHANNEL.messageBuilder(ServerBoundFlagVehicleForUpdatePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(ServerBoundFlagVehicleForUpdatePacket::encoder)
            .decoder(ServerBoundFlagVehicleForUpdatePacket::new)
            .consumerMainThread(ServerBoundFlagVehicleForUpdatePacket::handle)
            .add();
        CHANNEL.messageBuilder(ClientboundJukeboxStartMusicPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(ClientboundJukeboxStartMusicPacket::encoder)
            .decoder(ClientboundJukeboxStartMusicPacket::new)
            .consumerMainThread((clientboundJukeboxStartMusicPacket, contextSupplier) -> clientboundJukeboxStartMusicPacket.handle())
            .add();
        CHANNEL.messageBuilder(ClientboundJukeboxStopMusicPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
            .encoder(ClientboundJukeboxStopMusicPacket::encoder)
            .decoder(ClientboundJukeboxStopMusicPacket::new)
            .consumerMainThread((clientboundJukeboxStopMusicPacket, contextSupplier) -> clientboundJukeboxStopMusicPacket.handle())
            .add();
        CHANNEL.messageBuilder(ChartCourse.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(ChartCourse::write).decoder(ChartCourse::new)
            .consumerMainThread((msg, context) -> msg.apply(context.get().getSender()))
            .add();
        CHANNEL.messageBuilder(SailOrder.class, id++, NetworkDirection.PLAY_TO_SERVER)
            .encoder(SailOrder::write).decoder(SailOrder::new)
            .consumerMainThread((msg, context) -> msg.apply(context.get().getSender()))
            .add();
    }

    public static void sendSail(SailOrder order) {
        CHANNEL.sendToServer(order);
    }

    public static void sendCourse(ChartCourse course) {
        CHANNEL.sendToServer(course);
    }
}
