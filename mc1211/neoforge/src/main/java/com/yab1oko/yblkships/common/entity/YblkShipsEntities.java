package com.yab1oko.yblkships.common.entity;

import com.yab1oko.yblkships.common.entity.vehicle.RowboatEntity;
import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.AnchorEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.ColliderEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.ConstructionEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.MastEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.SailSwitchEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.VehiclePart;
import com.yab1oko.yblkships.common.entity.vehiclehelper.WindlassSwitchEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.BarrelCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.BlastFurnaceCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.BrewingStandCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.ChestCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.EnderChestCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.FurnaceCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.JukeboxCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.NoteBlockCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.ShulkerBoxCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.SmokerCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.crafting.CartographyTableCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.crafting.CraftingTableCompartment;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.crafting.GrindstoneCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.crafting.LoomCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.crafting.SmithingTableCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.crafting.StonecutterCompartmentEntity;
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
import com.yab1oko.yblkships.util.YblkShipsTags;
import com.yab1oko.yblkships.util.CommonHelper;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.EnumMap;
import java.util.Locale;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;


public final class YblkShipsEntities {
    public static final int LARGE_VEHICLE_TRACKING = 20;
    public static final int VEHICLE_HELPER_TRACKING = 21;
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
    public static final EnumMap<VanillaWood, java.util.function.Supplier<EntityType<RowboatEntity>>> ROWBOATS = !Boolean.getBoolean("yblkships.testLegacyHulls")
        ? new EnumMap<>(VanillaWood.class)
        : CommonHelper.mapOfKeys(
            VanillaWood.class,
            vanillaWood -> registerRowboat(vanillaWood, Builder.of((entityType, level) -> new RowboatEntity(entityType, level, vanillaWood), MobCategory.MISC))
        );
    public static final EnumMap<VanillaWood, java.util.function.Supplier<EntityType<SloopEntity>>> SLOOPS = !Boolean.getBoolean("yblkships.testLegacyHulls")
        ? new EnumMap<>(VanillaWood.class)
        : CommonHelper.mapOfKeys(
            VanillaWood.class,
            vanillaWood -> registerSloop(vanillaWood, Builder.of((entityType, level) -> new SloopEntity(entityType, level, vanillaWood), MobCategory.MISC))
        );
    public static final EnumMap<VanillaWood, java.util.function.Supplier<EntityType<SloopBuild>>> SLOOPS_UNDER_CONSTRUCTION = CommonHelper.mapOfKeys(
        VanillaWood.class,
        vanillaWood -> registerSloopConstruction(
            vanillaWood, Builder.of((entityType, level) -> new SloopBuild(entityType, level, vanillaWood), MobCategory.MISC)
        )
    );
    public static final java.util.function.Supplier<CompartmentType<EmptyCompartmentEntity>> EMPTY_COMPARTMENT_ENTITY = registerCompartment(
        "compartment_empty", CompartmentType.Builder.createBasic(EmptyCompartmentEntity::new)
    );
    public static final java.util.function.Supplier<CompartmentType<BlockCompartmentEntity>> BLOCK_COMPARTMENT_ENTITY = registerCompartment(
        "compartment_block", CompartmentType.Builder.of(BlockCompartmentEntity::new, BlockCompartmentEntity::new)
    );
    public static final java.util.function.Supplier<CompartmentType<BarrelCompartmentEntity>> BARREL_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_barrel", CompartmentType.Builder.of(BarrelCompartmentEntity::new, BarrelCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.BARREL)
    );
    public static final java.util.function.Supplier<CompartmentType<ChestCompartmentEntity>> CHEST_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_chest", CompartmentType.Builder.of(ChestCompartmentEntity::new, ChestCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.CHEST)
    );
    public static final java.util.function.Supplier<CompartmentType<EnderChestCompartmentEntity>> ENDER_CHEST_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_ender_chest", CompartmentType.Builder.createBasic(EnderChestCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.ENDER_CHEST)
    );
    public static final java.util.function.Supplier<CompartmentType<ShulkerBoxCompartmentEntity>> SHULKER_BOX_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_shulker_box", CompartmentType.Builder.of(ShulkerBoxCompartmentEntity::new, ShulkerBoxCompartmentEntity::new)),
        itemStack -> itemStack.is(YblkShipsTags.Items.SHULKER_BOXES)
    );
    public static final java.util.function.Supplier<CompartmentType<FurnaceCompartmentEntity>> FURNACE_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_furnace", CompartmentType.Builder.of(FurnaceCompartmentEntity::new, FurnaceCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.FURNACE)
    );
    public static final java.util.function.Supplier<CompartmentType<BlastFurnaceCompartmentEntity>> BLAST_FURNACE_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_blast_furnace", CompartmentType.Builder.of(BlastFurnaceCompartmentEntity::new, BlastFurnaceCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.BLAST_FURNACE)
    );
    public static final java.util.function.Supplier<CompartmentType<SmokerCompartmentEntity>> SMOKER_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_smoker", CompartmentType.Builder.of(SmokerCompartmentEntity::new, SmokerCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.SMOKER)
    );
    public static final java.util.function.Supplier<CompartmentType<BrewingStandCompartmentEntity>> BREWING_STAND_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_brewing_stand", CompartmentType.Builder.of(BrewingStandCompartmentEntity::new, BrewingStandCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.BREWING_STAND)
    );
    public static final java.util.function.Supplier<CompartmentType<CraftingTableCompartment>> WORKBENCH_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_crafting_table", CompartmentType.Builder.of(CraftingTableCompartment::new, CraftingTableCompartment::new)),
        itemStack -> itemStack.is(YblkShipsTags.Items.CRAFTING_TABLES)
    );
    public static final java.util.function.Supplier<CompartmentType<StonecutterCompartmentEntity>> STONECUTTER_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_stonecutter", CompartmentType.Builder.of(StonecutterCompartmentEntity::new, StonecutterCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.STONECUTTER)
    );
    public static final java.util.function.Supplier<CompartmentType<CartographyTableCompartmentEntity>> CARTOGRAPHY_TABLE_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment(
            "compartment_cartography_table", CompartmentType.Builder.of(CartographyTableCompartmentEntity::new, CartographyTableCompartmentEntity::new)
        ),
        itemStack -> itemStack.is(Items.CARTOGRAPHY_TABLE)
    );
    public static final java.util.function.Supplier<CompartmentType<SmithingTableCompartmentEntity>> SMITHING_TABLE_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_smithing_table", CompartmentType.Builder.of(SmithingTableCompartmentEntity::new, SmithingTableCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.SMITHING_TABLE)
    );
    public static final java.util.function.Supplier<CompartmentType<GrindstoneCompartmentEntity>> GRINDSTONE_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_grindstone", CompartmentType.Builder.of(GrindstoneCompartmentEntity::new, GrindstoneCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.GRINDSTONE)
    );
    public static final java.util.function.Supplier<CompartmentType<LoomCompartmentEntity>> LOOM_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_loom", CompartmentType.Builder.of(LoomCompartmentEntity::new, LoomCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.LOOM)
    );
    public static final java.util.function.Supplier<CompartmentType<NoteBlockCompartmentEntity>> NOTE_BLOCK_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_note_block", CompartmentType.Builder.of(NoteBlockCompartmentEntity::new, NoteBlockCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.NOTE_BLOCK)
    );
    public static final java.util.function.Supplier<CompartmentType<JukeboxCompartmentEntity>> JUKEBOX_COMPARTMENT_ENTITY = CompartmentType.register(
        registerCompartment("compartment_jukebox", CompartmentType.Builder.of(JukeboxCompartmentEntity::new, JukeboxCompartmentEntity::new)),
        itemStack -> itemStack.is(Items.JUKEBOX)
    );
    public static final java.util.function.Supplier<EntityType<VehiclePart>> VEHICLE_PART = register(
        "vehicle_part", Builder.of(VehiclePart::new, MobCategory.MISC).sized(0.0F, 0.0F).setTrackingRange(21).noSummon().fireImmune()
    );
    public static final java.util.function.Supplier<EntityType<CleatEntity>> VEHICLE_CLEAT_ENTITY = register(
        "vehicle_cleat", Builder.of(CleatEntity::new, MobCategory.MISC).sized(0.4F, 0.2F).setTrackingRange(21).noSummon().fireImmune()
    );
    public static final java.util.function.Supplier<EntityType<ColliderEntity>> VEHICLE_COLLIDER_ENTITY = register(
        "vehicle_collider", Builder.of(ColliderEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).noSummon().fireImmune()
    );
    public static final java.util.function.Supplier<EntityType<SailSwitchEntity>> SAIL_SWITCH_ENTITY = register(
        "vehicle_switch_sail", Builder.of(SailSwitchEntity::new, MobCategory.MISC).sized(0.8F, 0.8F).noSummon().fireImmune()
    );
    public static final java.util.function.Supplier<EntityType<AnchorEntity>> ANCHOR_ENTITY = register(
        "vehicle_anchor", Builder.of(AnchorEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).clientTrackingRange(21).noSummon().fireImmune()
    );
    public static final java.util.function.Supplier<EntityType<ConstructionEntity>> CONSTRUCTION_ENTITY = register(
        "vehicle_construction", Builder.of(ConstructionEntity::new, MobCategory.MISC).sized(1.0F, 1.0F).clientTrackingRange(21).noSummon().fireImmune()
    );
    public static final java.util.function.Supplier<EntityType<WindlassSwitchEntity>> WINDLASS_SWITCH_ENTITY = register(
        "vehicle_switch_windlass", Builder.of(WindlassSwitchEntity::new, MobCategory.MISC).sized(0.8F, 0.8F).setTrackingRange(21).noSummon().fireImmune()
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
    public static final java.util.function.Supplier<EntityType<MastEntity>> MAST_ENTITY = register(
        "vehicle_mast", Builder.of(MastEntity::new, MobCategory.MISC).sized(0.3F, 8.79375F).setTrackingRange(21).noSummon().fireImmune()
    );

    private static <E extends RowboatEntity> java.util.function.Supplier<EntityType<E>> registerRowboat(VanillaWood vanillaWood, Builder<E> builder) {
        return register("rowboat/" + vanillaWood.getSerializedName(), builder.sized(1.875F, 0.625F));
    }

    private static <E extends SloopEntity> java.util.function.Supplier<EntityType<E>> registerSloop(VanillaWood vanillaWood, Builder<E> builder) {
        return register("sloop/" + vanillaWood.getSerializedName(), builder.sized(3.0F, 0.75F).setTrackingRange(20));
    }

    private static <E extends SloopBuild> java.util.function.Supplier<EntityType<E>> registerSloopConstruction(VanillaWood vanillaWood, Builder<E> builder) {
        return register("sloop_construction/" + vanillaWood.getSerializedName(), builder.sized(4.0F, 0.75F).setTrackingRange(20).fireImmune().noSummon());
    }

    private static <E extends AbstractCompartmentEntity> java.util.function.Supplier<CompartmentType<E>> registerCompartment(String name, CompartmentType.Builder<E> builder) {
        return register(name, builder.sized(0.6F, 0.7F).fireImmune().noSummon(), true);
    }

    private static <E extends AbstractCompartmentEntity> java.util.function.Supplier<CompartmentType<E>> register(
        String name, CompartmentType.Builder<E> builder, boolean serialize
    ) {
        String id = name.toLowerCase(Locale.ROOT);
        return ENTITY_TYPES.register(id, () -> {
            if (!serialize) {
                builder.noSave();
            }

            return builder.build("yblk_ships:" + id);
        });
    }

    private static <E extends Entity> java.util.function.Supplier<EntityType<E>> register(String name, Builder<E> builder) {
        return register(name, builder, true);
    }

    private static <E extends Entity> java.util.function.Supplier<EntityType<E>> register(String name, Builder<E> builder, boolean serialize) {
        String id = name.toLowerCase(Locale.ROOT);
        return ENTITY_TYPES.register(id, () -> {
            if (!serialize) {
                builder.noSave();
            }

            return builder.build("yblk_ships:" + id);
        });
    }
}
