package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.commands.ShipNames;
import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.physics.HullBuoyancy;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.HullGrowth;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Coaster extends WoodenShip implements SidePassenger, ShipAssembly.Hull, HullGrowth.Owner, ShipHardware.Owner, WeatherDeck.Owner, HullCollision.Vessel {
    @Override public boolean swapHelm(net.minecraft.world.entity.LivingEntity next) { return seats.swapHelm(next); }
    @Override public void setCaptainRig(boolean underway, boolean anchor) {
        entityData.set(ANCHORED, anchor);
        entityData.set(SAIL_OPEN, underway);
        entityData.set(JIB_OPEN, underway);
    }

    public boolean seatAnimal(net.minecraft.world.entity.Mob mob) { return seats.seatAnimal(mob); }

    private static final EntityDataAccessor<Boolean> SAIL_OPEN = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> JIB_OPEN = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.BOOLEAN);
    private float previousJib;
    private float currentJib;
    private float previousSail;
    private float currentSail;
    private final SailingHelm sailingHelm = new SailingHelm();
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.INT);
    private final HullGrowth growth = new HullGrowth(this, GROWTH);
    private static final List<EntityDataAccessor<ItemStack>> MOUNTS = IntStream.range(0, 2)
        .mapToObj(i -> SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.ITEM_STACK)).toList();
    private static final EntityDataAccessor<net.minecraft.nbt.CompoundTag> POST = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> FAIRLEAD = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.INT);
    private final ShipHardware hardware = new ShipHardware(this, MOUNTS, POST, FAIRLEAD);
    public static final double YARD_OFFSET = -0.65;
    public static final float MODEL_Y = 1.05F;
    private static final List<EntityDataAccessor<ItemStack>> WEATHER = IntStream.range(0, 12)
        .mapToObj(i -> SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.ITEM_STACK)).toList();
    private final WeatherDeck weather = new WeatherDeck(this, WEATHER);
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "coaster");
    private static final HullCollision.Hull HULL = new HullCollision.Hull(3.1, 6.6, 1.3);
    public static final int STATION_COUNT = 8;
    public final DeckWalking deck;
    private static final EntityDataAccessor<CompoundTag> PLAYER_SEATS = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.COMPOUND_TAG);
    @Override boolean restorePilot(net.minecraft.world.entity.Mob npc) { return seats.board(npc,0); }
    private final DeckSeats seats = new DeckSeats(this, PLAYER_SEATS, 5);
    private final CabinEntrance[] keelTargets = new CabinEntrance[19];
    private final CabinEntrance[] targets = new CabinEntrance[9];
    private static final EntityDataAccessor<Boolean> DOOR = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> LEFT = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> RIGHT = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> SHELF_LEFT = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> SHELF_RIGHT = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> BED = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.ITEM_STACK);
    private static final List<EntityDataAccessor<ItemStack>> STATIONS = List.of(
        LEFT, RIGHT, SHELF_LEFT, SHELF_RIGHT, stationKey(), stationKey(), stationKey(), stationKey()
    );
    private final SimpleContainer[] cargo = IntStream.range(0, 8).mapToObj(i -> this.container(20 + i)).toArray(SimpleContainer[]::new);
    private static final EntityDataAccessor<Integer> ASSEMBLY = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.INT);
    private final ShipAssembly assembly = new ShipAssembly(this, this, ASSEMBLY, 20);
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ANCHORED = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> SAIL = SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.INT);
    public static final double BED_X = -1.65;
    public static final double BED_Z = -4.32;
    public static final double ROOF_HEIGHT = 4.924999952316284;
    private float previousRudder;
    private float rudder;
    private float oldDoor;
    private float currentDoor;

    public float jibDeployment(float partial) {
        return Mth.lerp(partial, this.previousJib, this.currentJib);
    }

    public boolean jibOpen() { return this.entityData.get(JIB_OPEN); }

    void toggleJib() {
        this.entityData.set(JIB_OPEN, !(Boolean)this.entityData.get(JIB_OPEN));
    }

    public boolean sailOpen() {
        return (Boolean)this.entityData.get(SAIL_OPEN);
    }

    void toggleAnchor(Player player) {
        this.entityData.set(ANCHORED, !this.anchored());
        player.displayClientMessage(Component.translatable(this.anchored() ? "ship.yblk_ships.anchor_down" : "ship.yblk_ships.anchor_up"), true);
    }

    void toggleSail() {
        this.entityData.set(SAIL_OPEN, !this.sailOpen());
    }

    public float sailDeployment(float partial) {
        return Mth.lerp(partial, this.previousSail, this.currentSail);
    }

    public boolean isControlledByLocalInstance() {
        return !this.level().isClientSide;
    }

    @Override
    public HullGrowth growth() {
        return this.growth;
    }

    @Override
    public ShipHardware hardware() {
        return this.hardware;
    }

    @Override
    public WeatherDeck weatherDeck() {
        return this.weather;
    }

    private static EntityDataAccessor<ItemStack> stationKey() {
        return SynchedEntityData.defineId(Coaster.class, EntityDataSerializers.ITEM_STACK);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SAIL_OPEN, false);
        builder.define(JIB_OPEN, false);
        builder.define(PLAYER_SEATS, new CompoundTag());
        builder.define(GROWTH, 0);
        builder.define(FAIRLEAD, 0);
        builder.define(POST, new net.minecraft.nbt.CompoundTag());

        for (EntityDataAccessor<ItemStack> mount : MOUNTS) {
            builder.define(mount, ItemStack.EMPTY);
        }

        for (EntityDataAccessor<ItemStack> key : WEATHER) {
            builder.define(key, ItemStack.EMPTY);
        }

        builder.define(DOOR, false);
        builder.define(SAIL, DyeColor.WHITE.getId());
        builder.define(ASSEMBLY, 8);
        builder.define(WOOD, VanillaWood.SPRUCE.ordinal());
        builder.define(ANCHORED, false);
        builder.define(BED, ItemStack.EMPTY);

        for (EntityDataAccessor<ItemStack> station : STATIONS) {
            builder.define(station, ItemStack.EMPTY);
        }
    }

    @Override
    public ShipAssembly assembly() {
        return this.assembly;
    }

    @Override
    public VanillaWood wood() {
        return VanillaWood.byIndex(this.entityData.get(WOOD));
    }

    public void setWood(VanillaWood wood) {
        this.entityData.set(WOOD, wood.ordinal());
    }

    public boolean anchored() {
        return (Boolean)this.entityData.get(ANCHORED);
    }

    @Override
    public DyeColor sail() {
        return DyeColor.byId((Integer)this.entityData.get(SAIL));
    }

    @Override
    public void setSail(DyeColor dye) {
        this.entityData.set(SAIL, dye.getId());
    }

    void openForCrew() {
        if (doorOpen()) return;
        this.entityData.set(DOOR, true);
        this.playSound(SoundEvents.WOODEN_DOOR_OPEN, 0.8F, 1.0F);
    }

    public boolean doorOpen() {
        return (Boolean)this.entityData.get(DOOR);
    }

    public ItemStack fitting(int slot) {
        return (ItemStack)this.entityData.get(STATIONS.get(slot));
    }

    public static double stationX(int slot) {
        return slot % 2 == 0 ? -1.75 : 1.75;
    }

    public static int stationFloor(int slot) {
        return (slot & 2) == 0 ? 22 : 44;
    }

    public static double stationZ(int slot) {
        return slot < 4 ? -4.96 : -4.13;
    }

    public static boolean berthSlot(int slot) {
        return slot == 0 || slot == 4;
    }

    public boolean berthAvailable() {
        return this.fitting(0).isEmpty() && this.fitting(4).isEmpty();
    }

    public ItemStack bed() {
        return (ItemStack)this.entityData.get(BED);
    }

    private Vec3 localPoint(double x, double y, double z) {
        return this.position().add(new Vec3(x, y, z).yRot(-this.getYRot() * (float) (Math.PI / 180.0)));
    }

    private InteractionResult useBed(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (this.bed().isEmpty()) {
            if (!this.berthAvailable() || !(held.getItem() instanceof BedItem) || !player.mayBuild()) {
                return InteractionResult.PASS;
            }

            this.entityData.set(BED, held.copyWithCount(1));
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }
        } else if ((Integer)this.entityData.get(SLEEPER) >= 0) {
            player.displayClientMessage(Component.translatable("block.minecraft.bed.occupied"), true);
        } else {
            if (!((held.getItem() instanceof AxeItem || held.is(net.minecraft.tags.ItemTags.PICKAXES) || held.is(net.minecraft.world.item.Items.SHEARS)) || held.isEmpty() && player.isShiftKeyDown()) || !player.mayBuild()) {
                if (held.isEmpty() && player instanceof ServerPlayer visitor) {
                    return this.restInBerth(visitor);
                }

                return InteractionResult.PASS;
            }

            this.spawnAtLocation(this.bed().copy());
            this.entityData.set(BED, ItemStack.EMPTY);
        }

        return InteractionResult.CONSUME;
    }

    @Override
    protected Vec3 pillow() {
        return this.localPoint(BED_X, this.floorHeight(BED_Z) + 0.56, BED_Z + .5);
    }

    @Override
    protected Vec3 berthExit() {
        return this.localPoint(0.53, this.floorHeight(-4.0) + 0.02, -4.0);
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 nearby = this.seats.exit(passenger);
        if (nearby != null) return nearby;
        for (double side : new double[]{0.875, -0.875}) {
            Vec3 landing = this.localPoint(side, this.floorHeight(-2.0) + 0.03, -2.0);
            AABB bounds = passenger.getBoundingBox().move(landing.subtract(passenger.position()));
            if (this.level().noCollision(passenger, bounds)) {
                return landing;
            }
        }

        return super.getDismountLocationForPassenger(passenger);
    }

    public double floorHeight(double z) {
        double height = z <= -2.625 ? 22.0 : (z <= -2.375 ? 19.0 : (z <= -2.125 ? 16.0 : 14.0));
        return 1.05F + height / 16.0;
    }

    public boolean onWalkableDeck(Vec3 pos) {
        double width = pos.z > 2.7 ? Math.max(0.18, 2.1 - (pos.z - 2.7) * 0.51) : 2.12;
        return Math.abs(pos.x) < width && pos.z > -5.42 && pos.z < 6.05;
    }

    private boolean blocked(Vec3 pos, Vec3 from) {
        if (!(from.z < -2.8) || !(Math.abs(pos.x) > 1.87) && !(pos.z < -5.12)) {
            if (!(pos.z < -2.56) || !(pos.z > -3.32) || this.doorOpen() && pos.x >= 0.55 && pos.x <= 1.19) {
                return Math.abs(pos.x) > 1.03 && pos.z < -3.48 ? true : !this.bed().isEmpty() && pos.x < BED_X + .59 && Math.abs(pos.z - BED_Z) < 1.29;
            } else {
                return true;
            }
        } else {
            return true;
        }
    }

    public boolean onCabinRoof(Vec3 local) {
        return local.z >= -5.6875 && local.z <= -2.75 && Math.abs(local.x) <= 2.2;
    }

    public Vec3 walk(Vec3 from, Vec3 delta) {
        if (from.y > 1.0) {
            Vec3 next = from.add(delta);
            double z = Math.max(next.z, -5.2);
            double x = z < -2.8875 ? Mth.clamp(next.x, -1.9000000000000001, 1.9000000000000001) : next.x;
            return new Vec3(x, next.y, z);
        } else {
            Vec3 across = from.add(delta.x, 0.0, 0.0);
            if (!this.onWalkableDeck(across) || this.blocked(across, from)) {
                across = from;
            }

            Vec3 next = across.add(0.0, 0.0, delta.z);
            return this.onWalkableDeck(next) && !this.blocked(next, across) ? next : across;
        }
    }

    private boolean boardDeck(ServerPlayer player) {
        Vec3 landing = this.position().add(new Vec3(0.875, this.floorHeight(-2.0) + 0.03, -2.0).yRot(-this.getYRot() * (float) (Math.PI / 180.0)));
        AABB bounds = player.getBoundingBox().move(landing.subtract(player.position()));
        if (!this.level().noCollision(player, bounds)) {
            return false;
        } else {
            player.stopRiding();
            player.teleportTo(player.serverLevel(), landing.x, landing.y, landing.z, this.getYRot() + 180.0F, 0.0F);
            player.setDeltaMovement(Vec3.ZERO);
            player.fallDistance = 0.0F;
            this.deck.acquire();
            return true;
        }
    }

    public LivingEntity getControllingPassenger() {
        return this.seats == null ? super.getControllingPassenger() : this.seats.pilot();
    }

    protected boolean canAddPassenger(Entity passenger) {
        if (deck.animals.walking(passenger)) return false;
        return this.assembly.ready() && this.getPassengers().size() < this.seats.capacity();
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (com.yab1oko.yblkships.drakkar.HullEquipment.use(this,player,hand))
            return InteractionResult.sidedSuccess(level().isClientSide);
        if (!this.assembly.ready()) {
            return this.assembly.build(player, hand);
        } else {
            InteractionResult painted = this.paintHull(player, hand);
            if (painted.consumesAction()) {
                return painted;
            } else if (this.repair(player, hand)) {
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            } else {
                InteractionResult cleaning = this.growth.shear(player, hand);
                if (cleaning.consumesAction()) {
                    return cleaning;
                } else if (player.getItemInHand(hand).is(Items.NAME_TAG)) {
                    return ShipNames.apply(this, player, hand);
                } else if (player.getItemInHand(hand).is(Items.LEAD)) {
                    InteractionResult mooring = this.hardware.useAimedCleat(player, hand);
                    if (mooring != InteractionResult.PASS) {
                        return mooring;
                    } else {
                        if (!this.level().isClientSide) {
                            this.toggleAnchor(player);
                        }

                        return InteractionResult.sidedSuccess(this.level().isClientSide);
                    }
                } else if (player.isSecondaryUseActive() && player.getItemInHand(hand).isEmpty()) {
                    return player instanceof ServerPlayer visitor && !this.boardDeck(visitor)
                        ? InteractionResult.PASS
                        : InteractionResult.sidedSuccess(this.level().isClientSide);
                } else {
                    return InteractionResult.PASS;
                }
            }
        }
    }

    InteractionResult useTarget(int role, Player player, InteractionHand hand) {
        if (role <= 0 || !berthSlot(role - 1) || this.bed().isEmpty() && !(player.getItemInHand(hand).getItem() instanceof BedItem)) {
            if (role == 0) {
                if (this.level() instanceof ServerLevel sea && player instanceof ServerPlayer visitor) {
                    if (player.isShiftKeyDown() && Cabins.hasRoom(sea, this)) {
                        Cabins.enter(visitor, this);
                    } else {
                        boolean belowDeck = player.getY() < this.getY() + this.floorHeight(-2.0) - 0.55;
                        if (belowDeck && !this.boardDeck(visitor)) {
                            return InteractionResult.PASS;
                        }

                        this.entityData.set(DOOR, belowDeck || !this.doorOpen());
                        this.playSound(this.doorOpen() ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, 0.8F, 1.0F);
                    }
                }
            } else {
                int slot = role - 1;
                EntityDataAccessor<ItemStack> key = STATIONS.get(slot);
                ItemStack held = player.getItemInHand(hand);
                ItemStack block = this.fitting(slot);
                if (block.isEmpty() && ShipStations.accepts(held) && player.mayBuild()) {
                    if (!this.level().isClientSide) {
                        this.faceStation(20 + slot, player);
                        this.entityData.set(key, this.installStation(20 + slot, player, held));
                    }
                } else {
                    if (!block.isEmpty() && this.rotateStation(20 + slot, player, hand)) {
                        return InteractionResult.sidedSuccess(this.level().isClientSide);
                    }

                    if (!block.isEmpty() && (held.getItem() instanceof AxeItem || held.is(net.minecraft.tags.ItemTags.PICKAXES) || held.is(net.minecraft.world.item.Items.SHEARS)) && player.mayBuild()) {
                        if (!this.level().isClientSide) {
                            liftStation(slot);
                        }
                    } else {
                        if (!this.level().isClientSide && this.useSpecialist(20 + slot, player, hand)) {
                            return InteractionResult.CONSUME;
                        }

                        if (block.isEmpty() || player.isSecondaryUseActive()) {
                            return InteractionResult.PASS;
                        }

                        if (!this.level().isClientSide) {
                            ShipStations.open(
                                this,
                                20 + slot,
                                player,
                                this.cargo[slot],
                                block,
                                viewer -> this.isAlive() && viewer.distanceToSqr(this) < 80.0 && this.fitting(slot) == block
                            );
                        }
                    }
                }
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide);
        } else {
            return this.useBed(player, hand);
        }
    }

    void liftStation(int slot) {
        if (fitting(slot).isEmpty()) return;
        spill(slot);
        entityData.set(STATIONS.get(slot),ItemStack.EMPTY);
    }

    private void spill(int slot) {
        this.dropStation(20 + slot, this.fitting(slot));
        Containers.dropContents(this.level(), this, this.cargo[slot]);
        this.cargo[slot].clearContent();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.isRemoved() && !this.level().isClientSide && this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            this.hardware.drop();
            this.weather.spill();

            for (int slot = 0; slot < this.cargo.length; slot++) {
                if (!salvageStation(20 + slot, fitting(slot), cargo[slot])) this.spill(slot);
            }

            if (!this.bed().isEmpty()) {
                this.spawnAtLocation(this.bed().copy());
            }
        }

        super.remove(reason);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        this.growth.save(compound);
        super.addAdditionalSaveData(compound);
        compound.putBoolean("SailOpen", this.sailOpen());
        compound.putBoolean("JibOpen", (Boolean)this.entityData.get(JIB_OPEN));
        compound.put("PlayerSeats", ((CompoundTag)this.entityData.get(PLAYER_SEATS)).copy());
        this.assembly.save(compound);
        this.hardware.save(compound);
        this.weather.save(compound);
        compound.putInt("SailColor", this.sail().getId());
        compound.putString("HullWood", this.wood().getSerializedName());
        compound.putBoolean("Anchored", this.anchored());
        compound.putBoolean("CabinDoorOpen", this.doorOpen());
        compound.put("CabinBed", this.bed().saveOptional(registryAccess()));

        for (int slot = 0; slot < this.cargo.length; slot++) {
            compound.put("Station" + slot, this.fitting(slot).saveOptional(registryAccess()));
            NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);

            for (int i = 0; i < items.size(); i++) {
                items.set(i, this.cargo[slot].getItem(i));
            }

            compound.put("CabinCargo" + slot, ContainerHelper.saveAllItems(new CompoundTag(), items, registryAccess()));
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.growth.load(compound);
        super.readAdditionalSaveData(compound);
        this.entityData.set(SAIL_OPEN, !compound.contains("SailOpen") || compound.getBoolean("SailOpen"));
        this.entityData.set(JIB_OPEN, compound.contains("JibOpen") ? compound.getBoolean("JibOpen") : this.sailOpen());
        this.currentJib = this.previousJib = this.entityData.get(JIB_OPEN) ? 1.0F : 0.0F;
        this.currentSail = this.previousSail = this.sailOpen() ? 1.0F : 0.0F;
        this.entityData.set(PLAYER_SEATS, compound.getCompound("PlayerSeats").copy());
        this.assembly.load(compound);
        this.hardware.load(compound);
        this.weather.load(compound);
        this.setSail(DyeColor.byId(compound.getInt("SailColor")));
        this.setWood(VanillaWood.SPRUCE);

        for (VanillaWood wood : VanillaWood.values()) {
            if (wood.getSerializedName().equals(compound.getString("HullWood"))) {
                this.setWood(wood);
            }
        }

        this.entityData.set(ANCHORED, compound.getBoolean("Anchored"));
        if (compound.contains("CoasterHold") && !compound.contains("DeckFitting4")) {
            this.weather.restoreCoasterHold(compound.getCompound("CoasterHold"));
        }

        this.entityData.set(DOOR, compound.getBoolean("CabinDoorOpen"));
        this.entityData.set(BED, com.yab1oko.yblkships.ShipStacks.read(registryAccess(), compound.getCompound("CabinBed")));

        for (int slot = 0; slot < this.cargo.length; slot++) {
            this.entityData.set(STATIONS.get(slot), com.yab1oko.yblkships.ShipStacks.read(registryAccess(), compound.getCompound("Station" + slot)));
            NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
            com.yab1oko.yblkships.ShipStacks.loadCargo(compound.getCompound("CabinCargo" + slot), items, registryAccess());

            for (int i = 0; i < items.size(); i++) {
                this.cargo[slot].setItem(i, (ItemStack)items.get(i));
            }
        }
    }

    public float doorAngle(float partial) {
        return Mth.lerp(partial, this.oldDoor, this.currentDoor);
    }

    @Override
    void furlSails() {
        this.entityData.set(SAIL_OPEN, false);
        this.entityData.set(JIB_OPEN, false);
    }

    @Override
    public void tick() {
        if (!this.assembly.ready()) {
            this.baseTick();
        } else {
            this.growth.tick();
            float heading = this.getYRot();
            this.previousSail = this.currentSail;
            this.currentSail = Mth.approach(this.currentSail, this.sailOpen() ? 1.0F : 0.0F, 0.016666668F);
            this.previousJib = this.currentJib;
            this.currentJib = Mth.approach(this.currentJib, this.entityData.get(JIB_OPEN) ? 1.0F : 0.0F, 0.016666668F);
            this.sailingHelm.advance(this, false, 0.82F * this.currentSail + 0.18F * this.currentJib, this.anchorHolding(), HULL.halfLength());
            HullBuoyancy.apply(this);
            super.tick();
            if(isRemoved())return;
            this.hardware.tick();
            if(level() instanceof ServerLevel ocean) Boarding.tick(this,ocean);
            this.oldDoor = this.currentDoor;
            this.currentDoor = Mth.approach(this.currentDoor, this.doorOpen() ? 1.0F : 0.0F, 0.16F);
            if (this.level() instanceof ServerLevel sea) {
                for (int role = 0; role < this.targets.length; role++) {
                    CabinEntrance target = this.targets[role];
                    if (target != null && !target.isRemoved()) {
                        target.follow(this, role);
                    } else {
                        EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(CabinEntrance.ID);
                        if (type.create(sea) instanceof CabinEntrance created) {
                            created.follow(this, role);
                            if (sea.addFreshEntity(created)) {
                                this.targets[role] = created;
                            }
                        }
                    }
                }

                for (int i = 0; i < this.keelTargets.length; i++) {
                    int row = i / 3;
                    double z = -4.9 + row * 1.72;
                    double side = row == 0 ? 1.22 : (row >= 5 ? 0.8 : 1.65);
                    double x = i == 18 ? 0.0 : (i % 3 - 1) * side;
                    this.keelTargets[i] = CabinEntrance.keel(sea, this, this.keelTargets[i], new Vec3(x, 0.13 + 0.1 * Math.abs(x), z));
                }

                this.weather.tick(sea);
                this.seats.update(sea);
                this.deck.acquire();
                this.deck.advance();
                Cabins.track(this, sea);
            }

            if (this.level().isClientSide) {
                this.previousRudder = this.rudder;
                float steering = Mth.wrapDegrees(this.getYRot() - heading);
                this.rudder = Mth.approach(this.rudder, Mth.clamp(steering * 9.0F, -26.0F, 26.0F), 4.0F);
            }
        }
    }

    public float rudderAngle(float partialTick) {
        return Mth.lerp(partialTick, this.previousRudder, this.rudder);
    }

    public Coaster(EntityType<? extends Boat> type, Level level, DeckWalking.Sync sync) {
        super(type, level);
        this.deck = new DeckWalking(this, sync);
    }

    @Override
    public HullCollision.Hull hull() {
        return HULL;
    }

    public void move(MoverType type, Vec3 pos) {
        if (type == MoverType.SELF && this.hardware != null) {
            pos = this.hardware.constrain(pos);
        }

        if (type == MoverType.SELF && this.anchorHolding()) {
            pos = new Vec3(0.0, pos.y, 0.0);
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        }

        if ((type == MoverType.SELF || type == MoverType.PLAYER) && pos.horizontalDistanceSqr() > 0.0) {
            double t = HullCollision.moveFraction(this, HULL, pos, 0.0F);
            pos = this.clipMotion(pos, t);
        }

        super.move(type, pos);
    }

    protected void positionRider(Entity passenger, MoveFunction callback) {
        Vec3 crossing=Boarding.position(this,passenger);
        if(crossing!=null) {
            callback.accept(passenger,crossing.x,crossing.y,crossing.z);
            return;
        }
        Vec3 sideSeat = this.seats.sidePosition(passenger);
        if (sideSeat != null) {
            callback.accept(passenger, sideSeat.x, sideSeat.y, sideSeat.z);
            return;
        }
        int seat = this.seats.index(passenger);
        Vec3 local = (seat <= 0 ? new Vec3(0.0, 4.924999952316284, -4.5) : this.weather.point(seat - 1)).yRot(-this.getYRot() * (float) (Math.PI / 180.0));
        callback.accept(passenger, this.getX() + local.x, this.getY() + local.y + (-passenger.getVehicleAttachmentPoint(this).y), this.getZ() + local.z);
    }

    boolean takeRound(net.minecraft.world.item.Item round) {
        for (SimpleContainer bin:cargo) for(int i=0;i<bin.getContainerSize();i++) {
            if(bin.getItem(i).is(round))return !bin.removeItem(i,1).isEmpty();
        }
        return weatherDeck().takeRound(round);
    }

    boolean seatsOccupied(int gun) { return seats.occupied(gun); }

    boolean boardGun(Player player, int gun) {
        return this.seats.boardGun(player, gun);
    }

    @Override
    public boolean isSidePassenger(Entity rider) {
        return rider.getVehicle() == this && seats.sidePosition(rider) != null;
    }

    @Override
    public void onPassengerTurned(Entity rider) {
        if (!isSidePassenger(rider)) super.onPassengerTurned(rider);
    }
}
