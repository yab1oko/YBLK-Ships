package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.commands.ShipNames;
import com.yab1oko.yblkships.common.block.AngledBoatFrameBlock;
import com.yab1oko.yblkships.common.block.BoatFrame;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import com.yab1oko.yblkships.common.block.OarlockBlock;
import com.yab1oko.yblkships.common.block.ProcessedBoatFrame;
import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.physics.HullBuoyancy;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.HullGrowth;
import com.yab1oko.yblkships.shipyard.BuildCosts;
import com.yab1oko.yblkships.shipyard.SailWool;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Direction.Plane;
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
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class Drakkar extends WoodenShip implements HullGrowth.Owner, ShipHardware.Owner, HullCollision.Vessel {
    @Override public boolean swapHelm(net.minecraft.world.entity.LivingEntity next) { return seats.swapHelm(next); }
    @Override public void setCaptainRig(boolean underway, boolean anchor) {
        entityData.set(ANCHORED, anchor);
        entityData.set(RAISED, underway);
    }

    public boolean seatAnimal(net.minecraft.world.entity.Mob mob) { return seats.seatAnimal(mob); }

    private static final EntityDataAccessor<CompoundTag> PLAYER_SEATS = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.COMPOUND_TAG);
    @Override boolean restorePilot(net.minecraft.world.entity.Mob npc) { return seats.board(npc,0); }
    private final DeckSeats seats = new DeckSeats(this, PLAYER_SEATS, 5);
    private final SailingHelm sailingHelm = new SailingHelm();
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.INT);
    private final HullGrowth growth = new HullGrowth(this, GROWTH);
    private static final List<EntityDataAccessor<ItemStack>> MOUNTS = IntStream.range(0, 10)
        .mapToObj(i -> SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.ITEM_STACK)).toList();
    private static final EntityDataAccessor<net.minecraft.nbt.CompoundTag> POST = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> FAIRLEAD = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.INT);
    private final ShipHardware hardware = new ShipHardware(this, MOUNTS, POST, FAIRLEAD);
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "drakkar");
    private static final EntityDataAccessor<Integer> STEP = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COUNT = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RAISED = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> ANCHORED = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.BOOLEAN);
    public static final double YARD_OFFSET = -1.2;
    public static final float SCALE = 1.5F;
    public static final float MODEL_Y = 0.32F;
    private static final EntityDataAccessor<ItemStack> PORT_BLOCK = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> STARBOARD_BLOCK = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> AFT_PORT = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> AFT_STARBOARD = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Integer> WOOD = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(Drakkar.class, EntityDataSerializers.INT);
    private final SimpleContainer[] cargo = new SimpleContainer[]{this.container(0), this.container(1), this.container(2), this.container(3)};
    private static final int STAGES = 7;
    private static final String[] BUILD_PARTS = new String[]{"deck", "oars", "mainmast", "canvas", "rigging", "anchor"};
    private static final HullCollision.Hull HULL = new HullCollision.Hull(1.56, 5.34, 1.01);
    public final DeckWalking deck;
    public static final double BUILD_HEIGHT = 1.25;
    public static final List<String> KEEL = List.of("anb", "wfe", "wfe", "wfe", "wfe", "wfe", "wfe", "wfe", "gsh");
    public static final int FRAME_COUNT = KEEL.stream().mapToInt(row -> row.trim().length()).sum();
    public static final int FLAT_FRAMES = (int)KEEL.stream().flatMapToInt(String::chars).filter(c -> c == 102).count();
    private float oldSail;
    private float deployed;
    static final Vec3 ANCHOR_LEAD = new Vec3(0.8250000000000001, 0.741875F, -3.515625);

    public LivingEntity getControllingPassenger() {
        return this.seats == null ? super.getControllingPassenger() : this.seats.pilot();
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

    private static EntityDataAccessor<ItemStack> deckKey(int slot) {
        return switch (slot) {
            case 0 -> PORT_BLOCK;
            case 1 -> STARBOARD_BLOCK;
            case 2 -> AFT_PORT;
            case 3 -> AFT_STARBOARD;
            default -> throw new IndexOutOfBoundsException(slot);
        };
    }

    public VanillaWood wood() {
        return VanillaWood.byIndex(this.entityData.get(WOOD));
    }

    public int paint() {
        return (Integer)this.entityData.get(PAINT);
    }

    public int buildStep() {
        return Math.min(this.stage() + 1, BUILD_PARTS.length);
    }

    public int buildSteps() {
        return BUILD_PARTS.length;
    }

    public String workName() {
        return BUILD_PARTS[this.buildStep() - 1];
    }

    private int cost() {
        return BuildCosts.count(this.level(), 13 + this.stage());
    }

    public Drakkar(EntityType<? extends Boat> type, Level level, DeckWalking.Sync sync) {
        super(type, level);
        this.deck = new DeckWalking(this, sync);
    }

    public static Drakkar create(Level level) {
        return (Drakkar)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(ID)).create(level);
    }

    public static boolean needsOarlock(int row, int col) {
        return col != 1 && (row == 2 || row == 3 || row == 5 || row == 6);
    }

    public static InteractionResult layKeel(Level level, BlockPos last, Player player) {
        if (!level.isClientSide && player.mayBuild()) {
            if (BoatFrame.fromBlockstate(level.getBlockState(last)) instanceof VanillaWood wood && !wood.withstandsLava()) {
                Block flat = FrameBlocks.get("wood/watercraft_frame/flat/" + wood.getSerializedName());
                Block angled = FrameBlocks.get("wood/watercraft_frame/angled/" + wood.getSerializedName());

                for (Direction forward : Plane.HORIZONTAL) {
                    Direction right = forward.getClockWise();

                    for (int z = 0; z < KEEL.size(); z++) {
                        for (int x = 0; x < 3; x++) {
                            if (KEEL.get(z).charAt(x) != ' ') {
                                BlockPos origin = last.relative(forward, -z).relative(right, -x);
                                ArrayList<BlockPos> frames = new ArrayList<>(FRAME_COUNT);
                                ArrayList<BlockPos> locks = new ArrayList<>(8);

                                for (int row = 0; row < KEEL.size() && frames.size() < FRAME_COUNT; row++) {
                                    boolean complete = true;

                                    for (int col = 0; col < 3; col++) {
                                        if (KEEL.get(row).charAt(col) != ' ') {
                                            BlockPos pos = origin.relative(forward, row).relative(right, col);
                                            BlockState state = level.getBlockState(pos);
                                            boolean side = KEEL.get(row).charAt(col) != 'f';
                                            Direction outward = row == 0
                                                ? forward.getOpposite()
                                                : (row == KEEL.size() - 1 ? forward : (col == 0 ? right.getOpposite() : right));
                                            if (!state.is(side ? angled : flat)
                                                || !ProcessedBoatFrame.isFullyProcessed(state)
                                                || side && !com.yab1oko.yblkships.common.block.FrameTimber.joins(state,
                                                    com.yab1oko.yblkships.common.block.SmallShipKeel.orient(state,
                                                        KEEL.get(row).charAt(2-col),forward.getOpposite()))
                                                || !level.mayInteract(player, pos)) {
                                                complete = false;
                                                break;
                                            }

                                            if (needsOarlock(row, col)) {
                                                BlockState lock = level.getBlockState(pos.above());
                                                if (!lock.is(FrameBlocks.get("oarlock"))
                                                    || lock.getValue(OarlockBlock.FACING) != outward
                                                    || !level.mayInteract(player, pos.above())) {
                                                    complete = false;
                                                    break;
                                                }

                                                locks.add(pos.above());
                                            }

                                            frames.add(pos);
                                        }
                                    }

                                    if (!complete) {
                                        break;
                                    }
                                }

                                if (frames.size() == FRAME_COUNT) {
                                    BlockPos center = origin.relative(forward, KEEL.size() / 2).relative(right);
                                    Drakkar ship = create(level);
                                    if (ship == null) {
                                        return InteractionResult.FAIL;
                                    }

                                    ship.entityData.set(WOOD, wood.ordinal());
                                    ship.moveTo(center.getX() + 0.5, center.getY() + 1.25, center.getZ() + 0.5, forward.toYRot(), 0.0F);
                                    if (HullCollision.fitsAtCurrentPose(ship, HULL) && level.addFreshEntity(ship)) {
                                        for (BlockPos posx : locks) {
                                            level.setBlockAndUpdate(posx, level.getFluidState(posx).createLegacyBlock());
                                        }

                                        for (BlockPos posx : frames) {
                                            level.setBlockAndUpdate(posx, level.getFluidState(posx).createLegacyBlock());
                                        }

                                        ship.hint(player);
                                        return InteractionResult.CONSUME;
                                    }

                                    player.displayClientMessage(Component.translatable("ship.yblk_ships.keel_blocked"), true);
                                    return InteractionResult.FAIL;
                                }
                            }
                        }
                    }
                }

                return InteractionResult.PASS;
            } else {
                return InteractionResult.PASS;
            }
        } else {
            return InteractionResult.PASS;
        }
    }

    public int stage() {
        return (Integer)this.entityData.get(STEP);
    }

    public boolean ready() {
        return this.stage() == 7;
    }

    public static final Vec3 LOGBOOK=new Vec3(-.2671875,1.425,-3.375);
    public void setWood(VanillaWood wood) { entityData.set(WOOD,wood.ordinal()); }
    public void setSail(DyeColor color) { entityData.set(COLOR,color.getId()); }

    public DyeColor cloth() {
        return DyeColor.byId((Integer)this.entityData.get(COLOR));
    }

    public boolean anchored() {
        return (Boolean)this.entityData.get(ANCHORED);
    }

    public boolean raised() {
        return (Boolean)this.entityData.get(RAISED);
    }

    public void finish() {
        this.entityData.set(STEP, 7);
        this.entityData.set(COUNT, 0);
    }

    @Override
    public HullCollision.Hull hull() {
        return HULL;
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PLAYER_SEATS, new CompoundTag());
        builder.define(GROWTH, 0);
        builder.define(FAIRLEAD, 0);
        builder.define(POST, new net.minecraft.nbt.CompoundTag());

        for (EntityDataAccessor<ItemStack> mount : MOUNTS) {
            builder.define(mount, ItemStack.EMPTY);
        }

        builder.define(PORT_BLOCK, ItemStack.EMPTY);
        builder.define(STARBOARD_BLOCK, ItemStack.EMPTY);
        builder.define(STEP, 0);
        builder.define(COUNT, 0);
        builder.define(COLOR, DyeColor.WHITE.getId());
        builder.define(WOOD, VanillaWood.SPRUCE.ordinal());
        builder.define(PAINT, -1);
        builder.define(AFT_PORT, ItemStack.EMPTY);
        builder.define(AFT_STARBOARD, ItemStack.EMPTY);
        builder.define(RAISED, false);
        builder.define(ANCHORED, false);
    }

    public ItemStack requirement() {
        return this.ready() ? ItemStack.EMPTY : new ItemStack(this.material(), this.cost() - (Integer)this.entityData.get(COUNT));
    }

    private Item material() {
        return switch (this.stage()) {
            case 0 -> this.wood().getDeckItem();
            case 1 -> (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "oar"));
            case 2 -> this.wood().getStrippedLog();
            case 3 -> SailWool.item(this.cloth());
            case 4 -> Items.LEAD;
            default -> (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor"));
        };
    }

    private void hint(Player player) {
        if (!this.ready()) {
            Component ingredient = (Component)(this.stage() == 3 && this.entityData.get(COUNT) == 0
                ? Component.translatable("ship.yblk_ships.any_wool")
                : this.material().getDescription());
            player.displayClientMessage(
                Component.translatable(
                    "ship.yblk_ships.drakkar_step",
                    new Object[]{this.buildStep(), this.buildSteps(), ingredient, this.cost() - (Integer)this.entityData.get(COUNT)}
                ),
                true
            );
        }
    }

    void repairPlanks(DamageControl.Stock stock) {
        for(int i=0;i<cargo.length;i++)stock.scan(cargo[i],fitting(i));
    }

    public ItemStack fitting(int slot) {
        return (ItemStack)this.entityData.get(deckKey(slot));
    }

    public static Vec3 stationPoint(int slot) {
        return new Vec3((slot % 2 == 0 ? -3.32 : 3.32)*.09375, .32+4.4*.09375,
            (slot < 2 ? 17.5 : -17.5)*.09375);
    }

    public InteractionResult interactAt(Player player, Vec3 point, InteractionHand hand) {
        if (HullEquipment.fitting(player,hand) && HullEquipment.use(this,player,hand))
            return InteractionResult.sidedSuccess(level().isClientSide);
        Vec3 local = point.yRot((float)Math.toRadians(getYRot()));
        int slot = (local.x < 0 ? 0 : 1) + (local.z < 0 ? 2 : 0);
        Vec3 center = stationPoint(slot).add(0,.3,0);
        if (ready() && new net.minecraft.world.phys.AABB(center,center).inflate(.305).contains(local)
            && HullSight.clear(this,player.getEyePosition(),position().add(center.yRot((float)-Math.toRadians(getYRot()))),false))
            return useStation(slot,player,hand);
        return super.interactAt(player,point,hand);
    }

    InteractionResult useStation(int slot, Player player, InteractionHand hand) {
        EntityDataAccessor<ItemStack> key = deckKey(slot);
        ItemStack held = player.getItemInHand(hand);
        ItemStack block = this.fitting(slot);
        if (block.isEmpty() && ShipStations.accepts(held) && player.mayBuild()) {
            if (!this.level().isClientSide) {
                this.faceStation(slot, player);
                this.entityData.set(key, this.installStation(slot, player, held));
            }
        } else {
            if (!block.isEmpty() && this.rotateStation(slot, player, hand)) {
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }

            if (!block.isEmpty() && (held.getItem() instanceof AxeItem || held.is(net.minecraft.tags.ItemTags.PICKAXES) || held.is(net.minecraft.world.item.Items.SHEARS)) && player.mayBuild()) {
                if (!this.level().isClientSide) {
                    liftStation(slot);
                }
            } else {
                if (!this.level().isClientSide && this.useSpecialist(slot, player, hand)) {
                    return InteractionResult.CONSUME;
                }

                if (block.isEmpty() || player.isSecondaryUseActive()) {
                    return InteractionResult.PASS;
                }

                if (!this.level().isClientSide) {
                    ShipStations.open(this, slot, player, this.cargo[slot], block, viewer -> this.canUse(viewer, slot, block));
                }
            }
        }

        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    private boolean canUse(Player player, int slot, ItemStack block) {
        return this.isAlive() && this.distanceToSqr(player) < 64.0 && this.fitting(slot) == block;
    }

    void liftStation(int slot) {
        if (fitting(slot).isEmpty()) return;
        spill(slot);
        entityData.set(deckKey(slot),ItemStack.EMPTY);
    }

    private void spill(int slot) {
        this.dropStation(slot, this.fitting(slot));
        Containers.dropContents(this.level(), this, this.cargo[slot]);
        this.cargo[slot].clearContent();
    }

    @Override
    public void remove(RemovalReason reason) {
        if ((reason == RemovalReason.KILLED || reason == RemovalReason.DISCARDED)
            && !this.isRemoved()
            && !this.level().isClientSide
            && this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            this.hardware.drop();

            for (int slot = 0; slot < this.cargo.length; slot++) {
                if (!salvageStation(slot, fitting(slot), cargo[slot])) this.spill(slot);
            }
        }

        super.remove(reason);
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (com.yab1oko.yblkships.drakkar.HullEquipment.use(this,player,hand))
            return InteractionResult.sidedSuccess(level().isClientSide);
        if (this.ready() && this.repair(player, hand)) {
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        } else {
            InteractionResult cleaning = this.growth.shear(player, hand);
            if (cleaning.consumesAction()) {
                return cleaning;
            } else {
                ItemStack held = player.getItemInHand(hand);
                if (this.ready()) {
                    if (held.is(Items.WATER_BUCKET) && player.mayBuild() && !player.isSpectator()) {
                        if (livery() < 0 && paint() >= 0) return HullLivery.apply(this, PAINT, player, hand);
                        InteractionResult washed = paintHull(player, hand);
                        if (!level().isClientSide && washed.consumesAction()) entityData.set(PAINT, -1);
                        return washed;
                    }
                    if (held.getItem() instanceof DyeItem dye && player.mayBuild()) {
                        if (!player.isSecondaryUseActive()) {
                            if (player.mayBuild() && !this.level().isClientSide) {
                                this.entityData.set(PAINT, dye.getDyeColor().getId());
                            }

                            return this.paintHull(player, hand);
                        } else {
                            EntityDataAccessor<Integer> key = COLOR;
                            if (!this.level().isClientSide && (Integer)this.entityData.get(key) != dye.getDyeColor().getId()) {
                                this.entityData.set(key, dye.getDyeColor().getId());
                                if (!player.getAbilities().instabuild) {
                                    held.shrink(1);
                                }
                            }

                            return InteractionResult.sidedSuccess(this.level().isClientSide);
                        }
                    } else if (held.is(Items.LEAD)) {
                        if (!this.level().isClientSide) {
                            this.toggleAnchor(player);
                        }

                        return InteractionResult.sidedSuccess(this.level().isClientSide);
                    } else if (held.is(Items.NAME_TAG)) {
                        return ShipNames.apply(this, player, hand);
                    } else if (player.isSecondaryUseActive() && held.isEmpty()) {
                        if (!this.level().isClientSide) {
                            this.entityData.set(RAISED, !this.raised());
                        }

                        return InteractionResult.sidedSuccess(this.level().isClientSide);
                    } else {
                        return InteractionResult.PASS;
                    }
                } else {
                    if (!this.level().isClientSide && hand == InteractionHand.MAIN_HAND) {
                        int count = (Integer)this.entityData.get(COUNT);
                        held = ShipAssembly.buildingStack(player, hand, this.material(), this.stage() == 3 && count == 0);
                        if (held.isEmpty()) return ShipAssembly.missingTools(player);
                        boolean valid = this.stage() == 3 ? SailWool.accepts(held.getItem(), this.material(), count == 0) : held.is(this.material());
                        if (valid) {
                            if (this.stage() == 3 && count == 0) {
                                this.entityData.set(COLOR, SailWool.color(held.getItem()).getId());
                            }

                            if (!player.getAbilities().instabuild) {
                                held.shrink(1);
                            }

                            this.playSound(SoundEvents.WOOD_PLACE, 0.7F, 1.0F);
                            if (count + 1 >= this.cost()) {
                                this.entityData.set(STEP, this.stage() == 4 ? 6 : this.stage() + 1);
                                this.entityData.set(COUNT, 0);
                            } else {
                                this.entityData.set(COUNT, count + 1);
                            }
                        }

                        this.hint(player);
                    }

                    return InteractionResult.sidedSuccess(this.level().isClientSide);
                }
            }
        }
    }

    protected boolean canAddPassenger(Entity passenger) {
        if (deck.animals.walking(passenger)) return false;
        return this.ready() && this.getPassengers().size() < 5 && !this.isUnderWater();
    }

    protected void positionRider(Entity passenger, MoveFunction callback) {
        Vec3 crossing=Boarding.position(this,passenger);
        if(crossing!=null) {
            callback.accept(passenger,crossing.x,crossing.y,crossing.z);
            return;
        }
        int index = this.seats.index(passenger);
        if (index >= 0) {
            Vec3 seat = this.bench(index).yRot(-this.getYRot() * (float) (Math.PI / 180.0));
            callback.accept(passenger, this.getX() + seat.x, this.getY() + seat.y + (-passenger.getVehicleAttachmentPoint(this).y), this.getZ() + seat.z);
        }
    }

    public boolean rowingBench(Entity rider) { return seats.index(rider) > 0; }

    public Entity rowerAt(float z) {
        int index = z < -15 ? 1 : z < 0 ? 2 : z < 18 ? 3 : 4;
        for (Entity rider : getPassengers()) if (seats.index(rider) == index) return rider;
        return null;
    }

    Vec3 bench(int index) {
        double z = switch (index) {
            case 0 -> -37.0;
            case 1 -> -28.0;
            case 2 -> -10.0;
            case 3 -> 10.0;
            default -> 28.0;
        };
        double y = index == 0 ? 11.8 : (Math.abs(z) > 20.0 ? 10.5 : 9.0);
        return new Vec3(0.0, 0.32F + y * 1.5 / 16.0, z * 1.5 / 16.0);
    }

    public float sailDeployment(float partial) {
        return Mth.lerp(partial, this.oldSail, this.deployed);
    }

    void toggleAnchor(Player player) {
        this.entityData.set(ANCHORED, !this.anchored());
        this.playSound(SoundEvents.CHAIN_PLACE, 0.8F, 1.0F);
        player.displayClientMessage(Component.translatable(this.anchored() ? "ship.yblk_ships.anchor_down" : "ship.yblk_ships.anchor_up"), true);
    }

    void toggleSail() {
        this.entityData.set(RAISED, !this.raised());
    }

    public void move(MoverType type, Vec3 pos) {
        if (type == MoverType.SELF && this.hardware != null) {
            pos = this.hardware.constrain(pos);
        }

        if (this.anchorHolding() && type == MoverType.SELF) {
            pos = new Vec3(0.0, pos.y, 0.0);
            this.setDeltaMovement(0.0, this.getDeltaMovement().y, 0.0);
        }

        if ((type == MoverType.SELF || type == MoverType.PLAYER) && pos.horizontalDistanceSqr() > 0.0) {
            double fraction = HullCollision.moveFraction(this, HULL, pos, 0.0F);
            pos = this.clipMotion(pos, fraction);
        }

        super.move(type, pos);
    }

    @Override
    void furlSails() {
        this.entityData.set(RAISED, false);
    }

    @Override
    public void tick() {
        if (!this.ready()) {
            this.baseTick();
        } else {
            this.growth.tick();
            if (this.level() instanceof ServerLevel sea) {
                this.seats.update(sea);
            }

            this.oldSail = this.deployed;
            this.deployed = Mth.approach(this.deployed, this.raised() ? 1.0F : 0.0F, 0.016666668F);
            this.sailingHelm.advance(this, true, this.deployed, this.anchorHolding(), HULL.halfLength());
            HullBuoyancy.apply(this);
            super.tick();
            if(isRemoved())return;
            this.hardware.tick();
            if(level() instanceof ServerLevel ocean) Boarding.tick(this,ocean);
            if (!this.level().isClientSide) {
                this.deck.acquire();
                this.deck.advance();
            }
        }
    }

    public Item getDropItem() {
        return this.wood().getDeckItem();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compound) {
        this.growth.save(compound);
        super.addAdditionalSaveData(compound);
        compound.put("PlayerSeats", ((CompoundTag)this.entityData.get(PLAYER_SEATS)).copy());
        this.hardware.save(compound);

        for (int slot = 0; slot < this.cargo.length; slot++) {
            CompoundTag data = (CompoundTag)this.fitting(slot).saveOptional(registryAccess());
            NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);

            for (int i = 0; i < 27; i++) {
                items.set(i, this.cargo[slot].getItem(i));
            }

            ContainerHelper.saveAllItems(data, items, registryAccess());
            compound.put("Deck" + slot, data);
        }

        compound.putString("HullWood", this.wood().getSerializedName());
        compound.putInt("HullPaint", this.paint());
        compound.putBoolean("AnchorStage", true);
        compound.putBoolean("Anchored", this.anchored());
        compound.putInt("BuildStage", this.stage());
        compound.putInt("BuildCount", (Integer)this.entityData.get(COUNT));
        compound.putInt("SailColor", this.cloth().getId());
        compound.putBoolean("Raised", this.raised());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compound) {
        this.growth.load(compound);
        super.readAdditionalSaveData(compound);
        this.entityData.set(PLAYER_SEATS, compound.getCompound("PlayerSeats").copy());
        this.hardware.load(compound);
        restoreHullDamage(compound.getFloat("HullDamage"));

        for (int slot = 0; slot < this.cargo.length; slot++) {
            CompoundTag data = compound.getCompound("Deck" + slot);
            this.entityData.set(deckKey(slot), data.contains("id", net.minecraft.nbt.Tag.TAG_STRING)
                    ? com.yab1oko.yblkships.ShipStacks.read(registryAccess(), data) : ItemStack.EMPTY);
            NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
            com.yab1oko.yblkships.ShipStacks.loadCargo(data, items, registryAccess());

            for (int i = 0; i < 27; i++) {
                this.cargo[slot].setItem(i, (ItemStack)items.get(i));
            }
        }

        VanillaWood species = VanillaWood.SPRUCE;

        for (VanillaWood w : VanillaWood.values()) {
            if (w.getSerializedName().equals(compound.getString("HullWood"))) {
                species = w;
            }
        }

        this.entityData.set(WOOD, species.ordinal());
        this.entityData.set(PAINT, compound.contains("HullPaint") ? Mth.clamp(compound.getInt("HullPaint"), -1, 15) : -1);
        int step = compound.getInt("BuildStage");
        this.entityData.set(STEP, !compound.contains("AnchorStage") && step == 6 ? 7 : Mth.clamp(step, 0, 7));
        if (this.stage() == 5) {
            this.entityData.set(STEP, 6);
        }

        this.entityData.set(ANCHORED, this.ready() && compound.getBoolean("Anchored"));
        this.entityData.set(COUNT, this.ready() ? 0 : Mth.clamp(compound.getInt("BuildCount"), 0, this.cost() - 1));
        this.entityData.set(COLOR, Mth.clamp(compound.getInt("SailColor"), 0, 15));
        this.entityData.set(RAISED, !compound.contains("Raised") || compound.getBoolean("Raised"));
    }
}
