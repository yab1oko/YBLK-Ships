package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.drakkar.SailMenu;
import com.yab1oko.yblkships.drakkar.ShotEffects;

import com.yab1oko.yblkships.drakkar.ChartCourse;
import com.yab1oko.yblkships.drakkar.SailOrder;
import com.yab1oko.yblkships.commands.CrewManifest;
import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.commands.SpawnShips;
import com.yab1oko.yblkships.common.block.AngledBoatFrameBlock;
import com.yab1oko.yblkships.common.block.AngledWoodenBoatFrameBlock;
import com.yab1oko.yblkships.common.block.CleatBlock;
import com.yab1oko.yblkships.common.block.FlatBoatFrameBlock;
import com.yab1oko.yblkships.common.block.FlatWoodenBoatFrameBlock;
import com.yab1oko.yblkships.common.block.OarlockBlock;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.Cabins;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.SailingOptions;
import com.yab1oko.yblkships.physics.WindField;
import com.yab1oko.yblkships.rowboat.RaiderSloop;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.shipyard.BuildCosts;
import com.yab1oko.yblkships.shipyard.DeckWork;
import com.yab1oko.yblkships.shipyard.SloopBuild;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents.AfterDeath;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.EndWorldTick;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.itemgroup.v1.FabricItemGroup;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents.ModifyEntries;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.vehicle.Boat.Type;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.item.Item.Properties;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.Vec3;

public final class FabricShips implements ModInitializer {
    static final Item CANNONBALL = new Item(new Properties().stacksTo(16));
    static final Item CANNON = new Item(new Properties().stacksTo(1));
    static EntityType<com.yab1oko.yblkships.drakkar.WreckChest> wreckChest;
    static EntityType<Cannonball> projectile;
    static final ResourceLocation WIND = new ResourceLocation("yblk_ships", "wind");
    static final ResourceLocation HAUL = new ResourceLocation("yblk_ships", "haul");
    static final ResourceLocation DECK = new ResourceLocation("yblk_ships", "deck");
    static final ResourceLocation SAIL_ORDER = new ResourceLocation("yblk_ships", "sail_order");
    static final ResourceLocation COURSE = new ResourceLocation("yblk_ships", "chart_course");
    static final ResourceLocation DECK_INPUT = new ResourceLocation("yblk_ships", "deck_input");
    static final ResourceLocation INPUT = new ResourceLocation("yblk_ships", "input");
    static final ResourceLocation GUN_AIM = new ResourceLocation("yblk_ships", "gun_aim");
    static final Map<String, EntityType<SailingShip>> TYPES = new LinkedHashMap<>();
    static final EnumMap<VanillaWood, EntityType<SloopBuild>> SLOOP_BUILDS = new EnumMap<>(VanillaWood.class);
    static EntityType<CabinEntrance> cabinEntrance;
    static EntityType<Brig> brig;
    static EntityType<Brig> raiderBrig;
    static EntityType<Coaster> coaster;
    static EntityType<YblkRowboat> dinghy;
    static EntityType<RaiderSloop> raidSloop;
    static EntityType<YblkRowboat> sailingSloop;
    static EntityType<FishingLaunch> fishingLaunch;
    static EntityType<Drakkar> drakkar;

    static Item oar() {
        return (Item)BuiltInRegistries.ITEM.get(new ResourceLocation("yblk_ships", "oar"));
    }

    public void onInitialize() {
        SailMenu.type=new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerType<>(SailMenu::new);
        Registry.register(BuiltInRegistries.MENU,SailMenu.ID,SailMenu.type);
        DeckWork.broadcastHaul = (player, hand, station) -> {
            FriendlyByteBuf packet = PacketByteBufs.create();
            packet.writeVarInt(station);
            packet.writeVarInt(player.getId()).writeBoolean(hand == net.minecraft.world.InteractionHand.MAIN_HAND);
            ServerPlayNetworking.send(player, HAUL, packet);
            for (ServerPlayer viewer : PlayerLookup.tracking(player)) {
                if (viewer != player) ServerPlayNetworking.send(viewer, HAUL, packet);
            }
        };
        ServerLivingEntityEvents.AFTER_DEATH.register((AfterDeath)(mob, source) -> CrewManifest.died(mob));
        Registry.register(BuiltInRegistries.SOUND_EVENT, ShotEffects.REPORT_ID, ShotEffects.REPORT);
        Registry.register(BuiltInRegistries.SOUND_EVENT, ShotEffects.HAMMER_ID, ShotEffects.HAMMER);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, ShotEffects.BURST_ID, ShotEffects.BURST);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, ShotEffects.SMOKE_ID, ShotEffects.SHOT_SMOKE);
        Registry.register(BuiltInRegistries.RECIPE_TYPE, BuildCosts.TYPE_ID, BuildCosts.TYPE);
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, BuildCosts.TYPE_ID, BuildCosts.SERIALIZER);
        SailingOptions.load(FabricLoader.getInstance().getConfigDir());
        wreckChest = Registry.register(BuiltInRegistries.ENTITY_TYPE, com.yab1oko.yblkships.drakkar.WreckChest.ID,
            FabricEntityTypeBuilder.<com.yab1oko.yblkships.drakkar.WreckChest>create(MobCategory.MISC,
                com.yab1oko.yblkships.drakkar.WreckChest::new).dimensions(EntityDimensions.fixed(.9F, .9F))
                .trackRangeChunks(10).fireImmune().disableSummon().build());
        dinghy = (EntityType<YblkRowboat>)Registry.register(BuiltInRegistries.ENTITY_TYPE, YblkRowboat.ID, YblkRowboat.type());
        raidSloop = (EntityType<RaiderSloop>)Registry.register(BuiltInRegistries.ENTITY_TYPE, RaiderSloop.RAID_ID, RaiderSloop.raidType());
        sailingSloop = (EntityType<YblkRowboat>)Registry.register(BuiltInRegistries.ENTITY_TYPE, YblkRowboat.SLOOP, YblkRowboat.sloopType());
        cabinEntrance = (EntityType<CabinEntrance>)Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            CabinEntrance.ID,
            Builder.of(CabinEntrance::new, MobCategory.MISC)
                .sized(1.25F, 2.375F)
                .noSave()
                .noSummon()
                .clientTrackingRange(20)
                .updateInterval(1)
                .build(CabinEntrance.ID.toString())
        );
        UseBlockCallback.EVENT.register((UseBlockCallback)(player, world, hand, hit) -> Cabins.useExit(player, hit.getBlockPos()));
        brig = brigType("brig");
        raiderBrig = brigType("raider_brig");
        coaster = (EntityType<Coaster>)Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Coaster.ID,
            FabricEntityTypeBuilder.<Coaster>create(MobCategory.MISC, (typex, level) -> new Coaster(typex, level, FabricShips::syncDeck))
                .dimensions(EntityDimensions.fixed(5.2F, 0.75F))
                .trackRangeChunks(20)
                .trackedUpdateRate(1)
                .build()
        );
        fishingLaunch = (EntityType<FishingLaunch>)Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            FishingLaunch.ID,
            FabricEntityTypeBuilder.<FishingLaunch>create(MobCategory.MISC, (typex, level) -> new FishingLaunch(typex, level, FabricShips::syncDeck))
                .dimensions(EntityDimensions.fixed(1.95F, 0.95F))
                .trackRangeChunks(12)
                .trackedUpdateRate(1)
                .build()
        );
        drakkar = (EntityType<Drakkar>)Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            Drakkar.ID,
            FabricEntityTypeBuilder.<Drakkar>create(MobCategory.MISC, (typex, level) -> new Drakkar(typex, level, FabricShips::syncDeck))
                .dimensions(EntityDimensions.fixed(3.12F, 1.05F))
                .trackRangeChunks(20)
                .trackedUpdateRate(1)
                .build()
        );

        for (VanillaWood woodx : VanillaWood.values()) {
            ResourceLocation id = new ResourceLocation("yblk_ships", "sloop_construction/" + woodx.getSerializedName());
            EntityType<SloopBuild> type = FabricEntityTypeBuilder.<SloopBuild>create(MobCategory.MISC, (t, l) -> new SloopBuild(t, l, woodx))
                .dimensions(EntityDimensions.scalable(3.0F, 1.0F))
                .trackRangeChunks(20)
                .trackedUpdateRate(1)
                .build();
            SLOOP_BUILDS.put(woodx, (EntityType<SloopBuild>)Registry.register(BuiltInRegistries.ENTITY_TYPE, id, type));
        }

        for (String hull : Boolean.getBoolean("yblkships.testLegacyHulls") ? new String[]{"rowboat", "sloop"} : new String[0]) {
            for (String woodx : new String[]{"oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "bamboo", "crimson", "warped"}) {
                String path = hull + "/" + woodx;
                ResourceLocation id = new ResourceLocation("yblk_ships", path);
                EntityType<SailingShip> type = FabricEntityTypeBuilder.<SailingShip>create(MobCategory.MISC, (t, l) -> new SailingShip(t, l, hull, woodx))
                    .dimensions(EntityDimensions.scalable(hull.equals("sloop") ? 3.0F : 1.875F, 0.75F))
                    .trackRangeChunks(20)
                    .trackedUpdateRate(1)
                    .build();
                TYPES.put(path, (EntityType<SailingShip>)Registry.register(BuiltInRegistries.ENTITY_TYPE, id, type));
            }
        }

        net.minecraft.world.level.block.state.BlockBehaviour.Properties frameProps = net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(
                Blocks.STRIPPED_OAK_WOOD
            )
            .instabreak()
            .noOcclusion()
            .sound(SoundType.SCAFFOLDING);
        registerBlock("watercraft_frame_angled", new AngledBoatFrameBlock(frameProps), true);
        registerBlock(
            "watercraft_frame_full",
            new com.yab1oko.yblkships.common.block.FrameTimber(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.STRIPPED_OAK_WOOD).noOcclusion()),
            true
        );
        registerBlock("watercraft_frame_flat", new FlatBoatFrameBlock(frameProps), true);
        registerBlock("cleat", new CleatBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).noOcclusion()), true);
        registerBlock("oarlock", new OarlockBlock(net.minecraft.world.level.block.state.BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).noOcclusion()), true);

        for (VanillaWood woodx : VanillaWood.values()) {
            registerBlock("wood/watercraft_frame/angled/" + woodx.getSerializedName(), new AngledWoodenBoatFrameBlock(woodx, frameProps), false);
            registerBlock("wood/watercraft_frame/flat/" + woodx.getSerializedName(), new FlatWoodenBoatFrameBlock(woodx, frameProps), false);
        }

        VanillaWood.registerFrames();
        DockLines.register();

        Registry.register(BuiltInRegistries.ITEM, new ResourceLocation("yblk_ships", "cannon"), CANNON);

        for (String id : new String[]{"barnacle", "barnacle_cluster"}) {
            Registry.register(BuiltInRegistries.ITEM, new ResourceLocation("yblk_ships", id), new Item(new Properties()));
        }

        Registry.register(BuiltInRegistries.ITEM, new ResourceLocation("yblk_ships", "cannonball"), CANNONBALL);
        projectile = (EntityType<Cannonball>)Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            new ResourceLocation("yblk_ships", "cannonball"),
            FabricEntityTypeBuilder.create(MobCategory.MISC, Cannonball::new)
                .dimensions(EntityDimensions.fixed(0.3F, 0.3F))
                .trackRangeChunks(8)
                .trackedUpdateRate(1)
                .build()
        );

        for (String item : new String[]{"shipwright_hammer", "ship_wheel", "anchor", "oar"}) {
            Registry.register(BuiltInRegistries.ITEM, new ResourceLocation("yblk_ships", item), new Item(new Properties().stacksTo(1)));
        }

        CommandRegistrationCallback.EVENT
            .register(
                (CommandRegistrationCallback)(dispatcher, registry, environment) -> SpawnShips.register(
                    dispatcher, level -> dinghy.create(level), level -> sailingSloop.create(level), level -> raidSloop.create(level)
                )
            );
        ServerTickEvents.END_WORLD_TICK.register((EndWorldTick)level -> {
            DeckWork.tick(level);
            RaiderShips.encounterTick(level, l -> raidSloop.create(l));
            if (level.getGameTime() % SailingOptions.current().windSyncTicks() == 0L && !level.players().isEmpty()) {
                WindField wind = DimensionWind.sample(level);
                FriendlyByteBuf data = PacketByteBufs.create();
                data.writeResourceLocation(level.dimension().location()).writeFloat(wind.speed()).writeFloat(wind.yaw());
                data.writeByte(DimensionWind.flags());
                data.writeVarInt(SailingOptions.current().windSyncTicks());

                for (ServerPlayer player : level.players()) {
                    ServerPlayNetworking.send(player, WIND, data);
                }
            }
        });
        CreativeModeTab group = FabricItemGroup.builder()
            .title(Component.translatable("creativetab.yblk_ships_tab"))
            .icon(() -> new ItemStack((ItemLike)BuiltInRegistries.ITEM.get(new ResourceLocation("yblk_ships", "ship_wheel"))))
            .displayItems(
                (parameters, items) -> {
                    for (String idx : new String[]{
                        "shipwright_hammer",
                        "ship_wheel",
                        "watercraft_frame_full",
                        "watercraft_frame_flat",
                        "watercraft_frame_angled",
                        "oarlock",
                        "oar",
                        "cleat",
                        "anchor",
                        "cannon",
                        "cannonball",
                        "barnacle",
                        "barnacle_cluster"
                    }) {
                        items.accept((ItemLike)BuiltInRegistries.ITEM.get(new ResourceLocation("yblk_ships", idx)));
                    }
                }
            )
            .build();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, new ResourceLocation("yblk_ships", "ships"), group);
        ServerPlayNetworking.registerGlobalReceiver(SAIL_ORDER, (server, player, handler, buffer, response) -> {
            SailOrder order = new SailOrder(buffer);
            server.execute(() -> order.apply(player));
        });
        ServerPlayNetworking.registerGlobalReceiver(COURSE, (server, player, handler, buffer, response) -> {
            ChartCourse course = new ChartCourse(buffer);
            server.execute(() -> course.apply(player));
        });
        ServerPlayNetworking.registerGlobalReceiver(DECK_INPUT, (server, player, handler, buffer, response) -> {
            int idx = buffer.readVarInt();
            int keys = buffer.readUnsignedByte() & 31;
            server.execute(() -> {
                if (player.level().getEntity(idx) instanceof SailingShip ship) {
                    ship.deck.input(player, keys);
                } else if (player.level().getEntity(idx) instanceof FishingLaunch launch) {
                    launch.deck.input(player, keys);
                } else if (player.level().getEntity(idx) instanceof Drakkar d) {
                    d.deck.input(player, keys);
                } else if (player.level().getEntity(idx) instanceof Brig brig) {
                    brig.deck.input(player, keys);
                } else if (player.level().getEntity(idx) instanceof Coaster coaster) {
                    coaster.deck.input(player, keys);
                } else if (player.level().getEntity(idx) instanceof com.yab1oko.yblkships.rowboat.YblkRowboat skiff) {
                    skiff.deck.input(player, keys);
                }
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(GUN_AIM, (server, player, handler, buffer, response) -> {
            int aimedShip = buffer.readVarInt();
            int gun = buffer.readByte();
            int action = buffer.readByte();
            int elevation = buffer.readByte();
            int traverse = buffer.readByte();
            int powder = buffer.readByte();
            server.execute(() -> {
                if (player.level().getEntity(aimedShip) instanceof ShipHardware.Owner owner) {
                    owner.hardware().gunCommand(player, gun, action, elevation, traverse, powder);
                }
            });
        });
        ServerPlayNetworking.registerGlobalReceiver(INPUT, (server, player, handler, buffer, response) -> {
            int shipId = buffer.readVarInt();
            int keys = buffer.readUnsignedByte();
            server.execute(() -> {
                if (player.getVehicle() instanceof SailingShip ship && ship.getId() == shipId && ship.pilot() == player) {
                    ship.input(keys);
                }
            });
        });
    }

    private static void registerBlock(String path, Block block, boolean item) {
        ResourceLocation id = new ResourceLocation("yblk_ships", path);
        Registry.register(BuiltInRegistries.BLOCK, id, block);
        if (item) {
            Registry.register(BuiltInRegistries.ITEM, id, new BlockItem(block, new Properties()));
        }
    }

    private static EntityType<Brig> brigType(String name) {
        return (EntityType<Brig>)Registry.register(
            BuiltInRegistries.ENTITY_TYPE,
            new ResourceLocation("yblk_ships", name),
            FabricEntityTypeBuilder.<Brig>create(MobCategory.MISC, (type, level) -> new Brig(type, level, FabricShips::syncDeck))
                .dimensions(EntityDimensions.fixed(6.6F, 1.25F))
                .trackRangeChunks(20)
                .trackedUpdateRate(1)
                .build()
        );
    }

    public static void syncDeck(Entity player, Entity ship, Vec3 local, float lift) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(player.getId());
        buf.writeVarInt(ship.getId());
        buf.writeBoolean(local != null);
        if (local != null) {
            buf.writeDouble(local.x);
            buf.writeDouble(local.z);
            buf.writeDouble(local.y);
            buf.writeFloat(lift);
        }

        if (player instanceof ServerPlayer rider) ServerPlayNetworking.send(rider, DECK, buf);

        for (ServerPlayer viewer : PlayerLookup.tracking(player)) {
            if (viewer != player) {
                ServerPlayNetworking.send(viewer, DECK, buf);
            }
        }
    }
}
