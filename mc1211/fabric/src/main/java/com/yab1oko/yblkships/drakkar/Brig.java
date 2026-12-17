package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.commands.CrewManifest;
import com.yab1oko.yblkships.commands.RaiderPatrol;
import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.commands.ShipNames;
import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.physics.HullBuoyancy;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.HullGrowth;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.List;
import java.util.stream.IntStream;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Brig
    extends WoodenShip
    implements SidePassenger, ShipAssembly.Hull,
    HullGrowth.Owner,
    ShipHardware.Owner,
    WeatherDeck.Owner,
    HullCollision.Vessel,
    RaiderShips.Vessel {
    @Override public boolean swapHelm(net.minecraft.world.entity.LivingEntity next) { return seats.swapHelm(next); }
    @Override public void setCaptainRig(boolean underway, boolean anchor) {
        entityData.set(ANCHOR, anchor);
        entityData.set(SAIL_OPEN, underway);
        entityData.set(JIB_OPEN, underway);
    }

    public boolean seatAnimal(net.minecraft.world.entity.Mob mob) { return seats.seatAnimal(mob); }

    private static final EntityDataAccessor<Boolean> SAIL_OPEN = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> JIB_OPEN = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.BOOLEAN);
    private float previousJib;
    private float currentJib;
    private float previousSail;
    private float currentSail;
    private final SailingHelm sailingHelm = new SailingHelm();
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.INT);
    private final HullGrowth growth = new HullGrowth(this, GROWTH);
    private static final List<EntityDataAccessor<ItemStack>> MOUNTS = IntStream.range(0, 6)
        .mapToObj(i -> SynchedEntityData.defineId(Brig.class, EntityDataSerializers.ITEM_STACK)).toList();
    private static final EntityDataAccessor<net.minecraft.nbt.CompoundTag> POST = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> FAIRLEAD = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.INT);
    private final ShipHardware hardware = new ShipHardware(this, MOUNTS, POST, FAIRLEAD);
    private static final List<EntityDataAccessor<ItemStack>> WEATHER = IntStream.range(0, 22)
        .mapToObj(i -> SynchedEntityData.defineId(Brig.class, EntityDataSerializers.ITEM_STACK)).toList();
    private final WeatherDeck weather = new WeatherDeck(this, WEATHER);
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "brig");
    public static final ResourceLocation RAIDER_ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "raider_brig");
    private static final HullCollision.Hull HULL = new HullCollision.Hull(3.35, 9.65, 1.15);
    private static final EntityDataAccessor<CompoundTag> CREW_SEATS = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.COMPOUND_TAG);
    private static final String[] STATIONS = new String[]{
        "yblk_ships.captain",
        "yblk_ships.port_gunner",
        "yblk_ships.starboard_gunner",
        "yblk_ships.swordsman",
        "yblk_ships.crossbowman",
        "yblk_ships.cabin_officer"
    };
    private static final EntityDataAccessor<Integer> ASSEMBLY = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.INT);
    private final ShipAssembly assembly = new ShipAssembly(this, this, ASSEMBLY, 25);
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> SAIL = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ANCHOR = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.BOOLEAN);
    private final RaiderShips.Broadside broadside = new RaiderShips.Broadside();
    private final RaiderPatrol patrol = new RaiderPatrol();

    public boolean closingOn(Brig target) {
        return patrol.closingOn(target);
    }
    public final DeckWalking deck;
    private boolean raidStocked;
    private final SimpleContainer hold = new SimpleContainer(27);
    public static final Vec3 BERTH = new Vec3(-1.57, 1.75, -7.95);
    private static final EntityDataAccessor<Boolean> DOOR = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> PLAYER_SEATS = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> CREW_ROLL = SynchedEntityData.defineId(Brig.class, EntityDataSerializers.INT);
    private final CrewRoll encounter = new CrewRoll();

    public int crewRoll() { return entityData.get(CREW_ROLL); }
    void crewRoll(int counts) { entityData.set(CREW_ROLL, counts); }
    @Override boolean restorePilot(net.minecraft.world.entity.Mob npc) { return seats.board(npc,0); }
    private final DeckSeats seats = new DeckSeats(this, PLAYER_SEATS, 5);
    private final CabinEntrance[] controls = new CabinEntrance[3];
    private float oldDoor;
    private float currentDoor;
    public static final double ROOF_HEIGHT = 4.25;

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
        this.entityData.set(ANCHOR, !this.anchored());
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

    @Override
    public ShipAssembly assembly() {
        return this.assembly;
    }

    public Brig(EntityType<? extends Boat> type, Level level, DeckWalking.Sync sync) {
        super(type, level);
        this.deck = new DeckWalking(this, sync);
    }

    @Override
    protected Vec3 pillow() {
        return this.local(BERTH.x, BERTH.y + 0.5625, BERTH.z + 0.5);
    }

    @Override
    protected Vec3 berthExit() {
        return this.local(0.3, BERTH.y + 0.025, BERTH.z);
    }

    public static Brig create(ServerLevel level, boolean raider) {
        return (Brig)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(raider ? RAIDER_ID : ID)).create(level);
    }

    @Override public float strengthMultiplier() {
        return raider() ? 2.5F : (ironBow() ? 1.25F : 1F);
    }

    public boolean raider() {
        return BuiltInRegistries.ENTITY_TYPE.getKey(this.getType()).equals(RAIDER_ID);
    }

    @Override
    public HullCollision.Hull hull() {
        return HULL;
    }

    public boolean doorOpen() {
        return (Boolean)this.entityData.get(DOOR);
    }

    InteractionResult toggleDoor() {
        EntityDataAccessor<Boolean> key = DOOR;
        this.entityData.set(key, !(Boolean)this.entityData.get(key));
        this.playSound(this.entityData.get(key) ? SoundEvents.WOODEN_DOOR_OPEN : SoundEvents.WOODEN_DOOR_CLOSE, 0.8F, 1.0F);
        return InteractionResult.CONSUME;
    }

    public boolean anchored() {
        return (Boolean)this.entityData.get(ANCHOR);
    }

    @Override
    public VanillaWood wood() {
        return VanillaWood.byIndex(this.entityData.get(WOOD));
    }

    public void setWood(VanillaWood wood) {
        this.entityData.set(WOOD, wood.ordinal());
    }

    @Override
    public void setSail(DyeColor color) {
        this.entityData.set(SAIL, color.getId());
    }

    @Override
    public DyeColor sail() {
        return DyeColor.byId((Integer)this.entityData.get(SAIL));
    }

    public DyeColor paint() {
        return DyeColor.byId((Integer)this.entityData.get(PAINT));
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SAIL_OPEN, this.raider());
        builder.define(JIB_OPEN, this.raider());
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

        builder.define(CREW_SEATS, new CompoundTag());
        builder.define(CREW_ROLL, 0);
        builder.define(ASSEMBLY, 8);
        builder.define(WOOD, VanillaWood.OAK.ordinal());
        builder.define(SAIL, DyeColor.WHITE.getId());
        builder.define(PAINT, DyeColor.CYAN.getId());
        builder.define(ANCHOR, false);
        builder.define(DOOR, false);
    }

    public InteractionResult interactAt(Player player, Vec3 vec, InteractionHand hand) {
        if(ShipRepair.begin(this,player,hand))return InteractionResult.sidedSuccess(level().isClientSide);
        if (HullEquipment.fitting(player,hand) && HullEquipment.use(this,player,hand))
            return InteractionResult.sidedSuccess(level().isClientSide);
        if (HullLivery.tool(player.getItemInHand(hand))) return interact(player, hand);
        if (this.assembly.ready() && !player.isSpectator() && vec.y >= 1.2) {
            float angle = this.getYRot() * (float) (Math.PI / 180.0);
            Vec3 eye = player.getEyePosition().subtract(this.position()).yRot(angle);
            int slot = this.weather.pickThroughGrating(eye, player.getLookAngle().yRot(angle));
            if (slot >= 0 && HullSight.clear(this, player.getEyePosition(),
                    position().add(weather.point(slot).add(0,.45,0).yRot(-angle)),false)) {
                return this.level().isClientSide ? InteractionResult.SUCCESS : this.weather.use(slot, player, hand);
            }
        }

        return super.interactAt(player, vec, hand);
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (com.yab1oko.yblkships.drakkar.HullEquipment.use(this,player,hand))
            return InteractionResult.sidedSuccess(level().isClientSide);
        if (!this.assembly.ready()) {
            return this.assembly.build(player, hand);
        } else if (this.repair(player, hand)) {
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        } else {
            InteractionResult cleaning = this.growth.shear(player, hand);
            if (cleaning.consumesAction()) {
                return cleaning;
            } else if (player.getItemInHand(hand).is(Items.NAME_TAG)) {
                return ShipNames.apply(this, player, hand);
            } else {
                ItemStack held = player.getItemInHand(hand);
                if (this.raider()) {
                    return InteractionResult.sidedSuccess(this.level().isClientSide);
                } else if (held.is(Items.LEAD)) {
                    if (!this.level().isClientSide) {
                        this.entityData.set(ANCHOR, !this.anchored());
                        player.displayClientMessage(Component.translatable(this.anchored() ? "ship.yblk_ships.anchor_down" : "ship.yblk_ships.anchor_up"), true);
                    }

                    return InteractionResult.sidedSuccess(this.level().isClientSide);
                } else if (held.is(Items.WATER_BUCKET)) {
                    return player.getOffhandItem().is(Items.BRUSH)
                        ? HullLivery.apply(this, PAINT, player, hand, DyeColor.CYAN.getId())
                        : paintHull(player, hand);
                } else if (held.getItem() instanceof DyeItem dye) {
                    if (!player.isSecondaryUseActive()) {
                        if (player.getOffhandItem().is(Items.BRUSH))
                            return HullLivery.apply(this, PAINT, player, hand);
                        return this.paintHull(player, hand);
                    } else {
                        EntityDataAccessor<Integer> channel = SAIL;
                        if (!this.level().isClientSide && (Integer)this.entityData.get(channel) != dye.getDyeColor().getId()) {
                            this.entityData.set(channel, dye.getDyeColor().getId());
                            if (!player.getAbilities().instabuild) {
                                held.shrink(1);
                            }
                        }

                        return InteractionResult.sidedSuccess(this.level().isClientSide);
                    }
                } else if (player.isSecondaryUseActive() && held.isEmpty()) {
                    if (!this.level().isClientSide) {
                        Vec3 landing = this.local(0.0, 1.3, 1.0);
                        player.teleportTo(landing.x, landing.y, landing.z);
                    }

                    return InteractionResult.sidedSuccess(this.level().isClientSide);
                } else {
                    return InteractionResult.PASS;
                }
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
        if (level().isClientSide) {
            oldTurn=filteredTurn;
            float change=tickCount<2 ? 0 : Mth.wrapDegrees(getYRot()-previousYaw);
            filteredTurn+=.22F*(Mth.clamp(change,-3.6F,3.6F)-filteredTurn);
            previousYaw=getYRot();
        }
        if (!this.assembly.ready()) {
            this.baseTick();
        } else {
            this.growth.tick();
            this.previousJib = this.currentJib;
            this.currentJib = Mth.approach(this.currentJib, this.entityData.get(JIB_OPEN) ? 1.0F : 0.0F, 0.016666668F);
            this.previousSail = this.currentSail;
            this.currentSail = Mth.approach(this.currentSail, this.sailOpen() ? 1.0F : 0.0F, 0.016666668F);
            if (!this.raider()) {
                this.sailingHelm.advance(this, false, 0.8F * this.currentSail + 0.2F * this.currentJib, this.anchorHolding(), HULL.halfLength());
            }

            HullBuoyancy.apply(this);
            super.tick();
            if(isRemoved())return;
            this.hardware.tick();
            this.oldDoor = this.currentDoor;
            this.currentDoor = Mth.approach(this.currentDoor, this.doorOpen() ? 1.0F : 0.0F, 0.16F);
            if (this.level() instanceof ServerLevel sea) {
                if (this.raider()) {
                    if (!this.raidStocked && RaiderShips.isRaid(this)) {
                        this.weather.stockRaid(sea);
                        this.weather.inheritCargo(this.hold);
                        this.raidStocked = true;
                    }

                    var wind = com.yab1oko.yblkships.physics.DimensionWind.sample(sea, blockPosition());
                    setSheetAngle(Mth.clamp(Mth.sin((wind.yaw() - getYRot()) * Mth.DEG_TO_RAD) * wind.speed() * 42F, -40F, 40F));
                    this.broadside.tick(sea, this, this);
                }

                this.weather.tick(sea);
                if (!this.raider()) {
                    this.seats.update(sea);
                    Boarding.tick(this,sea);
                    encounter.tick(this,sea);
                }

                for (int i = 0; i < (raider() ? 1 : this.controls.length); i++) {
                    if (this.controls[i] != null && !this.controls[i].isRemoved()) {
                        this.controls[i].followBrig(this, i);
                    } else if (((EntityType)BuiltInRegistries.ENTITY_TYPE.get(CabinEntrance.ID)).create(sea) instanceof CabinEntrance t) {
                        t.followBrig(this, i);
                        if (sea.addFreshEntity(t)) {
                            this.controls[i] = t;
                        }
                    }
                }

                this.deck.acquire();
                this.deck.advance();
            }
        }
    }

    public void move(MoverType type, Vec3 pos) {
        if (type == MoverType.SELF && this.hardware != null) {
            pos = this.hardware.constrain(pos);
        }

        if (type == MoverType.SELF) {
            if (this.raider() && this.level() instanceof ServerLevel sea) {
                pos = this.patrol.steer(sea, this, pos.y);
            }

            if (this.anchorHolding()) {
                pos = new Vec3(0.0, pos.y, 0.0);
            }

            if (this.anchorHolding() || this.raider()) {
                this.setDeltaMovement(pos);
            }
        }

        boolean steering = type == MoverType.SELF && raider() && !level().isClientSide;
        double x = getX(), z = getZ();
        double distance = pos.horizontalDistance();
        float rudder = steering && distance > 1E-6 ? patrol.turn : 0;
        if (type == MoverType.SELF || type == MoverType.PLAYER) {
            double fraction = HullCollision.moveFraction(this, HULL, pos, rudder);
            pos = this.clipMotion(pos, fraction);
        }
        super.move(type, pos);
        if (steering) {
            // Resolve translation and yaw together. Vanilla can clip a second
            // time, so use the travel actually made rather than the request.
            double made = Math.hypot(getX() - x, getZ() - z);
            patrol.travelled(distance < 1E-6 ? 0 : Math.min(1, made / distance));
            setYRot(getYRot() + patrol.turn);
        }
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 nearby = this.seats.exit(passenger);
        if (nearby != null) return nearby;
        for (double side : new double[]{0.875, -0.875}) {
            Vec3 landing = this.local(side, this.deckHeight(-2.0) + 0.03, -2.0);
            AABB bounds = passenger.getBoundingBox().move(landing.subtract(passenger.position()));
            if (this.level().noCollision(passenger, bounds)) {
                return landing;
            }
        }

        return super.getDismountLocationForPassenger(passenger);
    }

    public double deckHeight(double z) {
        return z < -6.15 ? 1.75 : (20.0 + Mth.clamp((-z * 16.0 - 36.0) * 0.09, 0.0, 11.0) + Mth.clamp((z * 16.0 - 58.0) * 0.1, 0.0, 12.0)) / 16.0;
    }

    public boolean onCabinRoof(Vec3 local) {
        return local.z >= -9.39125 && local.z <= -6.071875 && Math.abs(local.x) <= 2.16125;
    }

    private float oldTurn, filteredTurn, previousYaw;
    public float wheelTurn(float partial) { return Mth.lerp(partial,oldTurn,filteredTurn); }

    public boolean onDeck(Vec3 p) {
        double width = 3.1 - Math.max(0.0, p.z - 3.5) * 0.49 - Math.max(0.0, -p.z - 5.0) * 0.23;
        return p.z > -9.1 && p.z < 9.3 && Math.abs(p.x) < width;
    }

    public Vec3 walk(Vec3 from, Vec3 next) {
        if (!this.onDeck(next)) {
            return from;
        } else if (!(next.z < -9.1) && (!(next.z < -6.3) || !(Math.abs(next.x) > 1.77))) {
            return !(Math.min(from.z, next.z) < -6.13) || !(Math.max(from.z, next.z) > -6.42) || this.doorOpen() && next.x > 0.87 && next.x < 1.66
                ? next
                : from;
        } else {
            return from;
        }
    }

    private Vec3 local(double x, double y, double z) {
        return this.position().add(new Vec3(x, y, z).yRot(-this.getYRot() * (float) (Math.PI / 180.0)));
    }

    public LivingEntity getControllingPassenger() {
        return !this.raider() && this.seats != null ? this.seats.pilot() : super.getControllingPassenger();
    }

    protected boolean canAddPassenger(Entity passenger) {
        if (deck.animals.walking(passenger)) return false;
        return this.assembly.ready() && (!this.raider() || passenger instanceof Mob) && this.getPassengers().size() < (this.raider() ? 6 : this.seats.capacity());
    }

    @Override
    public boolean boardMob(Mob mob) {
        return this.canAddPassenger(mob) && mob.startRiding(this);
    }

    protected void positionRider(Entity passenger, MoveFunction callback) {
        if (passenger instanceof Mob && (!raider() || DamageControl.assignment(this,passenger)!=null)) {
            Vec3 crossing=Boarding.position(this,passenger);
            if(crossing!=null) {
                callback.accept(passenger,crossing.x,crossing.y,crossing.z);
                return;
            }
        }
        Vec3 sideSeat = this.raider() ? null : this.seats.sidePosition(passenger);
        if (sideSeat != null) {
            callback.accept(passenger, sideSeat.x, sideSeat.y, sideSeat.z);
            return;
        }
        int seat = this.raider() ? this.getPassengers().indexOf(passenger) : this.seats.index(passenger);
        if (this.raider()) {
            CompoundTag assignments = (CompoundTag)this.entityData.get(CREW_SEATS);

            for (int i = 0; i < STATIONS.length; i++) {
                String key = STATIONS[i];
                if (assignments.hasUUID(key) && passenger.getUUID().equals(assignments.getUUID(key))) {
                    seat = i;
                    break;
                }

                if (!this.level().isClientSide && passenger.getTags().contains(key)) {
                    CompoundTag updated = assignments.copy();
                    updated.putUUID(key, passenger.getUUID());
                    this.entityData.set(CREW_SEATS, updated);
                    seat = i;
                    break;
                }
            }

            if (seat == 5) {
                Vec3 spot = this.local(BERTH.x, BERTH.y + (CrewPost.standing(passenger) ? 0 : .5625 + (-passenger.getVehicleAttachmentPoint(this).y)), BERTH.z);
                callback.accept(passenger, spot.x, spot.y, spot.z);
                return;
            }
        }

        double x = seat == 1 ? -2.4 : (seat == 2 ? 2.4 : (this.raider() && seat == 4 ? -1.42 : 0.0));
        double z = seat == 0 ? -7.5 : (seat < 3 ? -0.7 : (seat == 3 ? 2.5 : 6.25));
        double y = seat == 0 ? 4.25 : (this.raider() && seat == 4 ? 2.88 : this.deckHeight(z));
        if (raider() && (seat == 1 || seat == 2)) {
            Vec3 mount = hardware.point(seat == 1 ? 1 : 4);
            x = mount.x - Math.copySign(.74, mount.x);
            y = mount.y;
            z = mount.z;
            float facing = getYRot() + (x < 0 ? 90 : -90);
            passenger.setYRot(facing);
            passenger.setYBodyRot(facing);
            passenger.setYHeadRot(facing);
        }
        // The riding offset sinks a standing model into the planks.
        double feet = CrewPost.standing(passenger) ? (seat == 0 ? ROOF_HEIGHT : deckHeight(z) + .02)
                : y + (-passenger.getVehicleAttachmentPoint(this).y);
        Vec3 pos = this.local(x, feet, z);
        callback.accept(passenger, pos.x, pos.y, pos.z);
    }

    @Override
    public void outfit(ServerLevel sea, ItemStack banner) {
        this.setWood(VanillaWood.DARK_OAK);
        this.weather.stockRaid(sea);
        this.raidStocked = true;
    }

    @Override
    public void floodDamage(float fraction) {
        this.floodHull(fraction);
    }

    @Override
    public void upgradeHold() {
    }

    @Override
    public Vec3 gunPosition(boolean port) {
        return this.hardware.muzzle(port ? 1 : 4, new Vec3(port ? -1.0 : 1.0, 0.0, 0.0).yRot(-this.getYRot() * (float) (Math.PI / 180.0)));
    }

    @Override
    public Projectile createRound(ServerLevel sea) {
        return (Projectile)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannonball"))).create(sea);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        this.growth.save(compound);
        this.broadside.save(compound);
        super.addAdditionalSaveData(compound);
        compound.putBoolean("JibOpen", (Boolean)this.entityData.get(JIB_OPEN));
        compound.putBoolean("SailOpen", this.sailOpen());
        compound.put("PlayerSeats", ((CompoundTag)this.entityData.get(PLAYER_SEATS)).copy());
        this.assembly.save(compound);
        this.hardware.save(compound);
        this.weather.save(compound);
        compound.putString("HullWood", this.wood().getSerializedName());
        compound.putInt("SailColor", this.sail().getId());
        compound.putInt("PaintColor", this.paint().getId());
        compound.putBoolean("Anchored", this.anchored());
        compound.putBoolean("DoorOpen", this.doorOpen());
        compound.putBoolean("RaidStocked", this.raidStocked);
        compound.put("BrigCargo", WeatherDeck.saveContainer(registryAccess(), this.hold));
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.growth.load(compound);
        this.broadside.load(compound);
        super.readAdditionalSaveData(compound);
        this.entityData.set(JIB_OPEN, this.raider() || !compound.contains("JibOpen") || compound.getBoolean("JibOpen"));
        this.currentJib = this.previousJib = this.entityData.get(JIB_OPEN) ? 1.0F : 0.0F;
        this.entityData.set(SAIL_OPEN, this.raider() || !compound.contains("SailOpen") || compound.getBoolean("SailOpen"));
        this.currentSail = this.previousSail = this.sailOpen() ? 1.0F : 0.0F;
        this.entityData.set(PLAYER_SEATS, compound.getCompound("PlayerSeats").copy());
        this.assembly.load(compound);
        this.hardware.load(compound);
        this.weather.load(compound);

        for (VanillaWood w : VanillaWood.values()) {
            if (w.getSerializedName().equals(compound.getString("HullWood"))) {
                this.setWood(w);
            }
        }

        if (compound.contains("SailColor")) {
            this.entityData.set(SAIL, DyeColor.byId(compound.getInt("SailColor")).getId());
        }

        if (compound.contains("PaintColor")) {
            this.entityData.set(PAINT, DyeColor.byId(compound.getInt("PaintColor")).getId());
        }

        this.entityData.set(ANCHOR, compound.getBoolean("Anchored"));
        this.entityData.set(DOOR, compound.getBoolean("DoorOpen"));
        this.raidStocked = compound.getBoolean("RaidStocked");
        WeatherDeck.loadContainer(registryAccess(), this.hold, compound.getCompound("BrigCargo"));
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.isRemoved() && !this.level().isClientSide && this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            this.hardware.drop();
            this.weather.spill();
            Containers.dropContents(this.level(), this, this.hold);
        }

        if (reason.shouldDestroy() && this.raider()) {
            CrewManifest.forget(this);
        }

        super.remove(reason);
    }

    // Raid vessels use this channel for crew assignments, ordinary brigs for a transient crossing.
    CompoundTag transfer() { return entityData.get(CREW_SEATS); }
    void transfer(CompoundTag tag) { entityData.set(CREW_SEATS,tag); }
    int crewStation(Mob crew) { return seats.crewStation(crew); }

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
