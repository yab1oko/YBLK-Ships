package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.drakkar.ChartCourse;
import com.yab1oko.yblkships.drakkar.SailOrder;
import com.yab1oko.yblkships.client.ForgeDeckAvatars;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

public final class PacketHandler {
    public enum Server { INSTANCE }
    private record Haul(int actor, boolean main, int station) {}
    private record Message<T>(Type<Message<T>> type,T body) implements CustomPacketPayload {}
    private static final Map<Class<?>,Function<Object,CustomPacketPayload>> ENCODERS=new HashMap<>();

    public static void send(Object target,Object message) {
        var payload=ENCODERS.get(message.getClass()).apply(message);
        if (target==Server.INSTANCE) PacketDistributor.sendToServer(payload);
        else if (target instanceof ServerLevel level) PacketDistributor.sendToPlayersInDimension(level,payload);
        else PacketDistributor.sendToPlayersTrackingEntityAndSelf((Entity)target,payload);
    }

    private static <T> void bind(RegisterPayloadHandlersEvent event, String key, Class<T> cls,boolean serverbound,
                                 BiConsumer<T,RegistryFriendlyByteBuf> writer,Function<RegistryFriendlyByteBuf,T> reader,
                                 BiConsumer<T,IPayloadContext> handler) {
        var type=new CustomPacketPayload.Type<Message<T>>(ResourceLocation.fromNamespaceAndPath("yblk_ships",key));
        StreamCodec<RegistryFriendlyByteBuf,Message<T>> codec=StreamCodec.of(
                (out,msg)->writer.accept(msg.body,out),in->new Message<>(type,reader.apply(in)));
        var registrar=event.registrar("1");
        if(serverbound) registrar.playToServer(type,codec,(msg,context)->handler.accept(msg.body,context));
        else registrar.playToClient(type,codec,(msg,context)->handler.accept(msg.body,context));
        ENCODERS.put(cls,o->new Message<>(type,cls.cast(o)));
    }

    public static void init(IEventBus bus) {
        com.yab1oko.yblkships.shipyard.DeckWork.broadcastHaul = (player, hand, station) ->
            send(player,new Haul(player.getId(), hand == net.minecraft.world.InteractionHand.MAIN_HAND, station));
        bus.addListener(PacketHandler::register);
    }

    private static void register(RegisterPayloadHandlersEvent event) {
        bind(event,"haul",Haul.class,false,(msg,out)->{
            out.writeVarInt(msg.actor());
            out.writeBoolean(msg.main());
            out.writeVarInt(msg.station());
        },in -> new Haul(in.readVarInt(),in.readBoolean(),in.readVarInt()),
            (msg,ctx)->com.yab1oko.yblkships.client.HaulAnimation.begin(msg.actor(),msg.main(),msg.station()));
        bind(event,"deck_keys",DeckKeys.class,true,DeckKeys::write,DeckKeys::new,(msg,ctx)->msg.apply((ServerPlayer)ctx.player()));
        bind(event,"deck_pose",DeckPose.class,false,DeckPose::write,DeckPose::new,(msg,ctx)->ForgeDeckAvatars.receive(msg));
        bind(event,"wind",WindUpdate.class,false,WindUpdate::write,WindUpdate::new,(msg,ctx)->msg.receive());
        bind(event,"gun_aim",GunAim.class,true,GunAim::write,GunAim::new,(msg,ctx)->msg.apply((ServerPlayer)ctx.player()));
        bind(event,"course",ChartCourse.class,true,ChartCourse::write,ChartCourse::new,(msg,ctx)->msg.apply((ServerPlayer)ctx.player()));
        bind(event,"sail",SailOrder.class,true,SailOrder::write,SailOrder::new,(msg,ctx)->msg.apply((ServerPlayer)ctx.player()));
        bind(event,"station",ServerboundCompartmentInputPacket.class,true,ServerboundCompartmentInputPacket::encoder,ServerboundCompartmentInputPacket::new,(msg,ctx)->msg.handle(()->ctx));
        bind(event,"pick_station",ServerBoundPickCompartmentPacket.class,true,ServerBoundPickCompartmentPacket::encoder,ServerBoundPickCompartmentPacket::new,(msg,ctx)->msg.handle(()->ctx));
        bind(event,"resync",ServerBoundFlagVehicleForUpdatePacket.class,true,ServerBoundFlagVehicleForUpdatePacket::encoder,ServerBoundFlagVehicleForUpdatePacket::new,(msg,ctx)->msg.handle(()->ctx));
        bind(event,"cleat",ClientBoundCleatLinkPacket.class,false,ClientBoundCleatLinkPacket::encoder,ClientBoundCleatLinkPacket::new,(msg,ctx)->msg.handle());
        bind(event,"music",ClientboundJukeboxStartMusicPacket.class,false,ClientboundJukeboxStartMusicPacket::encoder,ClientboundJukeboxStartMusicPacket::new,(msg,ctx)->msg.handle());
        bind(event,"stop_music",ClientboundJukeboxStopMusicPacket.class,false,ClientboundJukeboxStopMusicPacket::encoder,ClientboundJukeboxStopMusicPacket::new,(msg,ctx)->msg.handle());
    }
    public static void sendSail(SailOrder order) { send(Server.INSTANCE,order); }
    public static void sendCourse(ChartCourse course) { send(Server.INSTANCE,course); }
}
