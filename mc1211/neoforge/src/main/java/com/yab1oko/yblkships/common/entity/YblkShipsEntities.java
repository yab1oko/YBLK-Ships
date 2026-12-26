package com.yab1oko.yblkships.common.entity;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.network.DeckPose;
import com.yab1oko.yblkships.network.PacketHandler;
import com.yab1oko.yblkships.rowboat.RaiderSloop;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.shipyard.SloopBuild;
import com.yab1oko.yblkships.util.CommonHelper;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.EnumMap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;

public final class YblkShipsEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, "yblk_ships");
    public static final java.util.function.Supplier<EntityType<CabinEntrance>> CABIN_ENTRANCE = ENTITY_TYPES.register(
        "cabin_entrance",
        () -> Builder.of(CabinEntrance::new, MobCategory.MISC)
            .sized(1.25F, 2.375F)
            .noSave()
            .noSummon()
            .clientTrackingRange(20)
            .updateInterval(1)
            .build(CabinEntrance.ID.toString())
    );
    public static final java.util.function.Supplier<EntityType<YblkRowboat>> DINGHY = ENTITY_TYPES.register(YblkRowboat.ID.getPath(), YblkRowboat::type);
    public static final java.util.function.Supplier<EntityType<RaiderSloop>> RAIDER_SLOOP = ENTITY_TYPES.register("raider_sloop", RaiderSloop::raidType);
    public static final java.util.function.Supplier<EntityType<YblkRowboat>> SAILING_SLOOP = ENTITY_TYPES.register(YblkRowboat.SLOOP.getPath(), YblkRowboat::sloopType);
    public static final java.util.function.Supplier<EntityType<Brig>> BRIG = ENTITY_TYPES.register(
        "brig",
        () -> Builder.<Brig>of(
                (type, level) -> new Brig(
                    type,
                    level,
                    (player, ship, local, lift) -> PacketHandler.send(
                        player, new DeckPose(player.getId(), ship.getId(), local, lift)
                    )
                ),
                MobCategory.MISC
            )
            .sized(6.6F, 1.25F)
            .clientTrackingRange(20)
            .updateInterval(1)
            .build(Brig.ID.toString())
    );
    public static final java.util.function.Supplier<EntityType<Brig>> RAIDER_BRIG = ENTITY_TYPES.register(
        "raider_brig",
        () -> Builder.<Brig>of(
                (type, level) -> new Brig(
                    type,
                    level,
                    (player, ship, local, lift) -> PacketHandler.send(
                        player, new DeckPose(player.getId(), ship.getId(), local, lift)
                    )
                ),
                MobCategory.MISC
            )
            .sized(6.6F, 1.25F)
            .clientTrackingRange(20)
            .updateInterval(1)
            .build(Brig.RAIDER_ID.toString())
    );
    public static final java.util.function.Supplier<EntityType<Coaster>> COASTER = ENTITY_TYPES.register(
        "coaster",
        () -> Builder.<Coaster>of(
                (type, level) -> new Coaster(
                    type,
                    level,
                    (player, ship, local, lift) -> PacketHandler.send(
                        player, new DeckPose(player.getId(), ship.getId(), local, lift)
                    )
                ),
                MobCategory.MISC
            )
            .sized(5.2F, 0.75F)
            .clientTrackingRange(20)
            .updateInterval(1)
            .build(Coaster.ID.toString())
    );
    public static final java.util.function.Supplier<EntityType<FishingLaunch>> FISHING_LAUNCH = ENTITY_TYPES.register(
        "fishing_launch",
        () -> Builder.<FishingLaunch>of(
                (type, level) -> new FishingLaunch(
                    type,
                    level,
                    (player, ship, local, lift) -> PacketHandler.send(
                        player, new DeckPose(player.getId(), ship.getId(), local, lift)
                    )
                ),
                MobCategory.MISC
            )
            .sized(1.95F, 0.95F)
            .clientTrackingRange(12)
            .updateInterval(1)
            .build("yblk_ships:fishing_launch")
    );
    public static final java.util.function.Supplier<EntityType<Drakkar>> DRAKKAR = ENTITY_TYPES.register(
        "drakkar",
        () -> Builder.<Drakkar>of(
                (type, level) -> new Drakkar(
                    type,
                    level,
                    (player, ship, local, lift) -> PacketHandler.send(
                        player, new DeckPose(player.getId(), ship.getId(), local, lift)
                    )
                ),
                MobCategory.MISC
            )
            .sized(3.12F, 1.05F)
            .clientTrackingRange(20)
            .updateInterval(1)
            .build(Drakkar.ID.toString())
    );
    public static final EnumMap<VanillaWood, java.util.function.Supplier<EntityType<SloopBuild>>> SLOOPS_UNDER_CONSTRUCTION = CommonHelper.mapOfKeys(
        VanillaWood.class,
        vanillaWood -> registerSloopConstruction(
            vanillaWood, Builder.of((entityType, level) -> new SloopBuild(entityType, level, vanillaWood), MobCategory.MISC)
        )
    );
    public static final java.util.function.Supplier<EntityType<com.yab1oko.yblkships.drakkar.WreckChest>> WRECK_CHEST = register(
        "wreck_chest", com.yab1oko.yblkships.drakkar.WreckChest.builder());
    public static final java.util.function.Supplier<EntityType<CannonballEntity>> CANNONBALL_ENTITY = register(
        "cannonball",
        Builder.<CannonballEntity>of(CannonballEntity::new, MobCategory.MISC)
            .sized(0.5F, 0.5F)
            .setTrackingRange(32)
            .clientTrackingRange(32)
            .setShouldReceiveVelocityUpdates(true)
            .fireImmune()
    );
    public static final java.util.function.Supplier<EntityType<CannonEntity>> CANNON_ENTITY = register(
        "cannon", Builder.of(CannonEntity::new, MobCategory.MISC).sized(0.8F, 0.8F).fireImmune()
    );
    private static <E extends SloopBuild> java.util.function.Supplier<EntityType<E>> registerSloopConstruction(VanillaWood vanillaWood, Builder<E> builder) {
        return register("sloop_construction/" + vanillaWood.getSerializedName(), builder.sized(4.0F, 0.75F).setTrackingRange(20).fireImmune().noSummon());
    }

    private static <E extends Entity> java.util.function.Supplier<EntityType<E>> register(String name, Builder<E> builder) {
        return ENTITY_TYPES.register(name, () -> builder.build("yblk_ships:" + name));
    }
}
