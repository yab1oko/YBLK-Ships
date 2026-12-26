package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.physics.HullBuoyancy;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.HullGrowth;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import com.yab1oko.yblkships.util.VanillaWood;
import it.unimi.dsi.fastutil.objects.ObjectListIterator;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FishingLaunch extends WoodenShip implements com.yab1oko.yblkships.physics.RowingSeat, HullCollision.Vessel, ShipAssembly.Hull, HullGrowth.Owner, ShipHardware.Owner {
    @Override public boolean swapHelm(net.minecraft.world.entity.LivingEntity next) { return seats.swapHelm(next); }
    @Override public void setCaptainRig(boolean underway, boolean anchor) {
        entityData.set(FOLDED, !underway);
    }

    public boolean seatAnimal(net.minecraft.world.entity.Mob mob) { return seats.seatAnimal(mob); }

    private static final EntityDataAccessor<net.minecraft.nbt.CompoundTag> POST = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> FAIRLEAD = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.INT);
    private final ShipHardware hardware = new ShipHardware(this, List.of(), POST, FAIRLEAD);
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "fishing_launch");
    private static final EntityDataAccessor<CompoundTag> PLAYER_SEATS = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.COMPOUND_TAG);
    private final DeckSeats seats = new DeckSeats(this, PLAYER_SEATS, 2);
    private final SailingHelm sailingHelm = new SailingHelm();
    private static final EntityDataAccessor<Integer> BUILD = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CLOTH = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.INT);
    private final ShipAssembly assembly = new ShipAssembly(this, this, BUILD, 30);
    private static final EntityDataAccessor<Boolean> FOLDED = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> FITTING = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.ITEM_STACK);
    private final SimpleContainer fish = new SimpleContainer(27) {
        public void startOpen(Player player) {
            FishingLaunch.this.viewing(0, 1);
        }

        public void stopOpen(Player player) {
            FishingLaunch.this.viewing(0, -1);
        }

        public boolean stillValid(Player player) {
            return FishingLaunch.this.isAlive() && player.distanceToSqr(FishingLaunch.this) < 64.0 && !FishingLaunch.this.fitting().isEmpty();
        }
    };
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.INT);
    private final HullGrowth growth = new HullGrowth(this, GROWTH);
    public static final double YARD_OFFSET = -0.65;
    public static final float MODEL_Y = 0.54F;
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> NET = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<CompoundTag> HAUL = SynchedEntityData.defineId(FishingLaunch.class, EntityDataSerializers.COMPOUND_TAG);
    private final SimpleContainer netBag = new SimpleContainer(NetFishing.CAPACITY);
    private float towDistance;
    private Vec3 lastNetPosition;
    private static final int NET_LIFE = 36;
    private int netWear;
    private static final EntityDataAccessor<Boolean> TORN = SynchedEntityData.defineId(FishingLaunch.class,EntityDataSerializers.BOOLEAN);
    public boolean torn() { return entityData.get(TORN); }
    private float netExtension;
    private final com.yab1oko.yblkships.physics.NetCloth cloth = new com.yab1oko.yblkships.physics.NetCloth();

    public float meshOffset(float x, float free, float partial) {
        return cloth.displacement(x, free, partial);
    }
    private float oldNet;
    private float fold = 1.0F;
    private float oldFold = 1.0F;
    private static final HullCollision.Hull HULL = new HullCollision.Hull(0.86, 2.2, 0.95);
    public final DeckWalking deck;
    private float netTrail;
    private float previousTrail;
    private float trailVelocity;
    private float netSwing;
    private float previousSwing;
    private float swingVelocity;
    public static final Vec3 BOW_STATION = new Vec3(0.0, 0.8931250214576721, 0.7625);

    @Override
    public ShipHardware hardware() {
        return this.hardware;
    }

    public LivingEntity getControllingPassenger() {
        return this.seats == null ? super.getControllingPassenger() : this.seats.pilot();
    }

    public boolean isControlledByLocalInstance() {
        return !this.level().isClientSide;
    }

    @Override
    public ShipAssembly assembly() {
        return this.assembly;
    }

    @Override
    public VanillaWood wood() {
        return VanillaWood.byIndex(entityData.get(WOOD));
    }

    public void setWood(VanillaWood wood) {
        entityData.set(WOOD, wood.ordinal());
    }

    @Override
    public DyeColor sail() {
        return DyeColor.byId((Integer)this.entityData.get(CLOTH));
    }

    @Override
    public void setSail(DyeColor color) {
        this.entityData.set(CLOTH, color.getId());
    }

    protected boolean canAddPassenger(Entity passenger) {
        if (deck.animals.walking(passenger)) return false;
        return this.assembly.ready() && super.canAddPassenger(passenger);
    }

    @Override
    public HullGrowth growth() {
        return this.growth;
    }

    public float net(float partial) {
        return Mth.lerp(partial, this.oldNet, this.netExtension);
    }

    private void towNet() {
        this.oldNet = this.netExtension;
        this.netExtension = Mth.approach(this.netExtension, this.entityData.get(NET) ? 1.0F : 0.0F, 0.022F);
        if (!(level() instanceof ServerLevel sea)) return;
        if (!netLowered() || !isContainer()) {
            lastNetPosition = null;
            if (isContainer() && netExtension <= .001F && !netBag.isEmpty() && tickCount % 10 == 0) {
                for (int i=0; i<NetFishing.CAPACITY; i++) {
                    if (!netBag.getItem(i).isEmpty()) netBag.setItem(i, fish.addItem(netBag.getItem(i).copy()));
                }
                syncHaul();
            }
            return;
        }

        // Scan the section swept by the footrope, not a sphere around the boat.
        Vec3 forward = Vec3.directionFromRotation(0, getYRot());
        Vec3 stern = position().subtract(forward.scale(3.12)).add(0,-.52,0);
        if (netExtension < .95F || tickCount % 4 != 0) return;
        Vec3 previous = lastNetPosition;
        lastNetPosition = position();
        int slot = 0;
        while (slot < NetFishing.CAPACITY && !netBag.getItem(slot).isEmpty()) slot++;
        if (previous == null) return;
        Vec3 path = position().subtract(previous).multiply(1,0,1);
        double length = path.length();
        if (length < .025 || length > 3 || forward.dot(path) < length*.5
                || !sea.getFluidState(BlockPos.containing(stern)).is(FluidTags.WATER)) return;
        BlockPos at = BlockPos.containing(stern);
        // Roll once per stretch of deep water, even when every pocket is occupied.
        boolean haul = false;
        if (length <= 1.65 && sea.getFluidState(at.below()).is(FluidTags.WATER)) {
            towDistance += (float)length;
            if (towDistance >= 64) {
                towDistance -= 64;
                haul = true;
                int count = entityData.get(HAUL).size();
                if (count > 1 && random.nextFloat() < .012F * (count-1) * (count-1)) {
                    int escape = random.nextInt(count);
                    for (int i=0; i<NetFishing.CAPACITY; i++) {
                        if (netBag.getItem(i).isEmpty() || escape-- != 0) continue;
                        netBag.setItem(i, ItemStack.EMPTY);
                        syncHaul();
                        if (getControllingPassenger() instanceof Player p)
                            p.displayClientMessage(Component.translatable("ship.yblk_ships.net_escape", count-1, NetFishing.CAPACITY), true);
                        return;
                    }
                }
            }
        }
        if (slot == NetFishing.CAPACITY) return;
        var school = sea.getEntitiesOfClass(Mob.class, new AABB(stern,stern.subtract(path)).inflate(.75,.65,.75),
            NetFishing::catchable);
        for (Mob swimmer : school) {
            Vec3 offset = stern.subtract(swimmer.position());
            double t = Mth.clamp(offset.dot(path)/path.lengthSqr(),0,1);
            if (offset.subtract(path.scale(t)).horizontalDistanceSqr() > .49) continue;
            var catchStack = NetFishing.swimmer(swimmer);
            if (!NetFishing.allowed(sea, at, catchStack)) continue;
            netBag.setItem(slot, catchStack);
            swimmer.discard();
            notifyCatch(catchStack.getItem(), true);
            return;
        }
        if (!haul) return;
        LootParams params = new Builder(sea).withParameter(LootContextParams.ORIGIN, stern)
            .withParameter(LootContextParams.TOOL, new ItemStack(Items.FISHING_ROD))
            .withOptionalParameter(LootContextParams.THIS_ENTITY, this).create(LootContextParamSets.FISHING);
        boolean junk = sea.random.nextInt(10) == 0;
        ItemStack caught = junk ? new ItemStack(sea.random.nextBoolean() ? Items.STICK : Items.BOWL)
            : NetFishing.roll(sea, at, params);
        if (!caught.isEmpty()) {
            netBag.setItem(slot,caught);
            notifyCatch(caught.getItem(), !junk);
        }
    }

    private void syncHaul() {
        CompoundTag haul = new CompoundTag();
        for (int i=0;i<NetFishing.CAPACITY;i++) if (!netBag.getItem(i).isEmpty())
            haul.put("Fish"+i,netBag.getItem(i).saveOptional(registryAccess()));
        entityData.set(HAUL,haul);
    }

    public ItemStack netFish(int slot) {
        return com.yab1oko.yblkships.ShipStacks.read(registryAccess(), entityData.get(HAUL).getCompound("Fish"+slot));
    }

    private void notifyCatch(Item item, boolean fishCaught) {
        if (fishCaught && ++netWear >= NET_LIFE) {
            entityData.set(TORN,true);
            entityData.set(NET, false);
            playSound(SoundEvents.ITEM_BREAK, .85F, 1F);
        }
        syncHaul();
        if (this.getControllingPassenger() instanceof Player p) {
            int count = entityData.get(HAUL).size();
            if (count == NetFishing.CAPACITY) Voyage.award(p, "net");
            p.displayClientMessage(Component.translatable("ship.yblk_ships.net_catch", new ItemStack(item).getHoverName())
                .append(" - " + count + "/" + NetFishing.CAPACITY + " · ")
                .append(Component.translatable(netWear == NET_LIFE ? "ship.yblk_ships.net_broken" : "ship.yblk_ships.net_life", NET_LIFE-netWear)),true);
        }

        this.playSound(SoundEvents.FISHING_BOBBER_SPLASH, 0.55F, 1.0F);
    }

    @Override
    public HullCollision.Hull hull() {
        return HULL;
    }

    @Override
    public void move(net.minecraft.world.entity.MoverType type, Vec3 motion) {
        double fraction = HullCollision.moveFraction(this, HULL, motion, 0);
        super.move(type, clipMotion(motion, fraction));
    }

    public FishingLaunch(EntityType<? extends Boat> type, Level level, DeckWalking.Sync sync) {
        super(type, level);
        this.deck = new DeckWalking(this, sync);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(POST, new net.minecraft.nbt.CompoundTag());
        builder.define(FAIRLEAD, 0);
        builder.define(PLAYER_SEATS, new CompoundTag());
        builder.define(BUILD, 5);
        builder.define(CLOTH, DyeColor.WHITE.getId());
        builder.define(FOLDED, true);
        builder.define(TORN,false);
        builder.define(NET, false);
        builder.define(HAUL, new CompoundTag());
        builder.define(WOOD, VanillaWood.OAK.ordinal());
        builder.define(GROWTH, 0);
        builder.define(FITTING, ItemStack.EMPTY);
    }

    public ItemStack fitting() {
        return (ItemStack)this.entityData.get(FITTING);
    }

    public boolean netLowered() {
        return (Boolean)this.entityData.get(NET);
    }

    void toggleNet(Player player) {
        var line = player.getMainHandItem();
        if (!netLowered() && netWear > 0 && line.is(Items.STRING) && player.mayBuild()) {
            if (!player.getAbilities().instabuild) line.shrink(1);
            netWear = 0;
            entityData.set(TORN,false);
            playSound(SoundEvents.WOOL_PLACE, 1F, 1F);
            player.displayClientMessage(Component.translatable("ship.yblk_ships.net_life", NET_LIFE), true);
            return;
        }
        if (netWear >= NET_LIFE) {
            player.displayClientMessage(Component.translatable("ship.yblk_ships.net_broken"), true);
            return;
        }
        if (!this.isContainer()) {
            player.displayClientMessage(Component.translatable("ship.yblk_ships.net_storage"), true);
        } else {
            if (!netLowered() && !netBag.isEmpty() && netExtension <= .001F) {
                player.displayClientMessage(Component.translatable("ship.yblk_ships.net_full"),true);
                return;
            }
            this.entityData.set(NET, !this.netLowered());
            player.displayClientMessage(Component.translatable(this.netLowered() ? "ship.yblk_ships.net_down" : "ship.yblk_ships.net_up"), true);
        }
    }

    private boolean isContainer() {
        return this.fitting().is(Items.BARREL) || this.fitting().is(Items.CHEST);
    }

    private int lastRower = -1;

    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        lastRower = -1;
    }

    @Override public void onPassengerTurned(Entity rider) {
        if (seats.index(rider)!=0) return;
        float aim = net.minecraft.util.Mth.wrapDegrees(rider.getYRot()-getYRot());
        float correction = net.minecraft.util.Mth.clamp(aim,-85F,85F)-aim;
        rider.yRotO += correction;
        rider.setYRot(rider.getYRot()+correction);
        rider.setYHeadRot(rider.getYRot());
    }

    protected void positionRider(Entity passenger, MoveFunction callback) {
        boolean forwardBench = this.seats.index(passenger) == 0;
        if (forwardBench && passenger instanceof LivingEntity rider) {
            float facing = getYRot();
            if (lastRower != rider.getId() || rider.getVehicle() == this && rider.tickCount < 2) {
                lastRower = rider.getId();
                rider.setYRot(facing);
                rider.yRotO = facing;
            }
            rider.setYBodyRot(facing);
            onPassengerTurned(rider);
        }
        double z = forwardBench ? -0.31 : -1.22;
        double benchTop = (forwardBench ? 8.8 : 9.1) / 16.0;
        double y = 0.54F + benchTop - (passenger instanceof Player ? 0.235 : 0.0);
        Vec3 seat = new Vec3(0.0, y + (-passenger.getVehicleAttachmentPoint(this).y), z).yRot(-this.getYRot() * (float) (Math.PI / 180.0));
        callback.accept(passenger, this.getX() + seat.x, this.getY() + seat.y, this.getZ() + seat.z);
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (this.assembly.ready() && this.isAlive() && !this.isUnderWater()) {
            float heading = -this.getYRot() * (float) (Math.PI / 180.0);

            for (double side : new double[]{0.48, -0.48}) {
                Vec3 feet = this.position().add(new Vec3(side, this.getBbHeight() + 0.03, 0.22).yRot(heading));
                AABB bounds = passenger.getBoundingBox().move(feet.subtract(passenger.position()));
                if (this.level().noCollision(passenger, bounds)) {
                    return feet;
                }
            }
        }

        return super.getDismountLocationForPassenger(passenger);
    }

    void toggleMast() {
        this.entityData.set(FOLDED, !(Boolean)this.entityData.get(FOLDED));
    }

    public float fold(float partial) {
        return Mth.lerp(partial, this.oldFold, this.fold);
    }

    public float netTrail(float partial) {
        return Mth.lerp(partial, this.previousTrail, this.netTrail);
    }

    public float netSwing(float partial) {
        return Mth.lerp(partial, this.previousSwing, this.netSwing);
    }

    private void updateNetDrag() {
        this.previousTrail = this.netTrail;
        this.previousSwing = this.netSwing;
        Vec3 motion = this.position().subtract(this.xo, this.yo, this.zo).yRot(this.getYRot() * (float) (Math.PI / 180.0));
        float forward = Mth.clamp((float)motion.z * 2.7F, -0.5F, 1.0F);
        float sideways = Mth.clamp((float)(-motion.x) * 2.5F + Mth.wrapDegrees(this.getYRot() - this.yRotO) * 0.08F, -1.0F, 1.0F);
        this.trailVelocity = (this.trailVelocity + 0.1F * (this.netExtension * forward - this.netTrail)) * 0.74F;
        this.swingVelocity = (this.swingVelocity + 0.08F * (this.netExtension * sideways - this.netSwing)) * 0.79F;
        this.netTrail = this.netTrail + this.trailVelocity;
        this.netSwing = this.netSwing + this.swingVelocity;
        cloth.advance(netExtension, netTrail, netSwing);
    }

    @Override
    void furlSails() {
        this.entityData.set(FOLDED, true);
    }

    @Override
    public void tick() {
        if (!this.assembly.ready()) {
            this.baseTick();
        } else {
            this.sailingHelm.advance(this, true, 1.0F - this.fold, false, 2.2);
            if (!level().isClientSide && netExtension > 0 && isInWater()) {
                double drag = 1 - .055 * netExtension;
                setDeltaMovement(getDeltaMovement().multiply(drag,1,drag));
            }
            HullBuoyancy.apply(this);
            this.hardware.tick();
            if (this.hardware.post().isPresent()) {
                this.setDeltaMovement(this.hardware.constrain(this.getDeltaMovement()));
            }

            super.tick();
            if (this.level() instanceof ServerLevel sea) {
                this.seats.update(sea);
                this.deck.acquire();
                this.deck.advance();
            }

            this.growth.tick();
            this.towNet();
            if (this.level().isClientSide) {
                this.updateNetDrag();
            }

            this.oldFold = this.fold;
            this.fold = Mth.approach(this.fold, this.entityData.get(FOLDED) ? 1.0F : 0.0F, 0.016666668F);
        }
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (com.yab1oko.yblkships.drakkar.HullEquipment.use(this,player,hand))
            return InteractionResult.sidedSuccess(level().isClientSide);
        if (player.getItemInHand(hand).is(Items.NAME_TAG))
            return com.yab1oko.yblkships.commands.ShipNames.apply(this,player,hand);
        if (!this.assembly.ready()) {
            return this.assembly.build(player, hand);
        } else {
            InteractionResult painted = this.paintHull(player, hand);
            if (painted.consumesAction()) {
                return painted;
            } else if (this.repair(player, hand)) {
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            } else {
                InteractionResult cleaned = this.growth.shear(player, hand);
                if (cleaned.consumesAction()) {
                    return cleaned;
                } else {
                    ItemStack held = player.getItemInHand(hand);
                    if ((ShipStations.accepts(held) || (held.getItem() instanceof AxeItem || held.is(net.minecraft.tags.ItemTags.PICKAXES) || held.is(net.minecraft.world.item.Items.SHEARS)))
                        && !HullSight.clear(this,player.getEyePosition(),position().add(
                            BOW_STATION.add(0,.42,0).yRot((float)-Math.toRadians(getYRot()))),false))
                        return InteractionResult.FAIL;
                    if (held.is(Items.STRING)) {
                        if (!this.level().isClientSide) {
                            this.toggleNet(player);
                        }
                    } else if (player.mayBuild() && ShipStations.accepts(held) && this.fitting().isEmpty()) {
                        if (!this.level().isClientSide) {
                            this.faceStation(0, player);
                            this.entityData.set(FITTING, this.installStation(0, player, held));
                        }
                    } else if (player.mayBuild() && (held.getItem() instanceof AxeItem || held.is(net.minecraft.tags.ItemTags.PICKAXES) || held.is(net.minecraft.world.item.Items.SHEARS)) && !this.fitting().isEmpty()) {
                        if (!this.level().isClientSide) {
                            liftStation();
                        }
                    } else {
                        if (!player.isSecondaryUseActive() || !held.isEmpty()) {
                            return InteractionResult.PASS;
                        }

                        if (!this.level().isClientSide) {
                            this.entityData.set(FOLDED, !(Boolean)this.entityData.get(FOLDED));
                        }
                    }

                    return InteractionResult.sidedSuccess(this.level().isClientSide);
                }
            }
        }
    }

    void liftStation() {
        if (fitting().isEmpty()) return;
        this.entityData.set(NET, false);
        Containers.dropContents(level(), this, netBag);
        syncHaul();
        Containers.dropContents(this.level(), this, this.fish);
        this.dropStation(0, this.fitting());
        this.entityData.set(FITTING, ItemStack.EMPTY);
    }

    InteractionResult useBowStation(Player player, InteractionHand hand) {
        if (!player.isSpectator() && this.assembly.ready()) {
            ItemStack held = player.getItemInHand(hand);
            ItemStack mounted = this.fitting();
            if (!mounted.isEmpty() && this.rotateStation(0, player, hand)) {
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            } else if (!mounted.isEmpty() && (!player.mayBuild() || !((held.getItem() instanceof AxeItem || held.is(net.minecraft.tags.ItemTags.PICKAXES) || held.is(net.minecraft.world.item.Items.SHEARS))))) {
                if (!this.level().isClientSide && !this.useSpecialist(0, player, hand)) {
                    ShipStations.open(this, 0, player, this.fish, mounted, p -> this.isAlive() && p.distanceToSqr(this) < 64.0 && this.fitting() == mounted);
                }

                return InteractionResult.sidedSuccess(this.level().isClientSide);
            } else {
                return this.interact(player, hand);
            }
        } else {
            return InteractionResult.PASS;
        }
    }

    public InteractionResult interactAt(Player player, Vec3 vec, InteractionHand hand) {
        if (HullEquipment.fitting(player,hand) && HullEquipment.use(this,player,hand))
            return InteractionResult.sidedSuccess(level().isClientSide);
        Vec3 local = vec.yRot(this.getYRot() * (float) (Math.PI / 180.0));
        return local.distanceToSqr(BOW_STATION.add(0,.42,0)) < .55 && !this.fitting().isEmpty()
            && HullSight.clear(this,player.getEyePosition(),position().add(BOW_STATION.add(0,.42,0).yRot((float)-Math.toRadians(getYRot()))),false) ? this.useBowStation(player, hand) : super.interactAt(player, vec, hand);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        compound.putString("HullWood", wood().getSerializedName());
        this.hardware.save(compound);
        compound.put("PlayerSeats", ((CompoundTag)this.entityData.get(PLAYER_SEATS)).copy());
        this.assembly.save(compound);
        compound.putInt("SailColor", this.sail().getId());
        this.growth.save(compound);
        compound.putInt("NetWear", netWear);
        compound.putBoolean("FishingNet", (Boolean)this.entityData.get(NET));
        compound.putFloat("TowDistance", towDistance);
        compound.put("NetBag", entityData.get(HAUL).copy());
        compound.putBoolean("MastFolded", (Boolean)this.entityData.get(FOLDED));
        compound.put("DeckFitting", this.fitting().saveOptional(registryAccess()));
        NonNullList<ItemStack> slots = NonNullList.withSize(27, ItemStack.EMPTY);

        for (int i = 0; i < slots.size(); i++) {
            slots.set(i, this.fish.getItem(i));
        }

        ContainerHelper.saveAllItems(compound, slots, registryAccess());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        setWood(VanillaWood.OAK);
        for (VanillaWood wood : VanillaWood.values())
            if (wood.getSerializedName().equals(compound.getString("HullWood"))) setWood(wood);
        this.hardware.load(compound);
        this.entityData.set(PLAYER_SEATS, compound.getCompound("PlayerSeats").copy());
        this.assembly.load(compound);
        this.setSail(DyeColor.byId(compound.getInt("SailColor")));
        this.growth.load(compound);
        this.entityData.set(FOLDED, compound.getBoolean("MastFolded"));
        this.fold = this.oldFold = compound.getBoolean("MastFolded") ? 1.0F : 0.0F;
        this.entityData.set(FITTING, com.yab1oko.yblkships.ShipStacks.read(registryAccess(), compound.getCompound("DeckFitting")));
        netWear = Mth.clamp(compound.getInt("NetWear"), 0, NET_LIFE);
        entityData.set(TORN,netWear==NET_LIFE);
        this.entityData.set(NET, netWear < NET_LIFE && this.isContainer() && compound.getBoolean("FishingNet"));
        towDistance = Mth.clamp(compound.getFloat("TowDistance"),0,64);
        lastNetPosition = null;
        CompoundTag savedHaul = compound.getCompound("NetBag");
        for (int i=0;i<NetFishing.CAPACITY;i++) netBag.setItem(i,com.yab1oko.yblkships.ShipStacks.read(registryAccess(), savedHaul.getCompound("Fish"+i)));
        syncHaul();
        oldNet = netExtension = netLowered() ? 1 : 0;
        NonNullList<ItemStack> slots = NonNullList.withSize(27, ItemStack.EMPTY);
        com.yab1oko.yblkships.ShipStacks.loadCargo(compound, slots, registryAccess());

        for (int i = 0; i < slots.size(); i++) {
            this.fish.setItem(i, (ItemStack)slots.get(i));
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.isRemoved() && !this.level().isClientSide
            && this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            WreckChest.salvageHold(this, netBag);
            if (this.fitting().isEmpty()) WreckChest.salvageHold(this, fish);
            else {
                if (!salvageStation(0, fitting(), fish)) {
                    Containers.dropContents(this.level(), this, this.fish);
                    this.dropStation(0, this.fitting());
                }
                this.entityData.set(FITTING, ItemStack.EMPTY);
            }
            this.hardware.drop();
        }

        super.remove(reason);
    }

    public boolean isRower(Entity rider) { return rider == getControllingPassenger(); }
    public float strokePhase(int side, float partial) { return getRowingTime(side, partial); }
}
