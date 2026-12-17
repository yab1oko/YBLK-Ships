package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.wind.Wind;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.registries.DeferredRegister;

import net.neoforged.neoforge.registries.NeoForgeRegistries.Keys;

public final class YblkShipsEntityDataSerializers {
    public static final DeferredRegister<EntityDataSerializer<?>> ENTITY_DATA_SERIALIZERS = DeferredRegister.create(Keys.ENTITY_DATA_SERIALIZERS, "yblk_ships");
    private static final net.minecraft.network.codec.StreamCodec<FriendlyByteBuf,DyeColor> DYES =
        net.minecraft.network.codec.StreamCodec.of(FriendlyByteBuf::writeEnum,buf->buf.readEnum(DyeColor.class));
    public static final Supplier<EntityDataSerializer<DyeColor>> DYE_COLOR = register("dye_color",()->EntityDataSerializer.forValueType(DYES));
    public static final Supplier<EntityDataSerializer<Optional<DyeColor>>> OPTIONAL_DYE_COLOR = register("optional_dye_color",
        ()->EntityDataSerializer.forValueType(DYES.apply(net.minecraft.network.codec.ByteBufCodecs::optional)));
    public static final Supplier<EntityDataSerializer<Wind>> WIND = register("wind", () -> EntityDataSerializer.forValueType(
        net.minecraft.network.codec.StreamCodec.of((buf,wind)->{
            buf.writeFloat(wind.speed);
            buf.writeFloat(wind.angle);
        },buf->new Wind(buf.readFloat(),buf.readFloat()))));

    private static <T extends EntityDataSerializer<?>> java.util.function.Supplier<T> register(String name, Supplier<T> dataSerializer) {
        return ENTITY_DATA_SERIALIZERS.register(name, dataSerializer);
    }
}
