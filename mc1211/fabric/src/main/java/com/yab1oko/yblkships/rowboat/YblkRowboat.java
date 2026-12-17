package com.yab1oko.yblkships.rowboat;

import com.yab1oko.yblkships.util.VanillaWood;

import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.physics.HullGrowth;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.HullLivery;
import com.yab1oko.yblkships.drakkar.ShipBay;
import com.yab1oko.yblkships.drakkar.ShipFittings;
import com.yab1oko.yblkships.drakkar.ShipFurnace;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.SailForces;
import com.yab1oko.yblkships.physics.WindField;
import com.yab1oko.yblkships.shipyard.DeckWork;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.fabricmc.fabric.api.object.builder.v1.entity.FabricEntityTypeBuilder;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.entity.vehicle.Boat.Type;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class YblkRowboat extends Boat implements com.yab1oko.yblkships.drakkar.HullEquipment, ShipHardware.Owner, HullCollision.Vessel, HullGrowth.Owner, com.yab1oko.yblkships.drakkar.CaptainApi.Vessel {
    private final com.yab1oko.yblkships.drakkar.CaptainHelm captain = new com.yab1oko.yblkships.drakkar.CaptainHelm();
    @Override public com.yab1oko.yblkships.drakkar.CaptainHelm captainHelm() { return captain; }
    @Override public boolean captainAnchor() { return anchored(); }
    @Override public void setCaptainRig(boolean underway, boolean anchor) {
        if (hasWindlass()) {
            entityData.set(ANCHORED, anchor);
            entityData.set(SAIL, underway);
            entityData.set(JIB, underway);
        }
    }

    @Override public boolean swapHelm(LivingEntity next) {
        LivingEntity previous = getControllingPassenger();
        if (previous == null || next == previous) return false;
        if (!hasPassenger(next)) {
            for (int i=1; i<seatCount(); i++) if (boardAt(next,i)) break;
        }
        if (!hasPassenger(next) || seat(next) < 1) return false;
        CompoundTag seats = entityData.get(RIDERS).copy();
        seats.putInt(previous.getStringUUID(),seat(next));
        seats.putInt(next.getStringUUID(),0);
        entityData.set(RIDERS,seats);
        helmInput = 0;
        turnRate = 0;
        return true;
    }

    private static final EntityDataAccessor<Boolean> IRON_BOW = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.BOOLEAN);
    public boolean ironBow() { return entityData.get(IRON_BOW); }
    public void repairPlate() { entityData.set(WEAR, Math.max(0F,damageFraction()-.10F)); }
    public void repairTimber() {
        float left=damageFraction()-.20F;
        entityData.set(WEAR,left<1e-6F?0F:left);
    }
    public void fitBow() {
        if (ironBow()) return;
        entityData.set(IRON_BOW,true);
        entityData.set(WEAR, damageFraction()/strengthMultiplier());
    }

    private static final EntityDataAccessor<String> EXTRA_WOOD = SynchedEntityData.defineId(YblkRowboat.class,EntityDataSerializers.STRING);
    public VanillaWood wood() {
        String name=entityData.get(EXTRA_WOOD);
        if (name.isEmpty()) name=getVariant().getName();
        return VanillaWood.byName(name);
    }
    public void setWood(VanillaWood species) {
        String name=species.getSerializedName();
        setVariant(Type.byName(name));
        entityData.set(EXTRA_WOOD,name.equals(getVariant().getName())?"":name);
    }
    public boolean seatAnimal(net.minecraft.world.entity.Mob mob) {
        for (int i=1;i<seatCount();i++) if (boardAt(mob,i)) return true;
        return false;
    }

    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> WEAR = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.FLOAT);
    private final HullGrowth growth = new HullGrowth(this, GROWTH);
    public final DeckWalking deck = new DeckWalking(this, com.yab1oko.yblkships.fabric.FabricShips::syncDeck);
    private int emptyTicks = 10;
    private int hitCooldown;
    public HullGrowth growth() { return growth; }
    public float damageFraction() { return entityData.get(WEAR); }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (isRemoved() || isInvulnerableTo(source) || amount <= 0 || !Float.isFinite(amount)) return false;
        if (level().isClientSide) return true;
        if (source.getDirectEntity() instanceof com.yab1oko.yblkships.physics.HullImpact shot && shot.fromSameShip(this)) return false;
        if (hitCooldown > 0) return false;
        hitCooldown = 6;
        float worn = Math.min(1F, damageFraction() + com.yab1oko.yblkships.physics.HullImpact.cannonDamage(source, amount, sloop ? 100F : 45F) / ((sloop ? 100F : 45F)*strengthMultiplier()));
        entityData.set(WEAR, worn);
        if (source.getEntity() instanceof Player p)
            p.displayClientMessage(net.minecraft.network.chat.Component.translatable("ship.yblk_ships.hull_condition", Math.round(100*(1-worn))), true);
        setHurtDir(-getHurtDir());
        setHurtTime(8);
        markHurt();
        if (worn >= 1F) return super.hurt(source, 10F);
        return true;
    }

    private static final EntityDataAccessor<Integer> LIVERY = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<net.minecraft.nbt.CompoundTag> POST = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> FAIRLEAD = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.INT);
    private final ShipHardware hardware;
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "rowing_dinghy");
    public static final ResourceLocation SLOOP = ResourceLocation.fromNamespaceAndPath("yblk_ships", "sailing_sloop");
    private static final EntityDataAccessor<Integer> MAIN_COLOR = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> JIB_COLOR = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PAINT = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> LAYOUT = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<CompoundTag> RIDERS = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Boolean> SAIL = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> JIB = SynchedEntityData.defineId(YblkRowboat.class, EntityDataSerializers.BOOLEAN);
    private static final double[][] ROW = new double[][]{{0.0, 7.0, -5.3}, {-5.8, 7.0, 10.0}, {5.8, 7.0, 10.0}};
    private static final double[][] SLOTS = new double[][]{
        {8.0, 22.0, 54.0},
        {-11.0, 22.0, 31.0},
        {11.0, 22.0, 31.0},
        {-14.0, 22.0, 10.0},
        {14.0, 22.0, 10.0},
        {-13.0, 22.0, -13.0},
        {13.0, 22.0, -13.0},
        {-8.0, 23.0, -40.0},
        {8.0, 23.0, -40.0}
    };
    private final boolean sloop;
    private static final EntityDataAccessor<Boolean> ANCHORED = SynchedEntityData.defineId(YblkRowboat.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BOTTOM = SynchedEntityData.defineId(YblkRowboat.class,EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> RODE = SynchedEntityData.defineId(YblkRowboat.class,EntityDataSerializers.FLOAT);
    private final com.yab1oko.yblkships.physics.AnchorGear anchor = new com.yab1oko.yblkships.physics.AnchorGear();

    public boolean hasWindlass() { return sloop && !(this instanceof RaiderSloop); }
    public boolean anchored() { return hasWindlass() && entityData.get(ANCHORED); }
    public boolean anchorHolding() { return anchored() && anchor.holding(); }
    public float anchorTravel(float partial) { return anchor.travel(partial); }
    public Vec3 anchorOrigin() {
        return position().add(new Vec3(-20.5/16,10.5/16,2.5).yRot(-getYRot()*Mth.DEG_TO_RAD));
    }
    public void advanceAnchor() {
        if (hasWindlass()) anchor.advance(this,anchored(),anchorOrigin(),RODE,BOTTOM);
    }
    private final ShipBay[] bays;
    private final CabinEntrance[] targets;
    private int boarding = -1;
    private static final double DINGHY_SURFACE_LIFT = 0.02;

    public int livery() {
        return (Integer)this.entityData.get(LIVERY);
    }

    protected InteractionResult paintHull(Player player, InteractionHand hand) {
        InteractionResult result = HullLivery.apply(this, LIVERY, player, hand);
        if (result.consumesAction() && !this.level().isClientSide) {
            this.entityData.set(PAINT, this.livery());
        }

        return result;
    }

    @Override
    public ShipHardware hardware() {
        return this.hardware;
    }

    public void finishRig(String wood, int main, int jib) {
        this.setVariant(Type.byName(wood));
        entityData.set(EXTRA_WOOD, wood.equals("crimson") || wood.equals("warped") ? wood : "");
        this.entityData.set(MAIN_COLOR, main);
        this.entityData.set(JIB_COLOR, jib);
        this.entityData.set(SAIL, false);
        this.entityData.set(JIB, false);
    }

    public int color(String part, String texture) {
        if (part.equals("trim_cloth")) {
            return (Integer)this.entityData.get(MAIN_COLOR);
        } else if (part.equals("jib")) {
            return (Integer)this.entityData.get(JIB_COLOR);
        } else {
            return this.livery() < 0 && part.equals("hull") && texture.endsWith("/soft.png") ? (Integer)this.entityData.get(PAINT) : -1;
        }
    }

    public YblkRowboat(EntityType<? extends Boat> type, Level level) {
        this(type, level, false);
    }

    protected YblkRowboat(EntityType<? extends Boat> type, Level level, boolean sloop) {
        super(type, level);
        this.sloop = sloop;
        this.hardware = new ShipHardware(this, List.of(), POST, FAIRLEAD);
        this.bays = new ShipBay[this.seatCount() + (sloop ? 2 : 0)];

        for (int i = 1; i < this.bays.length; i++) {
            this.bays[i] = new ShipBay(this);
        }



        this.targets = new CabinEntrance[this.bays.length + (sloop ? 2 : 0) + (hasWindlass() ? 1 : 0)];
    }

    public static EntityType<YblkRowboat> type() {
        return FabricEntityTypeBuilder.<YblkRowboat>create(MobCategory.MISC, YblkRowboat::new)
            .dimensions(EntityDimensions.scalable(1.63F, 0.65F)).trackRangeChunks(10).trackedUpdateRate(1).build();
    }

    public static EntityType<YblkRowboat> sloopType() {
        return FabricEntityTypeBuilder.<YblkRowboat>create(MobCategory.MISC, (type, level) -> new YblkRowboat(type, level, true))
            .dimensions(EntityDimensions.scalable(2.6F, 1.3F))
            .trackRangeChunks(12).trackedUpdateRate(1)
            .build();
    }

    @Override
    public HullCollision.Hull hull() {
        return this.sloop ? HullCollision.Hull.SLOOP : HullCollision.Hull.ROWBOAT;
    }

    private int helmInput;
    private boolean rowingAhead, rowingBack;
    private boolean replacedHold = true;
    private static final EntityDataAccessor<ItemStack> FLAG = SynchedEntityData.defineId(YblkRowboat.class,EntityDataSerializers.ITEM_STACK);
    public ItemStack flag() { return entityData.get(FLAG); }
    private final float[] lids = new float[SLOTS.length + 2], previous = new float[SLOTS.length + 2];

    public float lid(int slot, float partial) {
        return Mth.lerp(partial, previous[slot], lids[slot]);
    }

    private void updateLids() {
        for (int i = 1; i < bays.length; i++) {
            boolean open = entityData.get(LAYOUT).getBoolean("open" + i);
            if (!level().isClientSide && open != bays[i].opened()) publish(i);
            previous[i] = lids[i];
            lids[i] = Mth.approach(lids[i], open ? 1F : 0F, .1F);
        }
    }

    private float turnRate;
    private float lastHeading, rudder, oldRudder;

    public float tiller(float partial) {
        return Mth.lerp(partial, oldRudder, rudder);
    }

    /** One full NPC stroke per 32 ticks. Keep player input and propulsion unchanged. */
    @Override public float getRowingTime(int side, float partialTick) {
        float phase = super.getRowingTime(side, partialTick);
        return getControllingPassenger() instanceof net.minecraft.world.entity.Mob ? phase * .5F : phase;
    }

    @Override
    public void setPaddleState(boolean first, boolean second) {
        // Steering is applied separately from vanilla thrust. Publish strokes before the paddle packet.
        if (!sloop && level().isClientSide && isControlledByLocalInstance() && getControllingPassenger() instanceof Player) {
            first = rowingAhead || rowingBack || helmInput > 0;
            second = rowingAhead || rowingBack || helmInput < 0;
        }
        super.setPaddleState(captain.left(first),captain.right(second));
    }

    @Override
    public void setInput(boolean left, boolean right, boolean forward, boolean back) {
        helmInput = (right ? 1 : 0) - (left ? 1 : 0);
        rowingAhead = !sloop && forward;
        rowingBack = !sloop && back;
        super.setInput(false, false, !sloop && forward, !sloop && back);
    }

    public void move(MoverType type, Vec3 pos) {
        if (type == MoverType.SELF && anchorHolding()) pos = new Vec3(0,pos.y,0);
        Vec3 allowed = HullCollision.slide(this, hull(), pos);
        if (type == MoverType.SELF && allowed != pos)
            setDeltaMovement(allowed.x, getDeltaMovement().y, allowed.z);
        super.move(type, allowed);
    }

    public boolean sloop() {
        return this.sloop;
    }

    protected void raiseSails() {
        this.entityData.set(SAIL, true);
        this.entityData.set(JIB, true);
    }

    protected boolean boardAt(Entity rider, int slot) {
        if (!this.free(slot)) {
            return false;
        } else {
            this.boarding = slot;

            boolean var3;
            try {
                var3 = rider.startRiding(this);
            } finally {
                this.boarding = -1;
            }

            return var3;
        }
    }

    public void toggleRig(boolean jib) {
        var key = jib ? JIB : SAIL;
        entityData.set(key, !entityData.get(key));
    }

    public boolean sailSet() {
        return (Boolean)this.entityData.get(SAIL);
    }

    public boolean jibSet() {
        return (Boolean)this.entityData.get(JIB);
    }

    public int seatCount() {
        return this.sloop ? SLOTS.length : ROW.length;
    }

    public int bayCount() { return bays.length; }

    public Vec3 point(int slot) {
        if (slot == bayCount()+2 && hasWindlass()) return new Vec3(-.76,1.37,2.5);
        if (slot >= seatCount() && slot < bayCount()) {
            return new Vec3(0, .45, slot == seatCount() ? -.94 : .02);
        } else if (slot == bayCount() + 1) {
            return new Vec3(0.0, 1.43, 3.04);
        } else if (slot >= bayCount()) {
            return new Vec3(0.0, 2.15, 1.52);
        } else {
            double[] p = (this.sloop ? SLOTS : ROW)[slot];
            return new Vec3(-p[0] / 16.0, p[1] / 16.0, -p[2] / 16.0);
        }
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLAG, ItemStack.EMPTY);
        builder.define(ANCHORED,false);
        builder.define(RODE,0F);
        builder.define(BOTTOM,false);
        builder.define(IRON_BOW,false);
        builder.define(EXTRA_WOOD,"");
        builder.define(GROWTH, 0);
        builder.define(WEAR, 0F);
        builder.define(LIVERY, -1);
        builder.define(POST, new net.minecraft.nbt.CompoundTag());
        builder.define(FAIRLEAD, 0);
        builder.define(MAIN_COLOR, DyeColor.WHITE.getId());
        builder.define(JIB_COLOR, DyeColor.WHITE.getId());
        builder.define(PAINT, -1);
        builder.define(LAYOUT, new CompoundTag());
        builder.define(RIDERS, new CompoundTag());
        builder.define(SAIL, false);
        builder.define(JIB, false);
    }

    public ItemStack fitting(int i) {
        return com.yab1oko.yblkships.ShipStacks.read(registryAccess(), ((CompoundTag)this.entityData.get(LAYOUT)).getCompound("item" + i));
    }

    public int facing(int i) {
        return ((CompoundTag)this.entityData.get(LAYOUT)).getInt("face" + i);
    }

    public boolean burning(int i) {
        return ((CompoundTag)this.entityData.get(LAYOUT)).getBoolean("lit" + i);
    }

    protected void publish(int i) {
        CompoundTag tag = ((CompoundTag)this.entityData.get(LAYOUT)).copy();
        tag.put("item" + i, this.bays[i].fitting.saveOptional(registryAccess()));
        tag.putBoolean("open" + i, bays[i].opened());
        tag.putInt("face" + i, this.bays[i].facing);
        tag.putBoolean("lit" + i, this.bays[i].furnace.progress.get(0) > 0);
        this.entityData.set(LAYOUT, tag);
    }

    protected ShipBay bay(int slot) {
        return this.bays[slot];
    }

    private int seat(Entity rider) {
        return ((CompoundTag)this.entityData.get(RIDERS)).getInt(rider.getStringUUID());
    }

    private boolean free(int slot) {
        return this.fitting(slot).isEmpty() && this.getPassengers().stream().noneMatch(rider -> this.seat(rider) == slot);
    }

    private int firstFree() {
        for (int i = 0; i < this.seatCount(); i++) {
            if (this.free(i)) {
                return i;
            }
        }

        return -1;
    }

    protected boolean canAddPassenger(Entity passenger) {
        if (deck.animals.walking(passenger)) return false;
        return this.firstFree() >= 0 && !this.isUnderWater();
    }

    protected void addPassenger(Entity passenger) {
        int i = this.boarding >= 0 ? this.boarding : this.firstFree();
        CompoundTag seats = ((CompoundTag)this.entityData.get(RIDERS)).copy();
        if (!this.level().isClientSide && !seats.contains(passenger.getStringUUID())) {
            seats.putInt(passenger.getStringUUID(), Math.max(0, i));
            this.entityData.set(RIDERS, seats);
        }

        super.addPassenger(passenger);
        float heading = getYRot() + (sloop ? 0 : 180);
        passenger.setYRot(heading);
        passenger.yRotO = heading;
        passenger.setYHeadRot(heading);
    }

    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!this.level().isClientSide) {
            CompoundTag seats = ((CompoundTag)this.entityData.get(RIDERS)).copy();
            seats.remove(passenger.getStringUUID());
            this.entityData.set(RIDERS, seats);
        }
    }

    public LivingEntity getControllingPassenger() {
        for (Entity e : this.getPassengers()) {
            if (e instanceof LivingEntity living && this.seat(e) == 0) {
                return living;
            }
        }

        return null;
    }

    protected void positionRider(Entity passenger, MoveFunction callback) {
        if (!hasPassenger(passenger)) return;
        int place = Mth.clamp(seat(passenger), 0, seatCount()-1);
        boolean gunner = this instanceof RaiderSloop && (place == 1 || place == 2) && passenger instanceof net.minecraft.world.entity.monster.Pillager;
        Vec3 local = gunner ? point(place == 2 ? 4 : 3).multiply(.32,1,1) : point(place);
        Vec3 offset = local.yRot(-getYRot() * Mth.DEG_TO_RAD);
        callback.accept(passenger, getX()+offset.x, getY()+offset.y+(-passenger.getVehicleAttachmentPoint(this).y)-(sloop ? .24 : .18), getZ()+offset.z);
        if (gunner) {
            float heading = getYRot() + (place == 2 ? 90 : -90);
            passenger.setYBodyRot(heading);
            passenger.setYRot(heading);
            passenger.setYHeadRot(heading);
        } else clampRotation(passenger);
    }

    @Override
    protected void clampRotation(Entity rider) {
        float heading = getYRot() + (sloop ? 0 : 180);
        float angle = Mth.wrapDegrees(rider.getYRot()-heading);
        float correction = Mth.clamp(angle, -105F, 105F)-angle;
        rider.setYBodyRot(heading);
        rider.setYRot(rider.getYRot()+correction);
        rider.yRotO += correction;
        rider.setYHeadRot(rider.getYRot());
    }

    public void liftStation(int slot) {
        if (level().isClientSide || slot<=0 || slot>=bayCount() || bays[slot].fitting.isEmpty()) return;
        bays[slot].drop(false);
        if (slot==seatCount()) replacedHold=true;
        bays[slot]=new ShipBay(this);
        publish(slot);
    }

    public InteractionResult useSlot(int slot, Player player, InteractionHand hand) {
        if (player.isSpectator() || slot < 0 || slot >= this.targets.length) {
            return InteractionResult.PASS;
        } else if (this.level().isClientSide) {
            return InteractionResult.SUCCESS;
        } else {
            ItemStack held = player.getItemInHand(hand);
            if (slot == bayCount()+2 && hasWindlass()) {
                entityData.set(ANCHORED,!anchored());
                playSound(net.minecraft.sounds.SoundEvents.CHAIN_PLACE,.8F,anchored()?.9F:1.1F);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    anchored() ? "ship.yblk_ships.anchor_down" : "ship.yblk_ships.anchor_up"),true);
            } else if (slot == bayCount() && sloop && !(this instanceof RaiderSloop) && player.mayBuild()
                    && (held.getItem() instanceof net.minecraft.world.item.BannerItem || held.is(Items.SHEARS))) {
                ItemStack old = flag();
                ItemStack next = held.is(Items.SHEARS) ? ItemStack.EMPTY : held.copyWithCount(1);
                if (!next.isEmpty() && !player.getAbilities().instabuild) held.shrink(1);
                entityData.set(FLAG, next);
                if (!old.isEmpty()) player.getInventory().placeItemBackInInventory(old.copy());
                playSound(net.minecraft.sounds.SoundEvents.WOOL_PLACE, .8F, 1F);
            } else if (slot >= bayCount()) {
                emptyTicks = -100;
                DeckWork.haul(player, hand, targets[slot]);
                EntityDataAccessor<Boolean> key = slot == bayCount() + 1 ? JIB : SAIL;
                this.entityData.set(key, !(Boolean)this.entityData.get(key));
            } else if (slot > 0 && !this.bays[slot].fitting.isEmpty()) {
                if (player.mayBuild() && (held.is(net.minecraft.tags.ItemTags.PICKAXES) || held.is(net.minecraft.world.item.Items.SHEARS) || held.getItem() instanceof net.minecraft.world.item.AxeItem)) {
                    liftStation(slot);
                    return InteractionResult.CONSUME;
                } else if (player.mayBuild() && held.is(Items.STICK)) {
                    this.bays[slot].facing = this.bays[slot].facing + 1 & 3;
                } else {
                    this.bays[slot].openStation(player, held);
                }

                this.publish(slot);
            } else {
                if (!this.free(slot)) {
                    return InteractionResult.FAIL;
                }

                if (slot > 0 && player.mayBuild() && ShipFittings.supported(held)) {
                    this.bays[slot].install(player, held);
                    if (slot == seatCount()) replacedHold = true;
                    this.publish(slot);
                } else if (slot >= seatCount() || !this.boardAt(player, slot)) {
                    return InteractionResult.FAIL;
                }
            }

            return InteractionResult.CONSUME;
        }
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if(com.yab1oko.yblkships.drakkar.ShipRepair.begin(this,player,hand))return InteractionResult.sidedSuccess(level().isClientSide);
        if (com.yab1oko.yblkships.drakkar.HullEquipment.use(this,player,hand))
            return InteractionResult.sidedSuccess(level().isClientSide);
        if (player.getItemInHand(hand).is(Items.NAME_TAG))
            return com.yab1oko.yblkships.commands.ShipNames.apply(this,player,hand);
        ItemStack held = player.getItemInHand(hand);
        InteractionResult result = growth.shear(player, hand);
        if (!result.consumesAction()) result = this.paintHull(player, hand);
        if (result.consumesAction()) {
            return result;
        } else {
            // A station must be placed at the selected bay, never at the first free seat through the hull.
            if (ShipFittings.supported(held)) return InteractionResult.PASS;
            int slot = this.firstFree();
            return slot < 0 ? InteractionResult.PASS : this.useSlot(slot, player, hand);
        }
    }

    public void tick() {
        boolean autonomous = captain.drive(this, 1);
        advanceAnchor();
        if (anchorHolding()) setDeltaMovement(0,getDeltaMovement().y,0);
        if (!this.sloop && this.isControlledByLocalInstance() && this.isInWater() && !this.isUnderWater() && !this.onGround() && !this.isNoGravity()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, 0.02, 0.0));
        }

        if (!level().isClientSide) {
            growth.tick();
            if (hitCooldown > 0) hitCooldown--;
            if (sloop && !(this instanceof RaiderSloop)) {
                deck.acquire();
                boolean crew = autonomous || getPassengers().stream().anyMatch(e -> e instanceof Player)
                    || level().players().stream().anyMatch(p -> !p.isSpectator() && p.isAlive()
                        && p instanceof net.minecraft.server.level.ServerPlayer sp && deck.carries(sp));
                emptyTicks = crew ? 0 : Math.min(10, emptyTicks + 1);
                if (emptyTicks >= 10 && !anchored()) {
                    entityData.set(SAIL, false);
                    entityData.set(JIB, false);
                }
            }
        }
        this.hardware.tick();
        if (this.hardware.post().isPresent()) {
            this.setDeltaMovement(this.hardware.constrain(this.getDeltaMovement()));
        }

        float previousHeading = getYRot();
        if (!anchorHolding() && isControlledByLocalInstance() && getControllingPassenger() instanceof Player pilot && (isInWater() || !onGround() && turnRate != 0)) {
            float target = helmInput * (rowingBack ? -1 : 1) * (sloop ? 1.55F : 2.45F);
            turnRate = Mth.lerp(sloop ? .105F : .16F, turnRate, target);
            if (Math.abs(turnRate) < .005F) turnRate = 0;
            float turn = turnRate * (float)HullCollision.moveFraction(this, hull(), Vec3.ZERO, turnRate);
            setYRot(getYRot() + turn);
            pilot.setYRot(pilot.getYRot() + turn);
            pilot.yHeadRotO = pilot.getYHeadRot();
            pilot.setYHeadRot(pilot.getYRot());
            if (rowingAhead) setDeltaMovement(getDeltaMovement().add(Vec3.directionFromRotation(0, getYRot()).scale(.006)));
        } else {
            turnRate = 0;
        }
        super.tick();
        if (turnRate != 0) yRotO = previousHeading;
        updateLids();
        oldRudder = rudder;
        rudder = Mth.approach(rudder, Mth.clamp(Mth.wrapDegrees(getYRot()-lastHeading)/2F, -1F, 1F), .2F);
        lastHeading = getYRot();
        if (!level().isClientSide && sloop && !(this instanceof RaiderSloop)) deck.advance();
        if (!autonomous && !anchorHolding() && this.sloop && !(this instanceof RaiderSloop) && (this.sailSet() || this.jibSet()) && this.isControlledByLocalInstance() && this.isInWater()) {
            WindField wind = DimensionWind.sample(this.level(), this.blockPosition());
            float trim = Mth.sin((wind.yaw() - this.getYRot()) * (float) (Math.PI / 180.0)) * Math.min(22.0F, wind.speed() * 22.0F);
            Vec3 thrust = SailForces.thrust(this.getYRot(), wind.yaw(), wind.speed(), this.getDeltaMovement(), trim, this.sailSet(), this.jibSet());
            this.setDeltaMovement(SailForces.limit(this.getDeltaMovement().add(thrust), 9.5));
        }

        if (this.level() instanceof ServerLevel sea) {
            for (int i = 0; i < this.targets.length; i++) {
                this.targets[i] = CabinEntrance.smallCraft(sea, this, this.targets[i], i);
            }

            for (int i = 1; i < bayCount(); i++) {
                ShipBay bay = this.bays[i];
                if (ShipFurnace.supported(bay.fitting)) {
                    bay.furnace.tick(sea, bay.fitting);
                    if (this.burning(i) != bay.furnace.progress.get(0) > 0) {
                        this.publish(i);
                    }
                } else if (bay.fitting.is(Items.BREWING_STAND)) {
                    bay.tickBrewing();
                }
            }
        }
    }

    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.isRemoved() && !this.level().isClientSide
            && this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            if (this.bays != null) {
                for (int i = 1; i < this.bays.length; i++) {
                    this.bays[i].wreck(i == seatCount() && !replacedHold);
                }
            }
            if (!flag().isEmpty()) spawnAtLocation(flag().copy());
            this.hardware.drop();
        }

        super.remove(reason);
    }

    protected void addAdditionalSaveData(CompoundTag compound) {
        super.addAdditionalSaveData(compound);
        if (hasWindlass()) {
            compound.putBoolean("Anchored",anchored());
            compound.putFloat("AnchorTravel",anchor.travel(1));
        }
        com.yab1oko.yblkships.physics.DeckAnimals.of(this).save(compound);
        compound.putBoolean("IronBow",ironBow());
        growth.save(compound);
        if (!flag().isEmpty()) compound.put("MastFlag",flag().saveOptional(registryAccess()));
        if (sloop) compound.putBoolean("ReplacedHold", replacedHold);
        compound.putString("ExtraWood",entityData.get(EXTRA_WOOD));
        compound.putFloat("HullWear", damageFraction());
        compound.putInt("HullLivery", this.livery());
        compound.putInt("mainColor", (Integer)this.entityData.get(MAIN_COLOR));
        compound.putInt("jibColor", (Integer)this.entityData.get(JIB_COLOR));
        compound.putInt("paint", (Integer)this.entityData.get(PAINT));
        this.hardware.save(compound);
        compound.put("SeatMap", ((CompoundTag)this.entityData.get(RIDERS)).copy());
        compound.putBoolean("SailSet", this.sailSet());
        compound.putBoolean("JibSet", this.jibSet());

        for (int i = 1; i < this.bays.length; i++) {
            compound.put("Bay" + i, this.bays[i].save());
        }
    }

    protected void readAdditionalSaveData(CompoundTag compound) {
        super.readAdditionalSaveData(compound);
        if (hasWindlass()) {
            entityData.set(ANCHORED,compound.getBoolean("Anchored"));
            anchor.restore(this,compound.getFloat("AnchorTravel"),RODE,BOTTOM);
        }
        com.yab1oko.yblkships.physics.DeckAnimals.of(this).load(compound);
        entityData.set(IRON_BOW,compound.getBoolean("IronBow"));
        growth.load(compound);
        entityData.set(FLAG,com.yab1oko.yblkships.ShipStacks.read(registryAccess(), compound.getCompound("MastFlag")));
        replacedHold = compound.getBoolean("ReplacedHold");
        entityData.set(EXTRA_WOOD,compound.getString("ExtraWood"));
        entityData.set(WEAR, Mth.clamp(compound.getFloat("HullWear"), 0F, 1F));
        int savedLivery = compound.contains("HullLivery") ? compound.getInt("HullLivery") : -1;
        this.entityData.set(LIVERY, HullLivery.readColor(savedLivery));
        this.entityData.set(MAIN_COLOR, compound.getInt("mainColor"));
        this.entityData.set(JIB_COLOR, compound.getInt("jibColor"));
        this.entityData.set(PAINT, compound.contains("paint") ? compound.getInt("paint") : -1);
        this.hardware.load(compound);
        this.entityData.set(RIDERS, compound.getCompound("SeatMap"));
        this.entityData.set(SAIL, !compound.contains("SailSet") || compound.getBoolean("SailSet"));
        this.entityData.set(JIB, !compound.contains("JibSet") || compound.getBoolean("JibSet"));

        for (int i = 1; i < this.bays.length; i++) {
            if (compound.contains("Bay" + i)) {
                this.bays[i].load(compound.getCompound("Bay" + i));
                this.publish(i);
            }
        }
    }

    public Item getDropItem() {
        return wood().getDeckItem();
    }
}
