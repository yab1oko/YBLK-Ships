package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.SailingOptions;
import com.yab1oko.yblkships.physics.WindField;
import com.yab1oko.yblkships.util.ClientHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(
    modid = "yblk_ships"
)
public record WindUpdate(ResourceLocation dimension, float speed, float yaw, int flags, int interval) {
    WindUpdate(FriendlyByteBuf in) {
        this(in.readResourceLocation(), in.readFloat(), in.readFloat(), in.readUnsignedByte(), in.readVarInt());
    }

    void write(FriendlyByteBuf out) {
        out.writeResourceLocation(this.dimension);
        out.writeFloat(this.speed);
        out.writeFloat(this.yaw);
        out.writeByte(this.flags);
        out.writeVarInt(this.interval);
    }

    void receive() {
        Level level = ClientHelper.getLevel();
        if (level != null && this.dimension.equals(level.dimension().location())) {
            DimensionWind.receive(level, new WindField(this.speed, this.yaw), this.flags, this.interval);
        }
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level
            && level.getGameTime() % SailingOptions.current().windSyncTicks() == 0L
            && !level.players().isEmpty()) {
            WindField sample = DimensionWind.sample(level);
            PacketHandler.send(
                level,
                new WindUpdate(level.dimension().location(), sample.speed(), sample.yaw(), DimensionWind.flags(), SailingOptions.current().windSyncTicks())
            );
        }
    }
}
