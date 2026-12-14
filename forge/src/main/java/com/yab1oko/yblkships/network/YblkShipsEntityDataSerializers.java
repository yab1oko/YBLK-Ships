package com.yab1oko.yblkships.network;

import com.yab1oko.yblkships.wind.Wind;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.world.item.DyeColor;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.ForgeRegistries.Keys;

public final class YblkShipsEntityDataSerializers {
    public static final DeferredRegister<EntityDataSerializer<?>> ENTITY_DATA_SERIALIZERS = DeferredRegister.create(Keys.ENTITY_DATA_SERIALIZERS, "yblk_ships");
    public static final RegistryObject<EntityDataSerializer<DyeColor>> DYE_COLOR = register("dye_color", () -> EntityDataSerializer.simpleEnum(DyeColor.class));
    public static final RegistryObject<EntityDataSerializer<Optional<DyeColor>>> OPTIONAL_DYE_COLOR = register(
        "optional_dye_color",
        () -> EntityDataSerializer.optional(FriendlyByteBuf::writeEnum, friendlyByteBuf -> (DyeColor)friendlyByteBuf.readEnum(DyeColor.class))
    );
    public static final RegistryObject<EntityDataSerializer<Wind>> WIND = register("", () -> EntityDataSerializer.simple((friendlyByteBuf, windVector) -> {
        friendlyByteBuf.writeFloat(windVector.speed);
        friendlyByteBuf.writeFloat(windVector.angle);
    }, friendlyByteBuf -> new Wind(friendlyByteBuf.readFloat(), friendlyByteBuf.readFloat())));

    private static <T extends EntityDataSerializer<?>> RegistryObject<T> register(String name, Supplier<T> dataSerializer) {
        return ENTITY_DATA_SERIALIZERS.register(name, dataSerializer);
    }
}
