package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.HullImpact;
import com.yab1oko.yblkships.physics.HullTarget;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public abstract class WoodenShip extends Boat implements com.yab1oko.yblkships.drakkar.HullEquipment, HullTarget, CaptainApi.Vessel {
    private final CaptainHelm captainHelm = new CaptainHelm();
    private static final EntityDataAccessor<CompoundTag> SCARS = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.COMPOUND_TAG);
    public CompoundTag hullScars() { return entityData.get(SCARS); }
    void hullScars(CompoundTag state) { entityData.set(SCARS,state); }
    NavalBattle battle;
    public boolean inFactionBattle() { return battle!=null; }
    public boolean engagedWith(WoodenShip other) { return battle!=null && other!=this && other.battle==battle; }
    boolean restorePilot(net.minecraft.world.entity.Mob npc) { return false; }
    private static final EntityDataAccessor<CompoundTag> PASSAGE = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.COMPOUND_TAG);
    CompoundTag transfer() { return entityData.get(PASSAGE); }
    void transfer(CompoundTag tag) { entityData.set(PASSAGE,tag); }
    /** One full NPC stroke per 32 ticks. Keep player input and propulsion unchanged. */
    @Override public float getRowingTime(int side, float partialTick) {
        float phase = super.getRowingTime(side, partialTick);
        return getControllingPassenger() instanceof net.minecraft.world.entity.Mob ? phase * .5F : phase;
    }

    @Override public void setPaddleState(boolean left, boolean right) {
        super.setPaddleState(captainHelm.left(left),captainHelm.right(right));
    }
    @Override public CaptainHelm captainHelm() { return captainHelm; }
    @Override public boolean captainAnchor() { return anchorCommand(); }
    private static final EntityDataAccessor<Boolean> IRON_BOW = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.BOOLEAN);
    public boolean ironBow() { return entityData.get(IRON_BOW); }
    public void fitBow() { entityData.set(IRON_BOW,true); }

    private static final EntityDataAccessor<Integer> LIVERY = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<ItemStack> MAIN_FLAG = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<ItemStack> FORE_FLAG = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Float> DAMAGE = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> OPEN = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HEADING = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> LIT_OVENS = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> FACING = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<CompoundTag> GUNS = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.COMPOUND_TAG);
    private final int[] viewers = new int[32];
    private final float[] lids = new float[32];
    private final float[] previousLids = new float[32];
    protected static final EntityDataAccessor<Integer> SLEEPER = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.INT);
    private final Map<Integer, ShipBay> specialistStations = new HashMap<>();
    private final Map<Integer, ShipFurnace> ovens = new HashMap<>();
    private final Map<Integer, ItemStack> ovenTypes = new HashMap<>();
    private static final EntityDataAccessor<Float> SHEET_ANGLE = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.FLOAT);
    private final com.yab1oko.yblkships.physics.AnchorGear anchor = new com.yab1oko.yblkships.physics.AnchorGear();
    private static final EntityDataAccessor<Boolean> BOTTOM = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> RODE = SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.FLOAT);

    public boolean anchorHolding() {
        return anchor.holding() && anchorCommand();
    }

    boolean anchorCommand() {
        return this instanceof Coaster c && c.anchored() || this instanceof Brig b && b.anchored() || this instanceof Drakkar d && d.anchored();
    }
    private float oldSheet;
    private float windSheet;
    private static final float LIMIT = 40.0F;
    public void repairPlate() { entityData.set(DAMAGE,Math.max(0F,entityData.get(DAMAGE)-maxHull()*.10F)); }
    public void repairTimber() {
        float left=damageFraction()-.20F;
        entityData.set(DAMAGE,left<1e-6F?0F:left*maxHull());
    }
    public float maxHull() {
        float capacity = LIMIT * strengthMultiplier();
        if (this instanceof Drakkar d && d.hardware()!=null)
            for (int i=0;i<d.hardware().size();i++) if (d.hardware().installed(i)) capacity += 2;
        return capacity;
    }

    void restoreHullDamage(float damage) {
        entityData.set(DAMAGE,Mth.clamp(damage,0F,maxHull()));
    }

    void limitHullDamage() {
        entityData.set(DAMAGE,Math.min(entityData.get(DAMAGE),maxHull()-1));
    }

    public int livery() {
        return (Integer)this.entityData.get(LIVERY);
    }

    protected InteractionResult paintHull(Player player, InteractionHand hand) {
        return HullLivery.apply(this, LIVERY, player, hand);
    }

    public ItemStack flag(boolean fore) {
        return (ItemStack)this.entityData.get(fore ? FORE_FLAG : MAIN_FLAG);
    }

    InteractionResult useFlag(boolean fore, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        ItemStack old = this.flag(fore);
        boolean install = held.getItem() instanceof BannerItem;
        if (install || held.is(Items.SHEARS) && !old.isEmpty()) {
            if (!this.level().isClientSide) {
                ItemStack next = install ? held.copyWithCount(1) : ItemStack.EMPTY;
                this.entityData.set(fore ? FORE_FLAG : MAIN_FLAG, next);
                if (install && !player.getAbilities().instabuild) {
                    held.shrink(1);
                }

                if (!old.isEmpty() && !player.getInventory().add(old.copy())) {
                    player.drop(old.copy(), false);
                }
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide);
        } else {
            return InteractionResult.PASS;
        }
    }

    CompoundTag gunSettings() {
        return (CompoundTag)this.entityData.get(GUNS);
    }

    void setGunSettings(CompoundTag guns) {
        this.entityData.set(GUNS, guns);
    }

    protected Vec3 pillow() {
        return this.position();
    }

    protected Vec3 berthExit() {
        return this.position();
    }

    public static WoodenShip berthOf(LivingEntity sleeper) {
        if (sleeper instanceof Player && sleeper.isSleeping()) {
            for (WoodenShip ship : sleeper.level().getEntitiesOfClass(WoodenShip.class, sleeper.getBoundingBox().inflate(7.0))) {
                if ((Integer)ship.entityData.get(SLEEPER) == sleeper.getId()) {
                    return ship;
                }
            }

            return null;
        } else {
            return null;
        }
    }

    InteractionResult restInBerth(ServerPlayer visitor) {
        if ((Integer)this.entityData.get(SLEEPER) >= 0) {
            visitor.displayClientMessage(Component.translatable("block.minecraft.bed.occupied"), true);
            return InteractionResult.CONSUME;
        } else {
            ServerLevel sea = visitor.serverLevel();
            if (sea.dimensionType().bedWorks() && !sea.isDay()) {
                if (!visitor.isCreative()
                    && !sea.getEntitiesOfClass(
                            Monster.class, visitor.getBoundingBox().inflate(8.0, 5.0, 8.0), monster -> monster.isPreventingPlayerRest(visitor)
                        )
                        .isEmpty()) {
                    visitor.displayClientMessage(Component.translatable("block.minecraft.bed.not_safe"), true);
                } else {
                    Vec3 pillow = this.pillow();
                    BlockPos pos = BlockPos.containing(pillow);
                    if (!sea.getBlockState(pos).getCollisionShape(sea, pos).isEmpty()) {
                        return InteractionResult.FAIL;
                    }

                    this.entityData.set(SLEEPER, visitor.getId());
                    visitor.startSleeping(pos);
                    visitor.setPos(pillow);
                    sea.updateSleepingPlayerList();
                }
            } else {
                visitor.displayClientMessage(Component.translatable("block.minecraft.bed.no_sleep"), true);
            }

            return InteractionResult.CONSUME;
        }
    }

    private void updateBerth() {
        int id = (Integer)this.entityData.get(SLEEPER);
        if (id >= 0) {
            if (this.level().getEntity(id) instanceof Player visitor && visitor.isAlive()) {
                if (visitor.isSleeping()) {
                    Vec3 p = this.pillow();
                    visitor.setSleepingPos(BlockPos.containing(p));
                    visitor.setPos(p);
                    visitor.setDeltaMovement(Vec3.ZERO);
                    visitor.fallDistance = 0.0F;
                    return;
                }

                if (visitor instanceof ServerPlayer awake && awake.distanceToSqr(this) < 80.0) {
                    Vec3 aisle = this.berthExit();
                    awake.teleportTo(awake.serverLevel(), aisle.x, aisle.y, aisle.z, this.getYRot(), 0.0F);
                }
            }

            if (!this.level().isClientSide) {
                this.entityData.set(SLEEPER, -1);
            }
        }
    }

    private boolean specialist(ItemStack stack) {
        Item item = stack.getItem();
        return ShipFittings.isShulker(stack)
            || item == Items.JUKEBOX
            || item == Items.NOTE_BLOCK
            || item == Items.BREWING_STAND
            || item == Items.GRINDSTONE
            || item == Items.SMITHING_TABLE
            || item == Items.ENDER_CHEST;
    }

    ItemStack installStation(int slot, Player player, ItemStack held) {
        if (this.specialist(held)) {
            ShipBay bay = new ShipBay(this);
            bay.install(player, held);
            this.specialistStations.put(slot, bay);
            return new ItemStack(bay.fitting.getItem());
        } else {
            ItemStack copy = held.copyWithCount(1);
            if (!player.getAbilities().instabuild) {
                held.shrink(1);
            }

            return copy;
        }
    }

    boolean useSpecialist(int slot, Player player, InteractionHand hand) {
        ShipBay bay = this.specialistStations.get(slot);
        if (bay == null) {
            return false;
        } else {
            bay.use(player, player.getItemInHand(hand));
            return true;
        }
    }

    boolean salvageStation(int slot, ItemStack fitting, SimpleContainer storage) {
        ShipBay bay = specialistStations.get(slot);
        ShipFurnace oven = ovens.get(slot);
        if (bay != null) {
            if (!bay.salvage()) return false;
            specialistStations.remove(slot);
            bay.drop(true);
        } else if (oven != null && ShipFurnace.supported(fitting)) {
            if (!WreckChest.salvage(this, fitting, oven)) return false;
            oven.invalidate();
            dropOven(slot);
        } else {
            return WreckChest.salvage(this, fitting, storage);
        }
        // A fishing launch may also hold a separate catch.
        if (!storage.isEmpty()) Containers.dropContents(level(), this, storage);
        return true;
    }

    void dropStation(int slot, ItemStack fitting) {
        ShipBay bay = this.specialistStations.remove(slot);
        if (bay != null) {
            bay.drop(false);
        } else if (!fitting.isEmpty()) {
            this.spawnAtLocation(fitting.copy());
        }

        this.dropOven(slot);
    }

    public boolean stationLit(int slot) {
        return ((Integer)this.entityData.get(LIT_OVENS) & 1 << slot) != 0;
    }

    boolean rotateStation(int slot, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (player.mayBuild() && (held.is(Items.STICK) || player.isShiftKeyDown() && held.isEmpty())) {
            if (!this.level().isClientSide) {
                this.setFacing(slot, this.stationFacing(slot) + 1);
            }

            return true;
        } else {
            return false;
        }
    }

    void faceStation(int slot, Player player) {
        this.setFacing(slot, Math.round((player.getYRot() - this.getYRot()) / 90.0F));
    }

    private void setFacing(int slot, int direction) {
        int offset = 2 * slot;
        long facing = direction & 3;
        this.entityData.set(FACING, (Long)this.entityData.get(FACING) & ~(3L << offset) | facing << offset);
    }

    public int stationFacing(int slot) {
        return (int)((Long)this.entityData.get(FACING) >>> 2 * slot & 3L);
    }

    public float lid(int slot, float partial) {
        return Mth.lerp(partial, this.previousLids[slot], this.lids[slot]);
    }

    void viewing(int slot, int change) {
        if (!this.level().isClientSide) {
            this.viewers[slot] = Math.max(0, this.viewers[slot] + change);
            if (this.viewers[slot] == 1 && change > 0 || this.viewers[slot] == 0 && change < 0) {
                this.level()
                    .playSound(
                        null,
                        this.getX(),
                        this.getY(),
                        this.getZ(),
                        change > 0 ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE,
                        SoundSource.BLOCKS,
                        0.55F,
                        0.95F + this.random.nextFloat() * 0.1F
                    );
            }

            int bits = (Integer)this.entityData.get(OPEN);
            int bit = 1 << slot;
            this.entityData.set(OPEN, this.viewers[slot] > 0 ? bits | bit : bits & ~bit);
        }
    }

    SimpleContainer container(int slot) {
        return new SimpleContainer(27) {
            public void startOpen(Player player) {
                WoodenShip.this.viewing(slot, 1);
            }

            public void stopOpen(Player player) {
                WoodenShip.this.viewing(slot, -1);
            }
        };
    }

    public void push(Entity entity) {
        if (entity instanceof Player walker && this instanceof HullCollision.Vessel vessel) {
            Vec3 local = walker.position().subtract(this.position()).yRot(this.getYRot() * (float) (Math.PI / 180.0));
            double floor = this instanceof Coaster c ? c.floorHeight(local.z) : (this instanceof Brig b ? b.deckHeight(local.z) : this.getBbHeight());
            if (Math.abs(local.y - floor) < 0.18 && Math.abs(local.x) <= vessel.hull().halfWidth() && Math.abs(local.z) <= vessel.hull().halfLength()) {
                return;
            }
        }

        super.push(entity);
    }

    abstract void furlSails();

    public void baseTick() {
        super.baseTick();
        if (!level().isClientSide) workSite = CabinEntrance.workSite(this, workSite);
    }

    @Override
    public void tick() {

        if (!level().isClientSide) updateRig();
        if(!hullScars().isEmpty()) {
            HullLeaks.tick(this);
            if(isRemoved())return;
        }
        if (level() instanceof ServerLevel sea && (this instanceof Brig || this instanceof Coaster || this instanceof Drakkar)) {
            boolean ready = this instanceof Drakkar d ? d.ready() : this instanceof Brig b ? b.assembly().ready() : ((Coaster)this).assembly().ready();
            if (ready) {
                Vec3 desk = this instanceof Drakkar ? Drakkar.LOGBOOK : this instanceof Brig ? new Vec3(0, 1.76, -8.77) : new Vec3(-.03, 2.43, -5.1);
                chartTable = CabinEntrance.seat(sea, this, null, chartTable, ChartCourse.ROLE - 90, desk);
            } else if (chartTable != null) {
                chartTable.discard();
                chartTable = null;
            }
        }
        float previousHeading = this.getYRot();
        super.tick();
        if (this.level().isClientSide) {
            float heading = (Float)this.entityData.get(HEADING);
            if (Float.isFinite(heading)) {
                this.setYRot(this.tickCount <= 1 ? heading : Mth.rotLerp(0.35F, previousHeading, heading));
            }
        } else {
            this.entityData.set(HEADING, this.getYRot());
        }

        if ((Integer)this.entityData.get(SLEEPER) >= 0) {
            this.updateBerth();
        }

        if (!this.level().isClientSide) {
            for (ShipBay bay : this.specialistStations.values()) {
                if (bay.fitting.is(Items.BREWING_STAND)) {
                    bay.tickBrewing();
                }
            }

            int lit = 0;

            for (Entry<Integer, ShipFurnace> entry : this.ovens.entrySet()) {
                int slot = entry.getKey();
                ShipFurnace oven = entry.getValue();
                oven.tick(this.level(), this.ovenTypes.get(slot));
                if (oven.progress.get(0) > 0) {
                    lit |= 1 << slot;
                }
            }

            this.entityData.set(LIT_OVENS, lit);
        } else {
            this.updateRig();
            int bits = (Integer)this.entityData.get(OPEN);

            for (int i = 0; i < this.lids.length; i++) {
                this.previousLids[i] = this.lids[i];
                this.lids[i] = Mth.approach(this.lids[i], (bits & 1 << i) == 0 ? 0.0F : 1.0F, 0.1F);
            }
        }
    }

    ShipFurnace oven(int slot, ItemStack type) {
        this.ovenTypes.put(slot, type.copyWithCount(1));
        return this.ovens.computeIfAbsent(slot, key -> new ShipFurnace(this));
    }

    void dropOven(int slot) {
        ShipFurnace oven = this.ovens.remove(slot);
        this.ovenTypes.remove(slot);
        if (oven != null) {
            Containers.dropContents(this.level(), this, oven);
            oven.awardExperience();
        }
    }

    void setSheetAngle(float degrees) {
        this.entityData.set(SHEET_ANGLE, degrees);
    }

    public float damageFraction() {
        return (Float)this.entityData.get(DAMAGE) / maxHull();
    }

    private void updateRig() {
        this.oldSheet = this.windSheet;
        float target = (Float)this.entityData.get(SHEET_ANGLE);
        this.windSheet = Mth.approach(this.windSheet, target, 1.25F);
        advanceAnchor();
    }

    public final void advanceAnchor() {
        anchor.advance(this,anchorCommand(),anchorOrigin(),RODE,BOTTOM);
    }

    public Vec3 anchorOrigin() {
        Vec3 offset = this instanceof Coaster
            ? new Vec3(1.5375, 1.39375F, 4.65625)
            : (this instanceof Brig ? new Vec3(3.140625, 1.55, 4.92375) : Drakkar.ANCHOR_LEAD);
        return this.position().add(offset.yRot(-this.getYRot() * (float) (Math.PI / 180.0)));
    }

    public float anchorTravel(float partial) {
        return anchor.travel(partial);
    }

    public float windSheet(float partial) {
        return Mth.lerp(partial, this.oldSheet, this.windSheet);
    }

    private static final EntityDataAccessor<java.util.Optional<net.minecraft.core.BlockPos>> DESTINATION =
        SynchedEntityData.defineId(WoodenShip.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private CabinEntrance chartTable;

    private static final EntityDataAccessor<CompoundTag> ROUTE =
        net.minecraft.network.syncher.SynchedEntityData.defineId(WoodenShip.class, net.minecraft.network.syncher.EntityDataSerializers.COMPOUND_TAG);

    public abstract com.yab1oko.yblkships.util.VanillaWood wood();
    public CompoundTag route() { return entityData.get(ROUTE); }
    void setRoute(CompoundTag route) { entityData.set(ROUTE, route); }

    public net.minecraft.core.BlockPos destination() {
        return entityData.get(DESTINATION).orElse(null);
    }

    void setDestination(net.minecraft.core.BlockPos target) {
        entityData.set(DESTINATION, java.util.Optional.ofNullable(target));
    }

    protected WoodenShip(EntityType<? extends Boat> type, Level level) {
        super(type, level);
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(IRON_BOW,false);
        builder.define(LIVERY, -1);
        builder.define(MAIN_FLAG, ItemStack.EMPTY);
        builder.define(FORE_FLAG, ItemStack.EMPTY);
        builder.define(SLEEPER, -1);
        builder.define(SHEET_ANGLE, 0.0F);
        builder.define(RODE, 0F);
        builder.define(BOTTOM, false);
        builder.define(SCARS,new CompoundTag());
        builder.define(PASSAGE,new CompoundTag());
        builder.define(GUNS, new CompoundTag());
        builder.define(DAMAGE, 0.0F);
        builder.define(OPEN, 0);
        builder.define(LIT_OVENS, 0);
        builder.define(HEADING, Float.NaN);
        builder.define(ROUTE, new CompoundTag());
        builder.define(DESTINATION, java.util.Optional.empty());
        builder.define(FACING, 0L);
    }

    @Override
    public void move(net.minecraft.world.entity.MoverType type,Vec3 motion) {
        if(type==net.minecraft.world.entity.MoverType.SELF && !level().isClientSide)
            motion=HullLeaks.motion(this,motion);
        super.move(type,motion);
    }

    protected void floodHull(float fraction) {
        this.entityData.set(DAMAGE, Math.max((Float)this.entityData.get(DAMAGE), Math.min(maxHull()-1, maxHull() * fraction)));
    }

    public boolean hurt(DamageSource source, float amount) {
        if (this.isRemoved() || amount <= 0.0F || this.isInvulnerableTo(source)) {
            return false;
        } else if (this.level().isClientSide) {
            return true;
        } else if (!HullImpact.firstHit(this, source)) {
            return true;
        } else {
            float damage = Math.min(maxHull(), (Float)this.entityData.get(DAMAGE) + HullImpact.deckDamage(this, source, amount, LIMIT));
            if (damage > entityData.get(DAMAGE)) HullLeaks.interruptRepair(this);
            this.entityData.set(DAMAGE, damage);
            if(source.getDirectEntity() instanceof HullImpact ball && damage<maxHull())
                HullLeaks.strike(this,source.getDirectEntity().position(),ball.contactNormal(this));
            this.setHurtDir(-this.getHurtDir());
            this.setHurtTime(10);
            this.setDamage(Math.min(damage, 12.0F));
            this.markHurt();
            this.gameEvent(GameEvent.ENTITY_DAMAGE, source.getEntity());
            if (source.getEntity() instanceof Player player) {
                this.showCondition(player);
            }

            if (damage >= maxHull()) {
                if (this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                    this.destroy(source);
                }

                this.discard();
            }

            return true;
        }
    }

    private int lastHullContact = -100;

    protected Vec3 clipMotion(Vec3 motion, double fraction) {
        if (fraction < 1.0 && !this.level().isClientSide) {
            double impact = motion.horizontalDistance() * (1.0 - fraction);
            boolean freshImpact = tickCount - lastHullContact > 5;
            if (impact > 1.0E-5) lastHullContact = tickCount;
            if (freshImpact && impact > 0.18) {
                this.hurt(this.damageSources().flyIntoWall(), (float)((impact - 0.18) * 32.0));
            }

            this.setDeltaMovement(this.getDeltaMovement().multiply(fraction, 1.0, fraction));
        }

        return motion.multiply(fraction, 1.0, fraction);
    }

    protected void checkFallDamage(double y, boolean onGround, BlockState state, BlockPos pos) {
        if (onGround && this.fallDistance > 3.0F && !this.isInWater() && !this.isPassenger()) {
            this.hurt(this.damageSources().fall(), (this.fallDistance - 3.0F) * 4.0F);
            this.resetFallDistance();
        }

        super.checkFallDamage(y, onGround, state, pos);
    }

    protected boolean repair(Player player, InteractionHand hand) {
        return ShipRepair.begin(this,player,hand) || fitPlank(player,hand);
    }

    boolean fitPlank(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(ItemTags.PLANKS) && player.mayBuild() && !player.isSpectator() && HullLeaks.open(this)>0) {
            if (!level().isClientSide) {
                this.entityData.set(DAMAGE,Math.max(0,entityData.get(DAMAGE)-8F));
                HullLeaks.patch(this,player,hand);
            }
            return true;
        }
        if (!ironBow() && stack.is(ItemTags.PLANKS) && !((Float)this.entityData.get(DAMAGE) <= 0.0F) && player.mayBuild()) {
            if (!this.level().isClientSide) {
                this.entityData.set(DAMAGE, Math.max(0.0F, (Float)this.entityData.get(DAMAGE) - 8.0F));
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                this.playSound(SoundEvents.WOOD_PLACE, 1.0F, 1.0F);
                this.showCondition(player);
            }

            return true;
        } else {
            return false;
        }
    }

    private void showCondition(Player player) {
        player.displayClientMessage(
            Component.translatable("ship.yblk_ships.hull_condition", new Object[]{Math.round(100.0F * (1.0F - (Float)this.entityData.get(DAMAGE) / maxHull()))}),
            true
        );
    }

    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.isRemoved() && !this.level().isClientSide && this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            for (boolean fore : new boolean[]{false, true}) {
                if (!this.flag(fore).isEmpty()) {
                    this.spawnAtLocation(this.flag(fore).copy());
                }
            }
        }

        super.remove(reason);
    }

    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        com.yab1oko.yblkships.physics.DeckAnimals.of(this).save(compound);
        compound.putBoolean("IronBow",ironBow());
        compound.put("ChartRoute", route().copy());
        if (destination() != null) compound.putLong("ChartDestination", destination().asLong());
        compound.putFloat("AnchorTravel", anchor.travel(1));
        compound.putInt("HullLivery", this.livery());
        compound.put("MainFlag", this.flag(false).saveOptional(registryAccess()));
        compound.put("ForeFlag", this.flag(true).saveOptional(registryAccess()));
        CompoundTag machines = new CompoundTag();
        this.ovens.forEach((slot, oven) -> {
            CompoundTag machine = oven.save();
            machine.put("Fitting", this.ovenTypes.get(slot).saveOptional(registryAccess()));
            machines.put(Integer.toString(slot), machine);
        });
        compound.put("DeckFurnaces", machines);
        CompoundTag fitted = new CompoundTag();
        this.specialistStations.forEach((slot, bay) -> fitted.put(Integer.toString(slot), bay.save()));
        compound.put("SpecialistStations", fitted);
        compound.put("Guns", this.gunSettings().copy());
        if(!hullScars().isEmpty()) {
            var damage=hullScars().copy();
            damage.remove("RepairCrew");
            damage.remove("Abandon");
            compound.put("HullScars",damage);
        }
        compound.putLong("StationFacing", (Long)this.entityData.get(FACING));
        compound.putFloat("HullDamage", (Float)this.entityData.get(DAMAGE));
    }

    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        com.yab1oko.yblkships.physics.DeckAnimals.of(this).load(compound);
        entityData.set(IRON_BOW,compound.getBoolean("IronBow"));
        setRoute(compound.getCompound("ChartRoute").copy());
        setDestination(compound.contains("ChartDestination", 4) ? net.minecraft.core.BlockPos.of(compound.getLong("ChartDestination")) : null);
        anchor.restore(this,compound.getFloat("AnchorTravel"),RODE,BOTTOM);
        this.entityData.set(LIVERY, HullLivery.readColor(compound.contains("HullLivery") ? compound.getInt("HullLivery") : -1));
        this.entityData.set(MAIN_FLAG, com.yab1oko.yblkships.ShipStacks.read(registryAccess(), compound.getCompound("MainFlag")));
        this.entityData.set(FORE_FLAG, com.yab1oko.yblkships.ShipStacks.read(registryAccess(), compound.getCompound("ForeFlag")));
        this.setGunSettings(compound.getCompound("Guns").copy());
        hullScars(compound.getCompound("HullScars").copy());
        this.specialistStations.clear();
        CompoundTag stations = compound.getCompound("SpecialistStations");

        for (int i = 0; i < 32; i++) {
            if (stations.contains(Integer.toString(i))) {
                ShipBay bay = new ShipBay(this);
                bay.load(stations.getCompound(Integer.toString(i)));
                if (this.specialist(bay.fitting)) {
                    this.specialistStations.put(i, bay);
                }
            }
        }

        this.ovens.clear();
        this.ovenTypes.clear();
        CompoundTag machines = compound.getCompound("DeckFurnaces");

        for (int slot = 0; slot < 32; slot++) {
            CompoundTag machine = machines.getCompound(Integer.toString(slot));
            ItemStack type = com.yab1oko.yblkships.ShipStacks.read(registryAccess(), machine.getCompound("Fitting"));
            if (ShipFurnace.supported(type)) {
                this.oven(slot, type).load(machine);
            }
        }

        this.entityData.set(FACING, compound.getLong("StationFacing"));
        this.entityData.set(DAMAGE, Mth.clamp(compound.getFloat("HullDamage"), 0.0F, maxHull()));
    }
    private com.yab1oko.yblkships.drakkar.CabinEntrance workSite;
}
