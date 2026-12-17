package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.drakkar.ChartCourse;
import com.yab1oko.yblkships.drakkar.SailOrder;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

record ShipPayload<T>(Type<ShipPayload<T>> type,T body) implements CustomPacketPayload {
    record Keys(int ship,int flags) {}
    record Aim(int ship,int gun,int action,int elevation,int traverse,int powder) {}
    record Wind(ResourceLocation dimension,float speed,float yaw,int flags,int interval) {}
    record Haul(int station,int actor,boolean main) {}
    record Deck(int walker,int ship,Vec3 local,float lift) {}

    static final Type<ShipPayload<Wind>> WIND = id("wind");
    static final Type<ShipPayload<Haul>> HAUL = id("haul");
    static final Type<ShipPayload<Deck>> DECK = id("deck");
    static final Type<ShipPayload<SailOrder>> SAIL_ORDER = id("sail_order");
    static final Type<ShipPayload<ChartCourse>> COURSE = id("chart_course");
    static final Type<ShipPayload<Keys>> DECK_INPUT = id("deck_input");
    static final Type<ShipPayload<Keys>> INPUT = id("input");
    static final Type<ShipPayload<Aim>> GUN_AIM = id("gun_aim");

    private static <T> Type<ShipPayload<T>> id(String key) {
        return new Type<>(ResourceLocation.fromNamespaceAndPath("yblk_ships",key));
    }
    static void register() {
        var c2s=PayloadTypeRegistry.playC2S();
        var s2c=PayloadTypeRegistry.playS2C();
        c2s.register(SAIL_ORDER,StreamCodec.of((buf,p)->p.body.write(buf),
                buf->new ShipPayload<>(SAIL_ORDER,new SailOrder(buf))));
        c2s.register(COURSE,StreamCodec.of((buf,p)->p.body.write(buf),
                buf->new ShipPayload<>(COURSE,new ChartCourse(buf))));
        for (var channel : java.util.List.of(INPUT,DECK_INPUT)) {
            c2s.register(channel,StreamCodec.of((buf,p)->buf.writeVarInt(p.body.ship).writeByte(p.body.flags),
                    buf->new ShipPayload<>(channel,new Keys(buf.readVarInt(),buf.readUnsignedByte()))));
        }
        c2s.register(GUN_AIM,StreamCodec.of((buf,p)->{
            Aim a=p.body;
            buf.writeVarInt(a.ship).writeByte(a.gun).writeByte(a.action).writeByte(a.elevation).writeByte(a.traverse).writeByte(a.powder);
        },buf->new ShipPayload<>(GUN_AIM,new Aim(buf.readVarInt(),buf.readByte(),buf.readByte(),buf.readByte(),buf.readByte(),buf.readByte()))));
        s2c.register(HAUL,StreamCodec.of((buf,p)->{
            buf.writeVarInt(p.body.station).writeVarInt(p.body.actor).writeBoolean(p.body.main);
        },buf->new ShipPayload<>(HAUL,new Haul(buf.readVarInt(),buf.readVarInt(),buf.readBoolean()))));
        s2c.register(WIND,StreamCodec.of((buf,p)->{
            Wind w=p.body;
            buf.writeResourceLocation(w.dimension).writeFloat(w.speed).writeFloat(w.yaw).writeByte(w.flags);
            buf.writeVarInt(w.interval);
        },buf->new ShipPayload<>(WIND,new Wind(buf.readResourceLocation(),buf.readFloat(),buf.readFloat(),buf.readUnsignedByte(),buf.readVarInt()))));
        s2c.register(DECK,StreamCodec.of((buf,p)->{
            Deck d=p.body;
            buf.writeVarInt(d.walker).writeVarInt(d.ship).writeBoolean(d.local!=null);
            if(d.local!=null) buf.writeDouble(d.local.x).writeDouble(d.local.y).writeDouble(d.local.z).writeFloat(d.lift);
        },buf->{
            int walker=buf.readVarInt(), ship=buf.readVarInt();
            Vec3 local=buf.readBoolean()?new Vec3(buf.readDouble(),buf.readDouble(),buf.readDouble()):null;
            return new ShipPayload<>(DECK,new Deck(walker,ship,local,local==null?0:buf.readFloat()));
        }));
    }
}
