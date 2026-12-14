package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.commands.CrewManifest;
import com.yab1oko.yblkships.commands.RaiderPatrol;
import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.commands.ShipNames;
import com.yab1oko.yblkships.common.block.CleatBlock;
import com.yab1oko.yblkships.drakkar.ShipBay;
import com.yab1oko.yblkships.drakkar.ShipFittings;
import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.HullGrowth;
import com.yab1oko.yblkships.physics.HullImpact;
import com.yab1oko.yblkships.physics.HullTarget;
import com.yab1oko.yblkships.physics.RowingSeat;
import com.yab1oko.yblkships.physics.SailForces;
import com.yab1oko.yblkships.physics.SailingOptions;
import com.yab1oko.yblkships.physics.WindField;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.UUID;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.RecordItem;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class SailingShip extends Entity implements HullGrowth.Owner, RaiderShips.Vessel, HullCollision.Vessel, RowingSeat, HullTarget {
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.INT);
    private final HullGrowth growth = new HullGrowth(this, GROWTH);
    static final EntityDataAccessor<Boolean> SAIL = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<Float> BOOM = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.FLOAT);
    static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> MAIN_COLOR = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Integer> JIB_COLOR = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.INT);
    static final EntityDataAccessor<Boolean> ICEBREAKER = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<ItemStack> MAST_BANNER = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.ITEM_STACK);
    private static final TagKey<Item> ICE_UPGRADES = TagKey.create(Registries.ITEM, new ResourceLocation("yblk_ships", "icebreaker_upgrades"));
    static final EntityDataAccessor<Boolean> JIB = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<Boolean> WINDLASS = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.BOOLEAN);
    static final EntityDataAccessor<CompoundTag> FITTINGS = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.COMPOUND_TAG);
    static final EntityDataAccessor<Integer> OARS = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Byte> ROWING_KEYS = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.BYTE);
    final Vec3[] fittingPositions;
    final Map<Integer, ShipBay> bays = new TreeMap<>();
    private final Map<Integer, ItemStack> visibleFittings = new TreeMap<>();
    final com.yab1oko.yblkships.physics.DeckWalking deck = new com.yab1oko.yblkships.physics.DeckWalking(this, FabricShips::syncDeck);
    final String hull;
    final String wood;
    static final EntityDataAccessor<Optional<BlockPos>> LINE_POST = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private double lineLength;
    private boolean anchored;
    private static final EntityDataAccessor<Boolean> RAIDER = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Optional<UUID>> PORT_GUNNER = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<CompoundTag> STATIONS = SynchedEntityData.defineId(SailingShip.class, EntityDataSerializers.COMPOUND_TAG);
    private float rudder;
    private float damage;
    private final RaiderShips.Broadside broadside = new RaiderShips.Broadside();
    private final RaiderPatrol patrol = new RaiderPatrol();
    private int keys;
    private int steps;
    private Vec3 target = Vec3.ZERO;
    private float targetYaw;

    @Override
    public HullGrowth growth() {
        return this.growth;
    }

    public void setOars(int count) {
        this.entityData.set(OARS, Mth.clamp(count, 0, 2));
    }

    Optional<BlockPos> linePost() {
        return (Optional<BlockPos>)this.entityData.get(LINE_POST);
    }

    void tieLine(BlockPos post) {
        this.entityData.set(LINE_POST, Optional.of(post.immutable()));
        this.lineLength = Math.max(2.0, this.position().subtract(Vec3.atCenterOf(post)).horizontalDistance() + 0.5);
    }

    void releaseLine(boolean drop) {
        if (!this.linePost().isEmpty()) {
            this.entityData.set(LINE_POST, Optional.empty());
            if (drop && this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                this.spawnAtLocation(Items.LEAD);
            }
        }
    }

    public Player pilot() {
        if ((Boolean)this.entityData.get(RAIDER)) {
            return null;
        } else {
            CompoundTag stations = (CompoundTag)this.entityData.get(STATIONS);

            for (Entity rider : this.getPassengers()) {
                if (rider instanceof Player player && stations.getInt(player.getStringUUID()) == 0) {
                    return player;
                }
            }

            return null;
        }
    }

    @Override
    public boolean boardMob(Mob mob) {
        if ((RaiderShips.compatible(mob) || (Boolean)this.entityData.get(RAIDER) && RaiderShips.station(mob) >= 0) && mob.startRiding(this)) {
            if ((Boolean)this.entityData.get(RAIDER) && mob.getTags().contains("yblk_ships.port_gunner")) {
                this.entityData.set(PORT_GUNNER, Optional.of(mob.getUUID()));
            }

            mob.getNavigation().stop();
            if ((Boolean)this.entityData.get(RAIDER)) {
                CompoundTag stations = ((CompoundTag)this.entityData.get(STATIONS)).copy();
                stations.putInt(mob.getStringUUID(), RaiderShips.station(mob));
                this.entityData.set(STATIONS, stations);
            }

            return true;
        } else {
            return false;
        }
    }

    @Override
    public void outfit(ServerLevel level, ItemStack banner) {
        this.entityData.set(RAIDER, true);
        this.entityData.set(PAINT, DyeColor.GRAY.getId());
        this.entityData.set(MAIN_COLOR, DyeColor.RED.getId());
        this.entityData.set(JIB_COLOR, DyeColor.BLACK.getId());
        this.entityData.set(SAIL, true);
        this.entityData.set(JIB, true);
        this.entityData.set(WINDLASS, true);
        this.entityData.set(MAST_BANNER, banner);
        this.anchored = false;

        for (int slot : new int[]{9, 7, 10}) {
            ShipBay bay = new ShipBay(this);
            bay.fitting = new ItemStack(slot == 9 ? Items.CHEST : FabricShips.CANNON);
            if (slot == 9) {
                RaiderShips.treasure(level, this, bay.cargo);
            }

            this.bays.put(slot, bay);
        }

        this.syncFittings();
    }

    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && RaiderShips.isRaid(this)) {
            CrewManifest.forget(this);
        }

        super.remove(reason);
    }

    @Override
    public void floodDamage(float fraction) {
        this.damage = Math.max(this.damage, fraction * 15.0F);
    }

    @Override
    public void upgradeHold() {
        ShipBay old = this.bays.get(1);
        if (old != null && old.fitting.is(Items.BARREL) && !this.bays.containsKey(9)) {
            this.bays.remove(1);
            old.fitting = new ItemStack(Items.CHEST);
            this.bays.put(9, old);
            this.syncFittings();
        }
    }

    @Override
    public Vec3 gunPosition(boolean port) {
        int slot = port ? 7 : 10;
        ShipBay gun = this.bays.get(slot);
        return gun != null && gun.fitting.is(FabricShips.CANNON)
            ? this.position().add(this.fittingPositions[slot].yRot((float)(-Math.toRadians(this.getYRot())))).add(0.0, 0.65, 0.0)
            : null;
    }

    @Override
    public Projectile createRound(ServerLevel level) {
        return (Projectile)FabricShips.projectile.create(level);
    }

    SailingShip(EntityType<?> type, Level level, String hull, String wood) {
        super(type, level);
        this.hull = hull;

        this.fittingPositions = switch (hull) {
            case "sloop" -> FittingLayout.SLOOP;
            case "rowboat" -> FittingLayout.ROWBOAT;
            default -> FittingLayout.EMPTY;
        };
        this.wood = wood;
        this.blocksBuilding = true;
    }

    @Override
    public HullCollision.Hull hull() {
        return "rowboat".equals(this.hull) ? HullCollision.Hull.ROWBOAT : HullCollision.Hull.SLOOP;
    }

    protected void defineSynchedData() {
        this.entityData.define(GROWTH, 0);
        this.entityData.define(RAIDER, false);
        this.entityData.define(STATIONS, new CompoundTag());
        this.entityData.define(PORT_GUNNER, Optional.empty());
        this.entityData.define(FITTINGS, new CompoundTag());
        this.entityData.define(LINE_POST, Optional.empty());
        this.entityData.define(OARS, 0);
        this.entityData.define(ROWING_KEYS, (byte)0);
        this.entityData.define(SAIL, false);
        this.entityData.define(BOOM, 0.0F);
        this.entityData.define(PAINT, -1);
        this.entityData.define(MAIN_COLOR, DyeColor.WHITE.getId());
        this.entityData.define(JIB_COLOR, DyeColor.WHITE.getId());
        this.entityData.define(ICEBREAKER, false);
        this.entityData.define(MAST_BANNER, ItemStack.EMPTY);
        this.entityData.define(JIB, false);
        this.entityData.define(WINDLASS, false);
    }

    protected void addAdditionalSaveData(CompoundTag compound) {
        compound.putFloat("HullDamage", this.damage);
        this.growth.save(compound);
        this.broadside.save(compound);
        compound.putBoolean("raiderHull", (Boolean)this.entityData.get(RAIDER));
        compound.put("stations", ((CompoundTag)this.entityData.get(STATIONS)).copy());
        this.entityData.get(PORT_GUNNER).ifPresent(id -> compound.putUUID("portGunner", id));
        this.linePost().ifPresent(pos -> {
            compound.putLong("post", pos.asLong());
            compound.putDouble("lineLength", this.lineLength);
        });
        CompoundTag fittings = new CompoundTag();
        this.bays.forEach((index, bay) -> fittings.put(Integer.toString(index), bay.save()));
        compound.put("bays", fittings);
        compound.putFloat("rudder", this.rudder);
        compound.putInt("oars", (Integer)this.entityData.get(OARS));
        compound.putBoolean("sail", (Boolean)this.entityData.get(SAIL));
        compound.putFloat("boom", (Float)this.entityData.get(BOOM));
        compound.putBoolean("jib", (Boolean)this.entityData.get(JIB));
        compound.putBoolean("anchor", (Boolean)this.entityData.get(WINDLASS));
        compound.putBoolean("anchored", this.anchored);
        compound.putInt("paint", (Integer)this.entityData.get(PAINT));
        compound.putInt("mainColor", (Integer)this.entityData.get(MAIN_COLOR));
        compound.putInt("jibColor", (Integer)this.entityData.get(JIB_COLOR));
        compound.putBoolean("icebreaker", (Boolean)this.entityData.get(ICEBREAKER));
        if (!((ItemStack)this.entityData.get(MAST_BANNER)).isEmpty()) {
            compound.put("mastBanner", ((ItemStack)this.entityData.get(MAST_BANNER)).save(new CompoundTag()));
        }
    }

    protected void readAdditionalSaveData(CompoundTag compound) {
        this.damage = Mth.clamp(compound.getFloat("HullDamage"), 0.0F, 16.0F);
        this.growth.load(compound);
        this.broadside.load(compound);
        this.entityData.set(RAIDER, compound.getBoolean("raiderHull"));
        this.entityData.set(STATIONS, compound.getCompound("stations"));
        this.entityData.set(PORT_GUNNER, compound.hasUUID("portGunner") ? Optional.of(compound.getUUID("portGunner")) : Optional.empty());
        this.rudder = Mth.clamp(compound.getFloat("rudder"), -45.0F, 45.0F);
        this.entityData.set(SAIL, compound.getBoolean("sail"));
        this.entityData.set(BOOM, Mth.clamp(compound.getFloat("boom"), -45.0F, 45.0F));
        this.entityData.set(WINDLASS, compound.getBoolean("anchor"));
        this.entityData.set(JIB, compound.getBoolean("jib"));
        this.anchored = (Boolean)this.entityData.get(WINDLASS) && compound.getBoolean("anchored");
        this.entityData.set(PAINT, compound.contains("paint") ? Mth.clamp(compound.getInt("paint"), -1, 15) : -1);
        this.entityData.set(MAIN_COLOR, Mth.clamp(compound.getInt("mainColor"), 0, 15));
        this.entityData.set(JIB_COLOR, Mth.clamp(compound.getInt("jibColor"), 0, 15));
        this.entityData.set(ICEBREAKER, compound.getBoolean("icebreaker"));
        this.entityData.set(MAST_BANNER, ItemStack.of(compound.getCompound("mastBanner")));
        this.entityData.set(LINE_POST, compound.contains("post") ? Optional.of(BlockPos.of(compound.getLong("post"))) : Optional.empty());
        this.lineLength = Mth.clamp(compound.getDouble("lineLength"), 2.0, 13.0);
        this.setOars(compound.contains("oars") ? compound.getInt("oars") : (this.hull.equals("rowboat") ? 2 : 0));
        this.bays.clear();
        if (compound.contains("bays")) {
            CompoundTag fittings = compound.getCompound("bays");

            for (int i = 0; i < this.fittingPositions.length; i++) {
                if (fittings.contains(Integer.toString(i))) {
                    this.loadBay(i, fittings.getCompound(Integer.toString(i)));
                }
            }
        } else if (this.fittingPositions.length > 0) {
            this.loadBay(0, compound);
        }

        if (compound.getBoolean("cannon") && this.hull.equals("sloop") && this.bays.values().stream().noneMatch(bayx -> bayx.fitting.is(FabricShips.CANNON))) {
            int index = this.firstGunSlot();
            if (index >= 0) {
                ShipBay bay = new ShipBay(this);
                bay.fitting = new ItemStack(FabricShips.CANNON);
                bay.nextShot = compound.getLong("nextShot");
                this.bays.put(index, bay);
            }
        }

        this.syncFittings();
    }

    private void loadBay(int index, CompoundTag tag) {
        ShipBay bay = new ShipBay(this);
        bay.load(tag);
        if (!bay.fitting.isEmpty()) {
            this.bays.put(index, bay);
        }
    }

    private void syncFittings() {
        CompoundTag display = new CompoundTag();
        this.bays.forEach((index, bay) -> {
            CompoundTag fitting = new ItemStack(bay.fitting.getItem()).save(new CompoundTag());
            fitting.putInt("Facing", bay.facing);
            fitting.putBoolean("Lit", bay.furnace.progress.get(0) > 0);
            display.put(Integer.toString(index), fitting);
        });
        this.entityData.set(FITTINGS, display);
    }

    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == FITTINGS && this.visibleFittings != null && this.fittingPositions != null) {
            this.visibleFittings.clear();
            CompoundTag display = (CompoundTag)this.entityData.get(FITTINGS);

            for (int i = 0; i < this.fittingPositions.length; i++) {
                if (display.contains(Integer.toString(i))) {
                    this.visibleFittings.put(i, ItemStack.of(display.getCompound(Integer.toString(i))));
                }
            }
        }
    }

    CompoundTag fittingDisplay(int slot) {
        return ((CompoundTag)this.entityData.get(FITTINGS)).getCompound(Integer.toString(slot));
    }

    Map<Integer, ItemStack> visibleFittings() {
        return this.visibleFittings;
    }

    public static boolean usesFitting(ItemStack item) {
        return ShipFittings.supported(item) || item.is(FabricShips.CANNON) || item.is(FabricShips.CANNONBALL) || item.getItem() instanceof RecordItem;
    }

    SailingShip.SailControl sailAt(Vec3 local) {
        if (!this.hull.equals("sloop")) {
            return null;
        } else {
            double slack = this.level().isClientSide() ? 0.001 : 0.001 + local.horizontalDistance() * 0.02454369260617026;

            for (SailingShip.SailControl control : SailingShip.SailControl.values()) {
                if (control.bounds.inflate(slack, 0.001, slack).contains(local)) {
                    return control;
                }
            }

            return null;
        }
    }

    public Vec3 pickFitting(Vec3 eye, Vec3 end, Player player) {
        float yaw = (float)Math.toRadians(this.getYRot());
        Vec3 localEye = eye.subtract(this.position()).yRot(yaw);
        Vec3 localEnd = end.subtract(this.position()).yRot(yaw);
        Vec3 best = null;
        boolean installing = ShipFittings.supported(player.getMainHandItem())
            || ShipFittings.supported(player.getOffhandItem())
            || player.isHolding(FabricShips.CANNON);

        for (int i = 0; i < this.fittingPositions.length; i++) {
            if ((installing || this.visibleFittings.containsKey(i))
                && (installing || !this.visibleFittings.containsKey(i) || player.isShiftKeyDown() || usesFitting(player.getMainHandItem()))) {
                Vec3 offset = this.fittingPositions[i];
                AABB bounds = new AABB(offset.x - 0.3, offset.y, offset.z - 0.3, offset.x + 0.3, offset.y + 0.58, offset.z + 0.3);
                Vec3 hit = (Vec3)bounds.clip(localEye, localEnd).orElse(null);
                if (hit != null && (best == null || hit.distanceToSqr(localEye) < best.distanceToSqr(localEye))) {
                    best = hit;
                }
            }
        }

        if (player.getMainHandItem().isEmpty() && !player.isShiftKeyDown() && this.canAddPassenger(player)) {
            for (int seat = 0; seat < this.seatCount(); seat++) {
                if (this.seatFree(seat)) {
                    Vec3 hit = (Vec3)this.seatBounds(seat).clip(localEye, localEnd).orElse(null);
                    if (hit != null && (best == null || hit.distanceToSqr(localEye) < best.distanceToSqr(localEye))) {
                        best = hit;
                    }
                }
            }
        }

        if (this.hull.equals("sloop") && player.getMainHandItem().isEmpty()) {
            for (SailingShip.SailControl control : SailingShip.SailControl.values()) {
                Vec3 hit = (Vec3)control.bounds.clip(localEye, localEnd).orElse(null);
                if (hit != null && (best == null || hit.distanceToSqr(localEye) < best.distanceToSqr(localEye))) {
                    best = hit;
                }
            }
        }

        return best == null ? null : this.position().add(best.yRot(-yaw));
    }

    private int seatCount() {
        return this.hull.equals("rowboat") ? 2 : (this.hull.equals("sloop") ? 6 : 0);
    }

    private Vec3 seatPoint(int seat) {
        if (this.hull.equals("rowboat")) {
            return new Vec3(0.0, 0.65, seat == 0 ? 0.65 : -0.95);
        } else {
            return seat == 0 ? new Vec3(0.6, 1.05, -2.3) : this.fittingPositions[seat - 1];
        }
    }

    private AABB seatBounds(int seat) {
        Vec3 at = this.seatPoint(seat);
        return new AABB(at.x - 0.32, at.y - 0.12, at.z - 0.38, at.x + 0.32, at.y + 0.53, at.z + 0.38);
    }

    int seatAt(Vec3 local) {
        double slack = this.level().isClientSide() ? 0.001 : 0.001 + local.horizontalDistance() * 0.02454369260617026;

        for (int seat = 0; seat < this.seatCount(); seat++) {
            if (this.seatBounds(seat).inflate(slack, 0.001, slack).contains(local)) {
                return seat;
            }
        }

        return -1;
    }

    private boolean seatFree(int seat) {
        if (seat == 0) {
            return this.pilot() == null;
        } else {
            CompoundTag stations = (CompoundTag)this.entityData.get(STATIONS);
            return this.getPassengers().stream().noneMatch(rider -> stations.contains(rider.getStringUUID()) && stations.getInt(rider.getStringUUID()) == seat);
        }
    }

    private InteractionResult boardAt(Player player, int seat) {
        if (this.canAddPassenger(player) && this.seatFree(seat)) {
            if (!this.level().isClientSide()) {
                CompoundTag stations = ((CompoundTag)this.entityData.get(STATIONS)).copy();
                stations.putInt(player.getStringUUID(), seat);
                this.entityData.set(STATIONS, stations);
                if (!player.startRiding(this)) {
                    this.forgetSeat(player);
                    return InteractionResult.FAIL;
                }
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide());
        } else {
            return InteractionResult.FAIL;
        }
    }

    private void forgetSeat(Entity rider) {
        if (!this.level().isClientSide() && !(Boolean)this.entityData.get(RAIDER)) {
            CompoundTag stations = ((CompoundTag)this.entityData.get(STATIONS)).copy();
            stations.remove(rider.getStringUUID());
            this.entityData.set(STATIONS, stations);
        }
    }

    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        this.forgetSeat(passenger);
    }

    boolean hasFitting(int slot) {
        return this.visibleFittings.containsKey(slot);
    }

    int hintIcon(int slot, Player player) {
        if (slot >= 0 && !this.visibleFittings.containsKey(slot) && (this.hull.equals("sloop") || this.hull.equals("rowboat"))) {
            ItemStack held = player.getMainHandItem();
            if (!ShipFittings.supported(held) && (!held.is(FabricShips.CANNON) || !this.hull.equals("sloop") || slot < 7)) {
                return held.isEmpty() && !player.isShiftKeyDown() && this.canAddPassenger(player) ? 4 : -1;
            } else {
                return 1;
            }
        } else {
            return -1;
        }
    }

    int closestBay(Vec3 local) {
        int best = -1;
        double distance = 1.44;

        for (int i = 0; i < this.fittingPositions.length; i++) {
            double current = this.fittingPositions[i].distanceToSqr(local);
            if (current < distance) {
                best = i;
                distance = current;
            }
        }

        return best;
    }

    private boolean useBay(int index, Player player, ItemStack held) {
        if (index >= 0 && index < this.fittingPositions.length) {
            ShipBay bay = this.bays.get(index);
            if (bay != null) {
                if (bay.fitting.is(FabricShips.CANNON) && held.is(FabricShips.CANNONBALL)) {
                    return this.fire(index, bay, player, held);
                } else if (player.mayBuild() && held.getItem() instanceof AxeItem) {
                    bay.drop(false);
                    this.bays.remove(index);
                    this.syncFittings();
                    return true;
                } else if (player.mayBuild() && held.is(Items.STICK) && !bay.fitting.is(FabricShips.CANNON)) {
                    bay.facing = bay.facing + 1 & 3;
                    this.syncFittings();
                    return true;
                } else {
                    return bay.use(player, held);
                }
            } else {
                if (held.is(FabricShips.CANNON)) {
                    if (!this.hull.equals("sloop") || index < 7) {
                        return false;
                    }
                } else if (!ShipFittings.supported(held)) {
                    return false;
                }

                bay = new ShipBay(this);
                if (!bay.install(player, held)) {
                    return false;
                } else {
                    this.bays.put(index, bay);
                    this.syncFittings();
                    return true;
                }
            }
        } else {
            return false;
        }
    }

    private int firstGunSlot() {
        for (int i = 7; i < this.fittingPositions.length; i++) {
            if (!this.bays.containsKey(i)) {
                return i;
            }
        }

        return -1;
    }

    private boolean fire(int index, ShipBay gun, Player player, ItemStack ammo) {
        if (this.level().getGameTime() < gun.nextShot) {
            return false;
        } else {
            Cannonball shot = (Cannonball)FabricShips.projectile.create(this.level());
            if (shot == null) {
                return false;
            } else {
                float yaw = (float)(-Math.toRadians(this.getYRot()));
                Vec3 mount = this.fittingPositions[index];
                Vec3 outward = new Vec3(Math.signum(mount.x), 0.0, 0.0).yRot(yaw);
                Vec3 aim = player.getLookAngle();
                if (aim.dot(outward) < 0.35) {
                    aim = outward.add(0.0, aim.y * 0.5, 0.0).normalize();
                }

                shot.setPos(this.position().add(mount.yRot(yaw)).add(0.0, 0.65, 0.0).add(aim.scale(1.0)));
                shot.setOwner(player);
                shot.launchedFrom(this);
                shot.shoot(aim.x, aim.y, aim.z, 1.6F, 0.0F);
                if (!this.level().addFreshEntity(shot)) {
                    return false;
                } else {
                    com.yab1oko.yblkships.drakkar.ShotEffects.flash(level(), shot.position(), aim);
                    gun.nextShot = this.level().getGameTime() + 30L;
                    if (!player.getAbilities().instabuild) {
                        ammo.shrink(1);
                    }

                    this.playSound(SoundEvents.GENERIC_EXPLODE, 1.0F, 1.0F);
                    return true;
                }
            }
        }
    }

    void input(int state) {
        this.keys = state & 15;
    }

    public boolean isPickable() {
        return this.isAlive();
    }

    public boolean canBeCollidedWith() {
        return this.isAlive();
    }

    protected boolean canAddPassenger(Entity passenger) {
        if ((Boolean)this.entityData.get(RAIDER) && passenger instanceof Player) {
            return false;
        } else {
            int capacity = this.hull.equals("rowboat") ? 2 : 6;
            if (!(passenger instanceof Player) && !(Boolean)this.entityData.get(RAIDER) && this.pilot() == null) {
                capacity--;
            }

            return this.getPassengers().size() < capacity;
        }
    }

    @Override
    public boolean isRower(Entity rider) {
        return this.hull.equals("rowboat") && rider == this.pilot();
    }

    @Override
    public float strokePhase(int side, float partialTick) {
        int count = (Integer)this.entityData.get(OARS);
        int state = (Byte)this.entityData.get(ROWING_KEYS);
        int thrust = Boolean.compare((state & 1) != 0, (state & 2) != 0);
        int turn = Boolean.compare((state & 8) != 0, (state & 4) != 0);
        return !RowingSeat.drivesOar(count, side, thrust, turn) ? Float.NaN : (this.tickCount + partialTick) * (thrust < 0 ? -0.36F : 0.36F);
    }

    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (this.isRower(passenger)) {
            passenger.setYRot(this.getYRot() + 180.0F);
            passenger.yRotO = passenger.getYRot();
            passenger.setYHeadRot(passenger.getYRot());
        }
    }

    protected void positionRider(Entity passenger, MoveFunction callback) {
        int index = this.getPassengers().indexOf(passenger);
        if (index >= 0) {
            if (this.isRower(passenger)) {
                passenger.setYBodyRot(this.getYRot() + 180.0F);
            }

            Player pilot = this.pilot();
            if (passenger == pilot) {
                index = 0;
            } else if (pilot == null || this.getPassengers().indexOf(pilot) > index) {
                index++;
            }

            Vec3 seat = index == 0 && this.hull.equals("sloop")
                ? new Vec3(0.6, this.getPassengersRidingOffset(), -2.3)
                : new Vec3(0.0, this.getPassengersRidingOffset(), 0.65 - index * 0.65);
            CompoundTag assigned = (CompoundTag)this.entityData.get(STATIONS);
            if (!(Boolean)this.entityData.get(RAIDER) && assigned.contains(passenger.getStringUUID())) {
                int station = assigned.getInt(passenger.getStringUUID());
                if (station >= 0 && station < this.seatCount()) {
                    Vec3 at = this.seatPoint(station);
                    seat = new Vec3(at.x, this.getPassengersRidingOffset(), at.z);
                }
            }

            if ((Boolean)this.entityData.get(RAIDER)) {
                CompoundTag roles = (CompoundTag)this.entityData.get(STATIONS);
                int station = roles.contains(passenger.getStringUUID())
                    ? roles.getInt(passenger.getStringUUID())
                    : (this.entityData.get(PORT_GUNNER).filter(passenger.getUUID()::equals).isPresent() ? 8 : 11);

                seat = switch (station) {
                    case 0 -> new Vec3(0.6, this.getPassengersRidingOffset(), -2.3);
                    case 5, 6 -> new Vec3(station == 5 ? 0.58 : -0.58, 0.85, 1.4);
                    default -> new Vec3(station == 8 ? 0.8 : -0.8, 0.85, -0.45);
                };
            }

            Vec3 offset = seat.yRot((float)(-Math.toRadians(this.getYRot())));
            callback.accept(passenger, this.getX() + offset.x, this.getY() + offset.y + passenger.getMyRidingOffset(), this.getZ() + offset.z);
        }
    }

    public InteractionResult interactAt(Player player, Vec3 vec, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.getEyePosition().distanceToSqr(this.position().add(vec)) > 36.0) {
            return InteractionResult.FAIL;
        } else if (held.is(Items.NAME_TAG)) {
            return ShipNames.apply(this, player, hand);
        } else if (player.isShiftKeyDown() && held.getItem() instanceof DyeItem dye && this.hull.equals("sloop")) {
            double forward = vec.yRot((float)Math.toRadians(this.getYRot())).z;
            if (!this.level().isClientSide()) {
                this.entityData.set(forward > 0.0 ? JIB_COLOR : MAIN_COLOR, dye.getDyeColor().getId());
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide());
        } else {
            Vec3 localHit = vec.yRot((float)Math.toRadians(this.getYRot()));
            SailingShip.SailControl sail = this.sailAt(localHit);
            if (sail != null && hand == InteractionHand.MAIN_HAND && held.isEmpty()) {
                if (!this.level().isClientSide()) {
                    this.entityData.set(sail.active, !(Boolean)this.entityData.get(sail.active));
                }

                return InteractionResult.sidedSuccess(this.level().isClientSide());
            } else {
                int slot = this.closestBay(localHit);
                if (slot < 0
                    || !ShipFittings.supported(held)
                        && !held.is(FabricShips.CANNON)
                        && (
                            !this.visibleFittings.containsKey(slot)
                                || !(held.getItem() instanceof AxeItem)
                                    && !held.is(Items.STICK)
                                    && !held.is(FabricShips.CANNONBALL)
                                    && !(held.getItem() instanceof RecordItem)
                                    && !player.isShiftKeyDown()
                        )) {
                    if (held.isEmpty() && !player.isShiftKeyDown()) {
                        if (slot >= 0
                            && this.visibleFittings.containsKey(slot)
                            && this.fittingPositions[slot].distanceToSqr(localHit) < 0.5184
                            && (this.level().isClientSide() || this.useBay(slot, player, held))) {
                            return InteractionResult.sidedSuccess(this.level().isClientSide());
                        }

                        int seat = this.seatAt(localHit);
                        if (seat >= 0) {
                            return this.boardAt(player, seat);
                        }
                    }

                    if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty() && this.hull.equals("sloop")) {
                        Vec3 local = vec.yRot((float)Math.toRadians(this.getYRot()));
                        if (local.z > 0.3 && local.x < 0.0 && (Boolean)this.entityData.get(WINDLASS)) {
                            if (!this.level().isClientSide()) {
                                this.anchored = !this.anchored;
                            }

                            return InteractionResult.sidedSuccess(this.level().isClientSide());
                        } else {
                            return InteractionResult.PASS;
                        }
                    } else {
                        return InteractionResult.PASS;
                    }
                } else if (this.level().isClientSide()) {
                    return InteractionResult.SUCCESS;
                } else {
                    return this.useBay(slot, player, held) ? InteractionResult.CONSUME : InteractionResult.FAIL;
                }
            }
        }
    }

    private boolean aboveCrewDeck(Player player) {
        if (!player.isPassenger() && !player.getAbilities().flying) {
            double height = player.getY() - this.getBoundingBox().maxY;
            if (!(height < -0.16) && !(height > 1.3)) {
                Vec3 local = player.position().subtract(this.position()).yRot(this.getYRot() * (float) (Math.PI / 180.0));
                return Math.abs(local.x) <= this.hull().halfWidth() && Math.abs(local.z) <= this.hull().halfLength();
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public boolean hurt(DamageSource source, float amount) {
        if (this.isInvulnerableTo(source) || this.isRemoved()) {
            return false;
        } else if (this.level().isClientSide()) {
            return true;
        } else if (!HullImpact.firstHit(this, source)) {
            return true;
        } else {
            boolean creative = source.getEntity() instanceof Player attacker && attacker.getAbilities().instabuild;
            if (!creative
                || !this.isVehicle()
                || !source.is(DamageTypes.PLAYER_ATTACK)
                || !(source.getDirectEntity() instanceof Player crew && !crew.isShiftKeyDown())
                || crew.getVehicle() != this && !(crew instanceof ServerPlayer walker && this.deck.carries(walker)) && !this.aboveCrewDeck(crew)) {
                this.damage = this.damage + HullImpact.cannonDamage(source, amount, 16.0F);
                if (source.getEntity() instanceof Player attackerx) {
                    attackerx.displayClientMessage(
                        Component.translatable("ship.yblk_ships.hull_condition", new Object[]{Math.max(0, Math.round((16.0F - this.damage) * 100.0F / 16.0F))}),
                        true
                    );
                }

                if (this.damage >= 16.0F || creative && source.is(DamageTypes.PLAYER_ATTACK)) {
                    if (this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                        this.releaseLine(!creative);

                        com.yab1oko.yblkships.drakkar.WreckChest.scatter(this);
                        for (ShipBay bay : this.bays.values()) {
                            bay.wreck(creative);
                        }

                        this.bays.clear();
                        if (!creative) {
                            if (!((ItemStack)this.entityData.get(MAST_BANNER)).isEmpty()) {
                                this.spawnAtLocation(((ItemStack)this.entityData.get(MAST_BANNER)).copy());
                            }

                            for (int i = 0; i < this.entityData.get(OARS); i++) {
                                this.spawnAtLocation(FabricShips.oar());
                            }

                            if ((Boolean)this.entityData.get(WINDLASS)) {
                                this.spawnAtLocation((ItemLike)BuiltInRegistries.ITEM.get(new ResourceLocation("yblk_ships", "anchor")));
                            }
                        }
                    }

                    this.discard();
                }

                return true;
            } else {
                return false;
            }
        }
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        InteractionResult cleaning = this.growth.shear(player, hand);
        if (cleaning.consumesAction()) {
            return cleaning;
        } else if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        } else {
            ItemStack held = player.getItemInHand(hand);
            if (this.damage > 0.0F && player.mayBuild() && held.is(ItemTags.PLANKS)) {
                this.damage = Math.max(0.0F, this.damage - 4.0F);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }

                player.displayClientMessage(
                    Component.translatable("ship.yblk_ships.hull_condition", new Object[]{Math.round((16.0F - this.damage) * 100.0F / 16.0F)}), true
                );
                return InteractionResult.CONSUME;
            } else if (held.is(Items.NAME_TAG)) {
                return ShipNames.apply(this, player, hand);
            } else {
                if (this.hull.equals("sloop") && held.is(ICE_UPGRADES) && !(Boolean)this.entityData.get(ICEBREAKER)) {
                    this.entityData.set(ICEBREAKER, true);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                } else if (this.hull.equals("sloop") && held.getItem() instanceof BannerItem) {
                    ItemStack old = (ItemStack)this.entityData.get(MAST_BANNER);
                    this.entityData.set(MAST_BANNER, held.copyWithCount(1));
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                        if (!old.isEmpty() && !player.getInventory().add(old.copy())) {
                            player.drop(old.copy(), false);
                        }
                    }
                } else if (this.hull.equals("rowboat") && held.is(FabricShips.oar()) && (Integer)this.entityData.get(OARS) < 2) {
                    this.setOars((Integer)this.entityData.get(OARS) + 1);
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                } else if (held.is(Items.LEAD)) {
                    DockLines.select(this, player, held);
                } else if (held.is(FabricShips.CANNON)) {
                    if (!this.useBay(this.firstGunSlot(), player, held)) {
                        return InteractionResult.PASS;
                    }
                } else {
                    if (held.is(FabricShips.CANNONBALL)) {
                        for (Entry<Integer, ShipBay> slot : this.bays.entrySet()) {
                            if (slot.getValue().fitting.is(FabricShips.CANNON)) {
                                return this.fire(slot.getKey(), slot.getValue(), player, held) ? InteractionResult.CONSUME : InteractionResult.PASS;
                            }
                        }

                        return InteractionResult.PASS;
                    }

                    if (held.is((Item)BuiltInRegistries.ITEM.get(new ResourceLocation("yblk_ships", "anchor")))) {
                        if (!(Boolean)this.entityData.get(WINDLASS) && !player.getAbilities().instabuild) {
                            held.shrink(1);
                        }

                        this.entityData.set(WINDLASS, true);
                        this.anchored = !this.anchored;
                        player.displayClientMessage(
                            Component.translatable(this.anchored ? "message.yblk_ships.anchor_down" : "message.yblk_ships.anchor_up"), true
                        );
                    } else {
                        if (!(held.getItem() instanceof DyeItem dye)) {
                            if (!held.isEmpty() && this.useBay(0, player, held)) {
                                return InteractionResult.CONSUME;
                            }

                            return InteractionResult.PASS;
                        }

                        this.entityData.set(PAINT, dye.getDyeColor().getId());
                        if (!player.getAbilities().instabuild) {
                            held.shrink(1);
                        }
                    }
                }

                return InteractionResult.CONSUME;
            }
        }
    }

    public void lerpTo(double x, double y, double z, float yRot, float xRot, int lerpSteps, boolean teleport) {
        this.target = new Vec3(x, y, z);
        this.targetYaw = yRot;
        this.steps = Math.max(1, lerpSteps);
    }

    public void tick() {
        this.growth.tick();
        super.tick();
        if (this.level() instanceof ServerLevel server) {
            boolean ovensChanged = false;

            for (ShipBay bay : this.bays.values()) {
                if (com.yab1oko.yblkships.drakkar.ShipFurnace.supported(bay.fitting)) {
                    boolean lit = bay.furnace.progress.get(0) > 0;
                    bay.furnace.tick(server, bay.fitting);
                    ovensChanged |= lit != bay.furnace.progress.get(0) > 0;
                } else if (bay.fitting.is(Items.BREWING_STAND)) {
                    bay.tickBrewing();
                }
            }

            if (ovensChanged) {
                this.syncFittings();
            }

            this.broadside.tick(server, this, this);
            RaiderShips.pickup(server, this, this);
            this.deck.acquire();
            Vec3 before = this.position();
            float oldYaw = this.getYRot();
            double deckTop = this.getBoundingBox().maxY;
            double reach = Math.hypot(this.hull().halfLength(), this.hull().halfWidth());
            AABB area = new AABB(this.getX() - reach, deckTop - 0.18, this.getZ() - reach, this.getX() + reach, deckTop + 0.18, this.getZ() + reach);
            List<Mob> mobs = server.getEntitiesOfClass(
                Mob.class, area, mobx -> !mobx.isPassenger() && mobx.getDeltaMovement().y <= 0.08 && Math.abs(mobx.getY() - deckTop) <= 0.18
            );
            this.moveShip(server);

            for (Mob mob : mobs) {
                Vec3 local = mob.position().subtract(before).yRot((float)Math.toRadians(oldYaw));
                if (!(Math.abs(local.x) > this.hull().halfWidth()) && !(Math.abs(local.z) > this.hull().halfLength())) {
                    Vec3 feet = this.position().add(local.yRot((float)(-Math.toRadians(this.getYRot()))));
                    mob.setPos(feet.x, this.getBoundingBox().maxY, feet.z);
                    mob.setOnGround(true);
                    mob.fallDistance = 0.0F;
                    mob.setDeltaMovement(mob.getDeltaMovement().multiply(1.0, 0.0, 1.0));
                }
            }

            this.deck.advance();
        } else if (this.steps > 0) {
            Vec3 correction = this.target.subtract(this.position()).scale(1.0 / this.steps);
            double distance = correction.length();
            if (distance > 0.48 && distance < 16.0) {
                this.steps = Math.max(this.steps, (int)Math.ceil(this.position().distanceTo(this.target) / 0.48));
            }

            this.setPos(this.position().lerp(this.target, 1.0 / this.steps));
            this.setYRot(this.getYRot() + Mth.wrapDegrees(this.targetYaw - this.getYRot()) / this.steps--);
        }
    }

    private void moveShip(ServerLevel server) {
        if (this.pilot() == null) {
            this.keys = 0;
        }

        int thrust = ((this.keys & 1) != 0 ? 1 : 0) - ((this.keys & 2) != 0 ? 1 : 0);
        int turn = ((this.keys & 8) != 0 ? 1 : 0) - ((this.keys & 4) != 0 ? 1 : 0);
        Vec3 velocity = this.getDeltaMovement();
        float rotation = 0.0F;
        BlockPos sample = BlockPos.containing(this.getX(), this.getY() - 0.12, this.getZ());
        FluidState fluid = this.level().getFluidState(sample);
        this.entityData.set(ROWING_KEYS, (byte)(this.hull.equals("rowboat") && fluid.is(FluidTags.WATER) ? this.keys : 0));
        if (fluid.is(FluidTags.WATER)) {
            rotation = turn * (float)Math.min(2.0, 0.6 + velocity.horizontalDistance() * 3.0);
            if (!this.hull.equals("sloop")) {
                if (this.hull.equals("rowboat")) {
                    double angle = Math.toRadians(this.getYRot());
                    double impulse = thrust * 0.025 * (this.entityData.get(OARS) == 0 ? 0.625 : 1.0);
                    velocity = velocity.add(-Math.sin(angle) * impulse, 0.0, Math.cos(angle) * impulse);
                    if (SailingOptions.current().windAffectsBoatsWithNoAnchor() && !this.anchored) {
                        WindField wind = DimensionWind.sample(server, this.blockPosition());
                        double windAngle = Math.toRadians(wind.yaw());
                        velocity = velocity.add(-Math.sin(windAngle) * wind.speed() * 5.0E-4, 0.0, Math.cos(windAngle) * wind.speed() * 5.0E-4);
                    }
                }
            } else {
                SailingOptions options = SailingOptions.current();
                WindField wind = DimensionWind.sample(server, this.blockPosition());
                float sheet = Mth.clamp(Math.abs((Float)this.entityData.get(BOOM)) + thrust, 0.0F, 45.0F);
                float boom = options.signedSheet(this.getYRot(), wind.yaw(), sheet);
                if (thrust == 0 && options.autoTrim()) {
                    boom = Mth.approach(boom, options.trim(this.getYRot(), wind.yaw()), 0.5F);
                }

                if (turn != 0) {
                    this.rudder = Mth.clamp(this.rudder + turn * (this.rudder * turn < 0.0F ? 2 : 1), -45.0F, 45.0F);
                } else if (!options.keepRudder()) {
                    this.rudder = Mth.approach(this.rudder, 0.0F, 0.3F);
                }

                rotation = options.rudderTurn(this.rudder, velocity.horizontalDistance());
                if ((Boolean)this.entityData.get(SAIL) || (Boolean)this.entityData.get(JIB)) {
                    rotation += options.helm(this.getYRot(), wind.yaw(), velocity.horizontalDistance());
                }

                this.entityData.set(BOOM, boom);
                if (this.pilot() == null || !(Boolean)this.entityData.get(SAIL) && !(Boolean)this.entityData.get(JIB)) {
                    rotation = 0.0F;
                    velocity = velocity.horizontalDistanceSqr() < 4.0E-6 ? new Vec3(0.0, velocity.y, 0.0) : velocity.multiply(0.84, 1.0, 0.84);
                } else {
                    velocity = velocity.add(
                        SailForces.thrust(
                            this.getYRot(), wind.yaw(), wind.speed(), velocity, boom, (Boolean)this.entityData.get(SAIL), (Boolean)this.entityData.get(JIB)
                        )
                    );
                }
            }

            double surface = sample.getY() + fluid.getHeight(this.level(), sample);
            velocity = velocity.multiply(0.93, 0.4, 0.93).add(0.0, Mth.clamp((surface - 0.12 - this.getY()) * 0.35, -0.08, 0.08), 0.0);
        } else {
            velocity = velocity.add(0.0, -0.04, 0.0).scale(0.98);
        }

        Optional<BlockPos> line = this.linePost();
        if (line.isPresent()) {
            BlockPos post = line.get();
            if (server.hasChunkAt(post) && !(server.getBlockState(post).getBlock() instanceof CleatBlock)) {
                this.releaseLine(true);
            } else {
                velocity = DockLines.restrain(this.position(), velocity, post, this.lineLength);
            }
        }

        if ((Boolean)this.entityData.get(RAIDER)) {
            velocity = this.patrol.steer(server, this, velocity.y);
            rotation = this.patrol.turn;
        } else if (this.anchored) {
            velocity = velocity.multiply(0.05, 1.0, 0.05);
            rotation = 0.0F;
        }

        if ((Boolean)this.entityData.get(ICEBREAKER) && velocity.horizontalDistanceSqr() > 1.0E-6) {
            Vec3 bow = this.position().add(new Vec3(0.0, 0.0, this.hull().halfLength()).yRot((float)(-Math.toRadians(this.getYRot()))));
            BlockPos center = BlockPos.containing(bow);

            for (BlockPos pos : BlockPos.betweenClosed(center.offset(-1, -1, -1), center.offset(1, 0, 1))) {
                if (server.getBlockState(pos).is(Blocks.ICE)) {
                    server.setBlockAndUpdate(pos, Blocks.WATER.defaultBlockState());
                }
            }
        }

        double fraction = HullCollision.moveFraction(this, this.hull(), velocity, rotation);
        this.setYRot(this.getYRot() + (float)(fraction * rotation));
        this.move(MoverType.SELF, velocity.multiply(fraction, 1.0, fraction));
        this.setDeltaMovement(fraction < 1.0 ? velocity.multiply(0.0, 1.0, 0.0) : velocity);
    }

    static enum SailControl {
        MAIN(1.8, 2.625, SailingShip.SAIL),
        JIB(3.1, 1.0, SailingShip.JIB);

        final AABB bounds;
        final EntityDataAccessor<Boolean> active;

        private SailControl(double z, double y, EntityDataAccessor<Boolean> active) {
            this.bounds = new AABB(-0.4, y, z - 0.4, 0.4, y + 0.8, z + 0.4);
            this.active = active;
        }
    }
}
