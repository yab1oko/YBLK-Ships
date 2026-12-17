package com.yab1oko.yblkships.common.entity.vehicle;

import com.google.common.collect.Lists;
import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.IHaveIcons;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IAllowFallDamage;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveCleats;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveColliders;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveCompartments;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveMasts;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveSailSwitches;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.ColliderEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.MastEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.SailSwitchEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.VehiclePart;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.network.PacketHandler;
import com.yab1oko.yblkships.network.ServerBoundFlagVehicleForUpdatePacket;
import com.yab1oko.yblkships.physics.HullImpact;
import com.yab1oko.yblkships.physics.HullTarget;
import com.yab1oko.yblkships.util.CommonHelper;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.WeakHashMap;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.BlockUtil.FoundRectangle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.Entity.MovementEmission;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.WaterlilyBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.NotNull;

public abstract class AbstractVehicle extends Entity implements IHaveIcons, IHaveColliders, IHaveCompartments, HullTarget {
    private static final EntityDataAccessor<CompoundTag> HOLD_MODELS = SynchedEntityData.defineId(AbstractVehicle.class, EntityDataSerializers.COMPOUND_TAG);
    final Map<Integer, CargoHold> holds = new TreeMap<>();
    protected static final EntityDataAccessor<Integer> DATA_ID_HURT = SynchedEntityData.defineId(AbstractVehicle.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<Integer> DATA_ID_HURTDIR = SynchedEntityData.defineId(AbstractVehicle.class, EntityDataSerializers.INT);
    protected static final EntityDataAccessor<Float> DATA_ID_DAMAGE = SynchedEntityData.defineId(AbstractVehicle.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float> DATA_ID_DELTA_ROTATION = SynchedEntityData.defineId(AbstractVehicle.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float> DATA_ID_ACCELERATION = SynchedEntityData.defineId(AbstractVehicle.class, EntityDataSerializers.FLOAT);
    protected AbstractCompartmentEntity.RidingPose[] ridingPoses;
    private final LinkedList<Double> speedOverTime;
    protected float invFriction;
    protected int lerpSteps;
    protected double lerpX;
    protected double lerpY;
    protected double lerpZ;
    protected double lerpYRot;
    protected double lerpXRot;
    protected double waterLevel;
    protected double lavaLevel;
    protected float landFriction;
    protected int blockLightLevel;
    @Nullable
    protected AbstractVehicle.MediumStatus status;
    @Nullable
    protected AbstractVehicle.MediumStatus oldStatus;
    protected double lastYd;
    private boolean hasAllParts = false;
    private EmptyShipSlot[] targets = new EmptyShipSlot[0];
    private boolean[] optionalSlots;
    private VehiclePart[] slotCache;
    private List<Entity> slotPassengers;
    private final Map<ServerPlayer, Long> lastPassengerSync = new WeakHashMap<>();

    public CompoundTag holdModels() {
        return (CompoundTag)this.entityData.get(HOLD_MODELS);
    }

    public PartEntity<?> slotTarget(int slot) {
        for (EmptyShipSlot target : this.targets) {
            if (target.slot() == slot) {
                return target;
            }
        }

        return null;
    }

    public Vec3 slotWorldPosition(int slot) {
        return this.position().add(this.positionLocally(this.positionRiderByIndex(slot)));
    }

    protected void syncHolds() {
        CompoundTag models = new CompoundTag();
        this.holds.forEach((slot, hold) -> {
            CompoundTag model = new CompoundTag();
            model.putBoolean("Barrel", hold.fitting.is(Items.BARREL));
            model.putInt("Facing", hold.facing);
            models.put(Integer.toString(slot), model);
        });
        this.entityData.set(HOLD_MODELS, models);
    }

    private boolean cargoSlot(int slot) {
        return (this instanceof SloopEntity || this instanceof RowboatEntity)
            && slot != 0
            && Arrays.stream(this.getCompartmentIndices()).anyMatch(i -> i == slot);
    }

    boolean useHold(int slot, Player player, InteractionHand hand) {
        CargoHold hold = this.holds.get(slot);
        ItemStack stack = player.getItemInHand(hand);
        if (hold == null) {
            if (this.cargoSlot(slot) && CargoHold.accepts(stack)) {
                CargoHold installed = new CargoHold(this, slot, stack);
                installed.facing = Math.round((player.getYRot() - this.getYRot()) / 90.0F) & 3;
                this.holds.put(slot, installed);
                if (!player.getAbilities().instabuild) {
                    stack.shrink(1);
                }

                this.syncHolds();
                return true;
            } else {
                return false;
            }
        } else {
            if (player.mayBuild() && stack.getItem() instanceof AxeItem) {
                this.holds.remove(slot);
                hold.drop(!player.getAbilities().instabuild);
                this.syncHolds();
            } else if (player.mayBuild() && stack.is(Items.STICK)) {
                hold.facing = hold.facing + 1 & 3;
                this.syncHolds();
            } else {
                hold.open(player);
            }

            return true;
        }
    }

    public AbstractVehicle(EntityType entityType, Level level) {
        super(entityType, level);
        this.blocksBuilding = true;
        this.speedOverTime = new LinkedList<>();

        for (int i = 0; i < 5; i++) {
            this.speedOverTime.add(0.0);
        }

        this.ridingPoses = new AbstractCompartmentEntity.RidingPose[0];
    }

    public abstract int getMaxPassengers();

    public AbstractCompartmentEntity.RidingPose[] getRidingPoses() {
        if (this.ridingPoses.length == 0) {
            AbstractCompartmentEntity.RidingPose[] poses = new AbstractCompartmentEntity.RidingPose[this.getMaxPassengers()];

            for (int i = 0; i < this.getMaxPassengers(); i++) {
                poses[i] = AbstractCompartmentEntity.RidingPose.STANDARD;
            }

            this.ridingPoses = poses;
        }

        return this.ridingPoses;
    }

    public abstract float renderSizeForCompartments();

    public boolean pilotCompartmentAcceptsNonPlayers() {
        return false;
    }

    public boolean renderCleatKnotSides() {
        return true;
    }

    public float[] getDefaultColliderDimensions() {
        return new float[]{1.0F, 1.0F};
    }

    public abstract float getPassengerSizeLimit();

    protected float getEyeHeight(Pose pose, EntityDimensions entityDimensions) {
        return entityDimensions.height();
    }

    public void tick() {
        this.hasAllParts = this.isFunctional();
        if (this.hasAllParts) {
            for (int slot = 0; slot < this.getMaxPassengers(); slot++) {
                if (!this.optionalSlot(slot) && this.partAt(slot) == null && (this.level().isClientSide() || !this.addVehiclePart(slot))) {
                    this.hasAllParts = false;
                }
            }
        }

        if (!this.level().isClientSide && this.everyNthTickUnique(100)) {
            this.releaseUnusedSlots();
        }

        this.updateSlotTargets();
        if (this.level().isClientSide() && this.everyNthTickUnique(40) && this.isFunctional()) {
            this.checkIfNeedsPassengerUpdate();
        }

        if (this.hasAllParts) {
            if (this.everyNthTickUnique(2)) {
                int light = 0;

                for (AbstractCompartmentEntity compartment : this.getCompartments()) {
                    light = Math.max(compartment.getCompartmentBlockLight(), light);
                }

                this.blockLightLevel = Math.max(0, light - 1);
            }

            super.tick();
        }
    }

    protected final void initializeEmptySlots(int[] compartments) {
        this.optionalSlots = new boolean[this.getMaxPassengers()];
        ArrayList<EmptyShipSlot> parts = new ArrayList<>();

        for (int slot : compartments) {
            this.optionalSlots[slot] = true;
            parts.add(new EmptyShipSlot(this, slot, false));
        }

        if (this instanceof IHaveCleats cleats) {
            for (int slot : cleats.getCleatIndices()) {
                this.optionalSlots[slot] = true;
                parts.add(new EmptyShipSlot(this, slot, false));
            }
        }

        if (this instanceof IHaveSailSwitches switches) {
            for (int slot : switches.getSailSwitchIndices()) {
                this.optionalSlots[slot] = true;
                parts.add(new EmptyShipSlot(this, slot, false));
            }
        }

        if (this instanceof IHaveMasts masts) {
            for (int slot : masts.getMastIndices()) {
                this.optionalSlots[slot] = true;
                parts.add(new EmptyShipSlot(this, slot, false));
            }
        }

        for (int slot : this.getColliderIndices()) {
            this.optionalSlots[slot] = true;
            parts.add(new EmptyShipSlot(this, slot, true));
        }

        this.targets = parts.toArray(EmptyShipSlot[]::new);
        this.setId(ENTITY_COUNTER.getAndAdd(this.targets.length + 1) + 1);
    }

    private boolean optionalSlot(int slot) {
        return this.optionalSlots != null && this.optionalSlots[slot];
    }

    public boolean isMultipartEntity() {
        return this.targets != null && this.targets.length > 0;
    }

    public PartEntity<?>[] getParts() {
        return this.targets;
    }

    public void setId(int id) {
        super.setId(id);
        if (this.targets != null) {
            for (int i = 0; i < this.targets.length; i++) {
                this.targets[i].setId(id + i + 1);
            }
        }
    }

    protected final void updateSlotTargets() {
        for (EmptyShipSlot target : this.targets) {
            Vec3 local = this.positionRiderByIndex(target.slot());
            Vec3 offset = this.positionLocally(local);
            Vec3 prior = local.yRot(-this.yRotO * (float) (Math.PI / 180.0) - (float) (Math.PI / 2));
            target.xo = target.xOld = this.xo + prior.x;
            target.yo = target.yOld = this.yo + prior.y;
            target.zo = target.zOld = this.zo + prior.z;
            target.setPos(this.getX() + offset.x, this.getY() + offset.y, this.getZ() + offset.z);
            target.checkMastContact();
        }
    }

    private void releaseUnusedSlots() {
        for (EmptyShipSlot target : this.targets) {
            VehiclePart anchor = this.partAt(target.slot());
            if (anchor != null && anchor.tickCount >= 100 && !this.customPart(anchor)) {
                Entity equipment = anchor.getFirstPassenger();
                if (equipment != null && !equipment.isVehicle() && !this.customPart(equipment)) {
                    boolean empty = equipment instanceof EmptyCompartmentEntity;
                    boolean unusedLine = equipment instanceof CleatEntity cleat && !cleat.isLeashed();
                    boolean unusedSail = equipment instanceof SailSwitchEntity sail && !sail.getSwitched();
                    boolean unusedMast = equipment instanceof MastEntity mast && mast.getBanner().isEmpty();
                    boolean obsoleteCollider = equipment instanceof ColliderEntity;
                    if ((empty || unusedLine || unusedSail || unusedMast || obsoleteCollider)
                        && (obsoleteCollider || this.level().getEntitiesOfClass(Player.class, target.getBoundingBox().inflate(3.0)).isEmpty())) {
                        equipment.discard();
                        anchor.discard();
                        this.invalidateSlotCache();
                    }
                }
            }
        }
    }

    private boolean customPart(Entity part) {
        return part.hasCustomName() || !part.getTags().isEmpty() || !part.getPersistentData().isEmpty();
    }

    public Entity openSlot(int slot) {
        if (this.holds.containsKey(slot)) {
            return null;
        } else if (!this.level().isClientSide && slot >= 0 && slot < this.getMaxPassengers() && this.optionalSlot(slot)) {
            for (int collider : this.getColliderIndices()) {
                if (slot == collider) {
                    return null;
                }
            }

            VehiclePart part = this.partAt(slot);
            if (part == null) {
                if (!this.addVehiclePart(slot)) {
                    return null;
                }

                part = this.partAt(slot);
                this.positionRider(part);
            }

            if (!part.isVehicle()) {
                part.installSlotEquipment(this);
            }

            return part.getFirstPassenger();
        } else {
            return null;
        }
    }

    public void invalidateSlotCache() {
        this.slotPassengers = null;
    }

    private VehiclePart[] slots() {
        List<Entity> passengers = this.getPassengers();
        if (this.slotCache != null && passengers == this.slotPassengers) {
            return this.slotCache;
        } else {
            int capacity = this.getMaxPassengers();
            if (this.slotCache != null && this.slotCache.length == capacity) {
                Arrays.fill(this.slotCache, null);
            } else {
                this.slotCache = new VehiclePart[capacity];
            }

            for (Entity entity : passengers) {
                if (entity instanceof VehiclePart part && part.slot() >= 0 && part.slot() < capacity && this.slotCache[part.slot()] == null) {
                    this.slotCache[part.slot()] = part;
                }
            }

            int free = 0;

            for (Entity entityx : passengers) {
                if (entityx instanceof VehiclePart part) {
                    int slot = part.slot();
                    if (slot < 0 || slot >= capacity || this.slotCache[slot] != part) {
                        while (free < capacity && this.slotCache[free] != null) {
                            free++;
                        }

                        if (free == capacity) {
                            break;
                        }

                        this.slotCache[free] = part;
                        if (!this.level().isClientSide) {
                            part.assignSlot(free);
                        }
                    }
                }
            }

            this.slotPassengers = passengers;
            return this.slotCache;
        }
    }

    public VehiclePart partAt(int index) {
        VehiclePart[] parts = this.slots();
        return index >= 0 && index < parts.length ? parts[index] : null;
    }

    public Entity helperAt(int index) {
        VehiclePart part = this.partAt(index);
        return part == null ? null : part.getFirstPassenger();
    }

    private boolean addVehiclePart(int slot) {
        VehiclePart part = (VehiclePart)((EntityType)YblkShipsEntities.VEHICLE_PART.get()).create(this.level());
        if (part == null) {
            return false;
        } else {
            part.assignSlot(slot);
            part.setPos(this.position());
            if (!part.startRiding(this)) {
                return false;
            } else if (this.level().addFreshEntity(part)) {
                return true;
            } else {
                part.stopRiding();
                return false;
            }
        }
    }

    public boolean hasAllParts() {
        return this.hasAllParts;
    }

    public void checkIfNeedsPassengerUpdate() {
        if (this.level().isClientSide()) {
            Player player = this.level().getNearestPlayer(this, 80.0);
            if (player != null && this.distanceTo(player) < 64.0F && (!this.hasAllParts() || !this.hasAllHelpers())) {
                PacketHandler.send(PacketHandler.Server.INSTANCE, new ServerBoundFlagVehicleForUpdatePacket(true, this.getId()));
            }
        }
    }

    public void resyncPassengers(ServerPlayer viewer) {
        long tick = this.level().getGameTime();
        Long last = this.lastPassengerSync.get(viewer);
        if (last == null || tick - last >= 40L) {
            this.lastPassengerSync.put(viewer, tick);
            viewer.connection.send(new ClientboundSetPassengersPacket(this));

            for (Entity part : this.getIndirectPassengers()) {
                if (part.isVehicle()) {
                    viewer.connection.send(new ClientboundSetPassengersPacket(part));
                }
            }
        }
    }

    public boolean hasAllHelpers() {
        for (Entity passenger : this.getPassengers()) {
            if (!passenger.isVehicle()) {
                return false;
            }
        }

        return true;
    }

    public boolean isFunctional() {
        return this.getDamage() <= this.getDamageThreshold();
    }

    protected MovementEmission getMovementEmission() {
        return MovementEmission.EVENTS;
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(HOLD_MODELS, new CompoundTag());
        builder.define(DATA_ID_HURT, 0);
        builder.define(DATA_ID_HURTDIR, 1);
        builder.define(DATA_ID_DAMAGE, 0.0F);
        builder.define(DATA_ID_DELTA_ROTATION, 0.0F);
        builder.define(DATA_ID_ACCELERATION, 0.0F);
    }

    public boolean canCollideWith(Entity other) {
        return canVehicleCollide(this, other);
    }

    public static boolean canVehicleCollide(Entity vehicle, Entity entity) {
        return entity instanceof PartEntity<?> part && part.getParent() == vehicle
            ? false
            : (entity.canBeCollidedWith() || entity.isPushable()) && !vehicle.isPassengerOfSameVehicle(entity);
    }

    public boolean canBeCollidedWith() {
        return true;
    }

    public boolean isPushable() {
        return true;
    }

    public Vec3 getRelativePortalPosition(Axis axis, FoundRectangle portal) {
        return LivingEntity.resetForwardDirectionOfRelativePortalPosition(super.getRelativePortalPosition(axis, portal));
    }

    public boolean shouldShowName() {
        return this.isCustomNameVisible();
    }

    public double getPassengersRidingOffset() {
        return 0.0;
    }

    public boolean hurt(DamageSource damageSource, float amount) {
        if (this.isInvulnerableTo(damageSource)) {
            return false;
        } else if (!this.level().isClientSide && !this.isRemoved()) {
            if (!HullImpact.firstHit(this, damageSource)) {
                return true;
            }

            boolean creativeHit = damageSource.getEntity() instanceof Player attacker
                && attacker.getAbilities().instabuild
                && damageSource.is(DamageTypes.PLAYER_ATTACK);
            if (!creativeHit
                || !(
                    damageSource.getDirectEntity() instanceof ServerPlayer crew
                        && !crew.isShiftKeyDown()
                        && this instanceof AbstractYblkBoatEntity boat
                        && boat.getControllingPassenger() instanceof Player
                        && (crew.getRootVehicle() == boat || boat.deck.carries(crew))
                )) {
                this.setHurtDir(-this.getHurtDir());
                this.setHurtTime(10);
                this.setDamage(this.getDamage() + HullImpact.cannonDamage(damageSource, amount, this.getDamageThreshold()));
                this.markHurt();
                this.gameEvent(GameEvent.ENTITY_DAMAGE, damageSource.getEntity());
                if (creativeHit) {
                    this.setDamage(this.getDamage() + this.getDeathDamageThreshold() / 4.0F);
                }

                if (this.getDamage() > this.getDamageThreshold()) {
                    for (Entity entity : this.getPassengers()) {
                        entity.kill();
                    }

                    if (this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)
                        && this.getDamage() > this.getDeathDamageThreshold()
                        && this.level() instanceof ServerLevel serverLevel) {
                        this.dropAllDestructionLoot(damageSource, serverLevel);
                    }
                }

                return true;
            } else {
                return false;
            }
        } else {
            return true;
        }
    }

    public void push(Entity entity) {
        if (entity instanceof AbstractVehicle) {
            if (entity.getBoundingBox().minY < this.getBoundingBox().maxY) {
                super.push(entity);
            }
        } else if (entity.getBoundingBox().minY <= this.getBoundingBox().minY) {
            super.push(entity);
        }
    }

    @Deprecated
    public Item getDropItem() {
        return Items.AIR;
    }

    public void animateHurt(float pYaw) {
        this.setHurtDir(-this.getHurtDir());
        this.setHurtTime(10);
        this.setDamage(this.getDamage() * 11.0F);
    }

    public boolean isPickable() {
        return !this.isRemoved();
    }

    public void lerpTo(double posX, double posY, double posZ, float yaw, float pitch, int pPosRotationIncrements) {
        this.lerpX = posX;
        this.lerpY = posY;
        this.lerpZ = posZ;
        this.lerpYRot = yaw;
        this.lerpXRot = pitch;
        this.lerpSteps = Math.max(1, pPosRotationIncrements);
    }

    public Direction getMotionDirection() {
        return this.getDirection().getClockWise();
    }

    protected List<Entity> deckOccupants() {
        if (this.tickCount >= 10 && this.status != AbstractVehicle.MediumStatus.UNDER_WATER && this.status != AbstractVehicle.MediumStatus.UNDER_FLOWING_WATER) {
            ArrayList<AABB> surfaces = new ArrayList<>();
            surfaces.add(this.getBoundingBox());

            for (ColliderEntity collider : this.getColliders()) {
                surfaces.add(collider.getBoundingBox());
            }

            for (EmptyShipSlot target : this.targets) {
                if (target.canBeCollidedWith()) {
                    surfaces.add(target.getBoundingBox());
                }
            }

            LinkedHashSet<Entity> standing = new LinkedHashSet<>();

            for (AABB surface : surfaces) {
                AABB feet = new AABB(surface.minX, surface.maxY - 0.08, surface.minZ, surface.maxX, surface.maxY + 0.08, surface.maxZ);
                standing.addAll(
                    this.level()
                        .getEntities(
                            this,
                            feet,
                            entity -> entity instanceof LivingEntity
                                && !(entity instanceof Player)
                                && !entity.isPassenger()
                                && !entity.isSpectator()
                                && (!this.level().isClientSide() || entity instanceof Player player && player.isLocalPlayer())
                                && Math.abs(entity.getY() - surface.maxY) <= 0.08
                                && entity.getDeltaMovement().y <= 0.05
                        )
                );
            }

            return List.copyOf(standing);
        } else {
            return List.of();
        }
    }

    protected void carryDeck(List<Entity> standing, Vec3 previous, float previousYaw) {
        float rotation = (float)Math.toRadians(-Mth.wrapDegrees(this.getYRot() - previousYaw));

        for (Entity entity : standing) {
            Vec3 offset = entity.position().subtract(previous).yRot(rotation);
            Vec3 displacement = this.position().add(offset).subtract(entity.position());
            entity.move(MoverType.SELF, displacement);
        }
    }

    public List<Entity> collectEntitesToTakeWith() {
        List<Entity> entities = this.level()
            .getEntities(
                this,
                this.getBoundingBox().inflate(0.0, -this.getBoundingBox().getYsize() + 2.0, 0.0).move(0.0, this.getBoundingBox().getYsize(), 0.0),
                EntitySelector.pushableBy(this)
            );

        for (ColliderEntity collider : this.getColliders()) {
            entities.addAll(
                this.level()
                    .getEntities(
                        collider,
                        collider.getBoundingBox()
                            .inflate(0.0, -collider.getBoundingBox().getYsize() + 2.0, 0.0)
                            .move(0.0, collider.getBoundingBox().getYsize(), 0.0),
                        EntitySelector.pushableBy(this)
                    )
            );
        }

        entities = entities.stream().distinct().collect(Collectors.toList());
        List<Entity> entitiesToTakeWith = new ArrayList<>();

        for (Entity entity : entities) {
            if (!entity.isPassenger() && !(entity instanceof AbstractVehicle)) {
                entitiesToTakeWith.add(entity);
            }
        }

        return entitiesToTakeWith;
    }

    protected void tickLerp() {
        if (this.isControlledByLocalInstance()) {
            this.lerpSteps = 0;
            this.syncPacketPositionCodec(this.getX(), this.getY(), this.getZ());
        }

        if (this.lerpSteps > 0) {
            double d0 = this.getX() + (this.lerpX - this.getX()) / this.lerpSteps;
            double d1 = this.getY() + (this.lerpY - this.getY()) / this.lerpSteps;
            double d2 = this.getZ() + (this.lerpZ - this.getZ()) / this.lerpSteps;
            double d3 = Mth.wrapDegrees(this.lerpYRot - this.getYRot());
            this.setYRot(this.getYRot() + (float)d3 / this.lerpSteps);
            this.setXRot(this.getXRot() + (float)(this.lerpXRot - this.getXRot()) / this.lerpSteps);
            this.lerpSteps--;
            this.setPos(d0, d1, d2);
        }
    }

    public AbstractVehicle.MediumStatus getStatus() {
        AbstractVehicle.MediumStatus underwater = this.isUnderwater();
        if (underwater != null) {
            this.waterLevel = this.getBoundingBox().maxY;
            return underwater;
        } else if (this.checkInWater()) {
            return AbstractVehicle.MediumStatus.IN_WATER;
        } else {
            AbstractVehicle.MediumStatus underlava = this.isUnderlava();
            if (underlava != null) {
                this.lavaLevel = this.getBoundingBox().maxY;
                return underlava;
            } else if (this.checkInLava()) {
                return AbstractVehicle.MediumStatus.IN_LAVA;
            } else {
                float groundFriction = this.getGroundFriction();
                if (0.0F < groundFriction) {
                    this.landFriction = groundFriction;
                    return AbstractVehicle.MediumStatus.ON_LAND;
                } else {
                    return AbstractVehicle.MediumStatus.IN_AIR;
                }
            }
        }
    }

    public float getWaterLevelAbove() {
        AABB boundingBox = this.getBoundingBox();
        int minX = Mth.floor(boundingBox.minX);
        int maxX = Mth.ceil(boundingBox.maxX);
        int maxY = Mth.floor(boundingBox.maxY);
        int l = Mth.ceil(boundingBox.maxY - this.lastYd);
        int minZ = Mth.floor(boundingBox.minZ);
        int maxZ = Mth.ceil(boundingBox.maxZ);
        MutableBlockPos mutableBlockPos = new MutableBlockPos();

        label39:
        for (int k1 = maxY; k1 < l; k1++) {
            float waterLevel = 0.0F;

            for (int l1 = minX; l1 < maxX; l1++) {
                for (int i2 = minZ; i2 < maxZ; i2++) {
                    mutableBlockPos.set(l1, k1, i2);
                    FluidState fluidstate = this.level().getFluidState(mutableBlockPos);
                    if (fluidstate.is(FluidTags.WATER)) {
                        waterLevel = Math.max(waterLevel, fluidstate.getHeight(this.level(), mutableBlockPos));
                    }

                    if (1.0F <= waterLevel) {
                        continue label39;
                    }
                }
            }

            if (1.0F > waterLevel) {
                return mutableBlockPos.getY() + waterLevel;
            }
        }

        return l + 1;
    }

    public float getGroundFriction() {
        AABB aabb = this.getBoundingBox();
        AABB aabb1 = new AABB(aabb.minX, aabb.minY - 0.001, aabb.minZ, aabb.maxX, aabb.minY, aabb.maxZ);
        int i = Mth.floor(aabb1.minX) - 1;
        int j = Mth.ceil(aabb1.maxX) + 1;
        int k = Mth.floor(aabb1.minY) - 1;
        int l = Mth.ceil(aabb1.maxY) + 1;
        int i1 = Mth.floor(aabb1.minZ) - 1;
        int j1 = Mth.ceil(aabb1.maxZ) + 1;
        VoxelShape voxelshape = Shapes.create(aabb1);
        float f = 0.0F;
        int k1 = 0;
        MutableBlockPos blockpos$mutableblockpos = new MutableBlockPos();

        for (int l1 = i; l1 < j; l1++) {
            for (int i2 = i1; i2 < j1; i2++) {
                int j2 = (l1 != i && l1 != j - 1 ? 0 : 1) + (i2 != i1 && i2 != j1 - 1 ? 0 : 1);
                if (j2 != 2) {
                    for (int k2 = k; k2 < l; k2++) {
                        if (j2 <= 0 || k2 != k && k2 != l - 1) {
                            blockpos$mutableblockpos.set(l1, k2, i2);
                            BlockState blockstate = this.level().getBlockState(blockpos$mutableblockpos);
                            if (!(blockstate.getBlock() instanceof WaterlilyBlock)
                                && Shapes.joinIsNotEmpty(
                                    blockstate.getCollisionShape(this.level(), blockpos$mutableblockpos).move(l1, k2, i2), voxelshape, BooleanOp.AND
                                )) {
                                f += blockstate.getFriction(this.level(), blockpos$mutableblockpos, this);
                                k1++;
                            }
                        }
                    }
                }
            }
        }

        return f / k1;
    }

    protected boolean checkInWater() {
        AABB aabb = this.getBoundingBox();
        int i = Mth.floor(aabb.minX);
        int j = Mth.ceil(aabb.maxX);
        int k = Mth.floor(aabb.minY);
        int l = Mth.ceil(aabb.minY + 0.001);
        int i1 = Mth.floor(aabb.minZ);
        int j1 = Mth.ceil(aabb.maxZ);
        boolean flag = false;
        this.waterLevel = -Double.MAX_VALUE;
        MutableBlockPos blockpos$mutableblockpos = new MutableBlockPos();

        for (int k1 = i; k1 < j; k1++) {
            for (int l1 = k; l1 < l; l1++) {
                for (int i2 = i1; i2 < j1; i2++) {
                    blockpos$mutableblockpos.set(k1, l1, i2);
                    FluidState fluidstate = this.level().getFluidState(blockpos$mutableblockpos);
                    if (fluidstate.is(FluidTags.WATER)) {
                        float f = l1 + fluidstate.getHeight(this.level(), blockpos$mutableblockpos);
                        this.waterLevel = Math.max((double)f, this.waterLevel);
                        flag |= aabb.minY < f;
                    }
                }
            }
        }

        return flag;
    }

    protected boolean checkInLava() {
        AABB aabb = this.getBoundingBox();
        int i = Mth.floor(aabb.minX);
        int j = Mth.ceil(aabb.maxX);
        int k = Mth.floor(aabb.minY);
        int l = Mth.ceil(aabb.minY + 0.001);
        int i1 = Mth.floor(aabb.minZ);
        int j1 = Mth.ceil(aabb.maxZ);
        boolean flag = false;
        this.lavaLevel = -Double.MAX_VALUE;
        MutableBlockPos blockpos$mutableblockpos = new MutableBlockPos();

        for (int k1 = i; k1 < j; k1++) {
            for (int l1 = k; l1 < l; l1++) {
                for (int i2 = i1; i2 < j1; i2++) {
                    blockpos$mutableblockpos.set(k1, l1, i2);
                    FluidState fluidstate = this.level().getFluidState(blockpos$mutableblockpos);
                    if (fluidstate.is(FluidTags.LAVA)) {
                        float f = l1 + fluidstate.getHeight(this.level(), blockpos$mutableblockpos);
                        this.lavaLevel = Math.max((double)f, this.lavaLevel);
                        flag |= aabb.minY < f;
                    }
                }
            }
        }

        return flag;
    }

    @Nullable
    protected AbstractVehicle.MediumStatus isUnderlava() {
        AABB aabb = this.getBoundingBox();
        double d0 = aabb.maxY + 0.001;
        int i = Mth.floor(aabb.minX);
        int j = Mth.ceil(aabb.maxX);
        int k = Mth.floor(aabb.maxY);
        int l = Mth.ceil(d0);
        int i1 = Mth.floor(aabb.minZ);
        int j1 = Mth.ceil(aabb.maxZ);
        boolean isUnderLava = false;
        MutableBlockPos mutableBlockPos = new MutableBlockPos();

        for (int k1 = i; k1 < j; k1++) {
            for (int l1 = k; l1 < l; l1++) {
                for (int i2 = i1; i2 < j1; i2++) {
                    mutableBlockPos.set(k1, l1, i2);
                    FluidState fluidstate = this.level().getFluidState(mutableBlockPos);
                    if (fluidstate.is(FluidTags.LAVA) && d0 < mutableBlockPos.getY() + fluidstate.getHeight(this.level(), mutableBlockPos)) {
                        if (!fluidstate.isSource()) {
                            return AbstractVehicle.MediumStatus.UNDER_FLOWING_LAVA;
                        }

                        isUnderLava = true;
                    }
                }
            }
        }

        return isUnderLava ? AbstractVehicle.MediumStatus.UNDER_LAVA : null;
    }

    @Nullable
    protected AbstractVehicle.MediumStatus isUnderwater() {
        AABB aabb = this.getBoundingBox();
        double d0 = aabb.maxY + 0.001;
        int i = Mth.floor(aabb.minX);
        int j = Mth.ceil(aabb.maxX);
        int k = Mth.floor(aabb.maxY);
        int l = Mth.ceil(d0);
        int i1 = Mth.floor(aabb.minZ);
        int j1 = Mth.ceil(aabb.maxZ);
        boolean isUnderwater = false;
        MutableBlockPos mutableBlockPos = new MutableBlockPos();

        for (int k1 = i; k1 < j; k1++) {
            for (int l1 = k; l1 < l; l1++) {
                for (int i2 = i1; i2 < j1; i2++) {
                    mutableBlockPos.set(k1, l1, i2);
                    FluidState fluidstate = this.level().getFluidState(mutableBlockPos);
                    if (fluidstate.is(FluidTags.WATER) && d0 < mutableBlockPos.getY() + fluidstate.getHeight(this.level(), mutableBlockPos)) {
                        if (!fluidstate.isSource()) {
                            return AbstractVehicle.MediumStatus.UNDER_FLOWING_WATER;
                        }

                        isUnderwater = true;
                    }
                }
            }
        }

        return isUnderwater ? AbstractVehicle.MediumStatus.UNDER_WATER : null;
    }

    public final List<Entity> collectLivingPassengers() {
        List<Entity> truePassengers = Lists.newArrayList();

        for (Entity vehiclePart : this.getPassengers()) {
            if (vehiclePart.isVehicle()
                && vehiclePart.getFirstPassenger() instanceof AbstractCompartmentEntity compartmentEntity
                && compartmentEntity.isVehicle()
                && compartmentEntity.getFirstPassenger() instanceof LivingEntity) {
                truePassengers.add(compartmentEntity.getFirstPassenger());
            }
        }

        return truePassengers;
    }

    public final List<Player> collectPlayerPassengers() {
        List<Entity> truePassengers = this.collectLivingPassengers();
        ArrayList<Player> players = new ArrayList<>();

        for (Entity entity : truePassengers) {
            if (entity instanceof Player player) {
                players.add(player);
            }
        }

        return players;
    }

    public final List<Player> collectPlayersToTakeWith() {
        List<Entity> truePassengers = this.collectEntitesToTakeWith();
        ArrayList<Player> players = new ArrayList<>();

        for (Entity entity : truePassengers) {
            if (entity instanceof Player player) {
                players.add(player);
            }
        }

        return players;
    }

    public final List<AbstractCompartmentEntity> collectCompartments() {
        List<AbstractCompartmentEntity> compartments = Lists.newArrayList();

        for (Entity vehiclePart : this.getPassengers()) {
            if (vehiclePart.isVehicle() && vehiclePart.getFirstPassenger() instanceof AbstractCompartmentEntity compartmentEntity) {
                compartments.add(compartmentEntity);
            }
        }

        return compartments;
    }

    public final List<VehiclePart> collectVehicleParts() {
        List<VehiclePart> vehicleParts = Lists.newArrayList();

        for (Entity vehiclePart : this.getPassengers()) {
            vehicleParts.add((VehiclePart)vehiclePart);
        }

        return vehicleParts;
    }

    public final List<Entity> collectVehicleHelpers() {
        List<Entity> helpers = Lists.newArrayList();

        for (VehiclePart part : this.collectVehicleParts()) {
            if (part.isVehicle()) {
                helpers.add(part.getFirstPassenger());
            }
        }

        return helpers;
    }

    public final int countVehicleHelpers() {
        int count = 0;

        for (VehiclePart part : this.collectVehicleParts()) {
            if (part.isVehicle()) {
                count++;
            }
        }

        return count;
    }

    protected void positionRider(Entity passenger, MoveFunction moveFunction) {
        if (this.hasPassenger(passenger)) {
            if (!(passenger instanceof VehiclePart)) {
                passenger.stopRiding();
            }

            Vec3 position = this.positionRiderByIndex(
                passenger instanceof VehiclePart part && part.slot() >= 0 ? part.slot() : this.getPassengers().indexOf(passenger)
            );
            Vec3 vec3 = this.positionLocally(position);
            moveFunction.accept(passenger, this.getX() + vec3.x, this.getY() + vec3.y, this.getZ() + vec3.z);
            passenger.setPos(this.getX() + vec3.x, this.getY() + vec3.y, this.getZ() + vec3.z);
            passenger.setYRot(this.getYRot());
        }
    }

    protected Vec3 positionRiderByIndex(int index) {
        float localX = 0.0F;
        float localZ = 0.0F;
        float localY = (float)(this.isRemoved() ? 0.01F : this.getPassengersRidingOffset());
        switch (index) {
            case 0:
                localX = 0.3F;
                localZ = 0.0F;
                localY += 0.0F;
                break;
            case 1:
                localX = -0.7F;
                localZ = 0.0F;
                localY += 0.0F;
        }

        return new Vec3(localX, localY, localZ);
    }

    protected Vec3 positionLocally(float localX, float localY, float localZ) {
        return new Vec3(localX, localY, localZ).yRot(-this.getYRot() * (float) (Math.PI / 180.0) - (float) (Math.PI / 2));
    }

    protected Vec3 positionLocally(Vec3 vec) {
        return this.positionLocally((float)vec.x, (float)vec.y, (float)vec.z);
    }

    protected void clampRotation(Entity entity) {
        entity.setYBodyRot(this.getYRot());
        float f = Mth.wrapDegrees(entity.getYRot() - this.getYRot());
        float f1 = Mth.clamp(f, -105.0F, 105.0F);
        entity.yRotO += f1 - f;
        entity.setYRot(entity.getYRot() + f1 - f);
        entity.setYHeadRot(entity.getYRot());
    }

    protected void checkFallDamage(double fallDistance, boolean onGround, BlockState blockState, BlockPos blockPos) {
        if (this instanceof IAllowFallDamage) {
            this.lastYd = this.getDeltaMovement().y;
            if (this.isPassenger()) {
                return;
            }

            if (!onGround) {
                if (!this.level().getFluidState(this.blockPosition().below()).is(FluidTags.WATER) && fallDistance < 0.0) {
                    this.fallDistance -= (float)fallDistance;
                }

                return;
            }

            if (this.fallDistance > 3.0F) {
                if (this.status != AbstractVehicle.MediumStatus.ON_LAND) {
                    this.resetFallDistance();
                    return;
                }

                this.causeFallDamage(this.fallDistance, 1.0F, this.damageSources().fall());
                if (!this.level().isClientSide && !this.isRemoved()) {
                    for (Entity passenger : this.collectLivingPassengers()) {
                        passenger.causeFallDamage(this.fallDistance, 1.0F, this.damageSources().fall());
                    }

                    for (Entity passenger : this.getPassengers()) {
                        if (passenger.isVehicle()) {
                            passenger.getFirstPassenger().kill();
                        }
                    }

                    this.kill();
                    if (this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS) && this.level() instanceof ServerLevel serverLevel) {
                        this.dropAllDestructionLoot(this.damageSources().fall(), serverLevel);
                    }
                }
            }

            this.resetFallDistance();
        }
    }

    public float getDamage() {
        return (Float)this.entityData.get(DATA_ID_DAMAGE);
    }

    public void setDamage(float damage) {
        this.entityData.set(DATA_ID_DAMAGE, damage);
    }

    public int getHurtTime() {
        return (Integer)this.entityData.get(DATA_ID_HURT);
    }

    public void setHurtTime(int hurtTime) {
        this.entityData.set(DATA_ID_HURT, hurtTime);
    }

    public int getHurtDir() {
        return (Integer)this.entityData.get(DATA_ID_HURTDIR);
    }

    public void setHurtDir(int hurtDirection) {
        this.entityData.set(DATA_ID_HURTDIR, hurtDirection);
    }

    public abstract float getDamageThreshold();

    public abstract float getDeathDamageThreshold();

    public abstract float getDamageRecovery();

    public void setDeltaRotation(float deltaRotation) {
        this.entityData.set(DATA_ID_DELTA_ROTATION, deltaRotation);
    }

    public float getDeltaRotation() {
        return (Float)this.entityData.get(DATA_ID_DELTA_ROTATION);
    }

    public void setAcceleration(float acceleration) {
        this.entityData.set(DATA_ID_ACCELERATION, Mth.clamp(acceleration, -1.0F, 1.0F));
    }

    public float getAcceleration() {
        return (Float)this.entityData.get(DATA_ID_ACCELERATION);
    }

    protected void readAdditionalSaveData(CompoundTag pCompound) {
        this.holds.clear();
        CompoundTag cargo = pCompound.getCompound("cargoHolds");

        for (int slot : this.getCompartmentIndices()) {
            if (this.cargoSlot(slot) && cargo.contains(Integer.toString(slot))) {
                CargoHold hold = CargoHold.load(this, slot, cargo.getCompound(Integer.toString(slot)));
                if (hold != null) {
                    this.holds.put(slot, hold);
                }
            }
        }

        this.syncHolds();
        this.setDeltaRotation(pCompound.getFloat("deltaRotation"));
        this.setHurtDir(pCompound.getInt("hurtDir"));
        this.setDamage(pCompound.getFloat("damage"));
        this.setHurtTime(pCompound.getInt("hurtTime"));
    }

    protected void addAdditionalSaveData(CompoundTag pCompound) {
        CompoundTag cargo = new CompoundTag();
        this.holds.forEach((slot, hold) -> cargo.put(Integer.toString(slot), hold.save()));
        pCompound.put("cargoHolds", cargo);
        pCompound.putFloat("deltaRotation", this.getDeltaRotation());
        pCompound.putInt("hurtDir", this.getHurtDir());
        pCompound.putFloat("damage", this.getDamage());
        pCompound.putInt("hurtTime", this.getHurtTime());
    }

    protected boolean canAddPassenger(Entity passenger) {
        return this.getDamage() > this.getDamageThreshold()
            ? false
            : this.getPassengers().size() < this.getMaxPassengers() && !this.isRemoved() && passenger instanceof VehiclePart;
    }

    @Nullable
    public LivingEntity getControllingPassenger() {
        Entity entity = this.getPilotVehiclePartAsEntity();
        if (entity instanceof VehiclePart vehiclePart) {
            entity = vehiclePart.getFirstPassenger();
            if (entity instanceof EmptyCompartmentEntity emptyCompartmentEntity) {
                entity = emptyCompartmentEntity.getControllingPassenger();
            }
        }

        LivingEntity livingentity1;
        if (entity instanceof LivingEntity livingentity) {
            livingentity1 = livingentity;
        } else {
            livingentity1 = null;
        }

        return livingentity1;
    }

    @Nullable
    public EmptyCompartmentEntity getPilotCompartment() {
        Entity vehiclePart = this.getPilotVehiclePartAsEntity();
        if (vehiclePart instanceof VehiclePart && vehiclePart.isVehicle()) {
            return vehiclePart.getFirstPassenger() instanceof EmptyCompartmentEntity emptyCompartmentEntity ? emptyCompartmentEntity : null;
        } else {
            return null;
        }
    }

    @Nullable
    public Entity getPilotVehiclePartAsEntity() {
        return this.partAt(0);
    }

    public boolean isUnderWater() {
        return this.status == AbstractVehicle.MediumStatus.UNDER_WATER || this.status == AbstractVehicle.MediumStatus.UNDER_FLOWING_WATER;
    }

    public double getSmoothSpeedMS() {
        if (this.everyNthTickUnique(3)) {
            double speed = this.getDeltaMovement().length() * 20.0;
            this.speedOverTime.poll();
            this.speedOverTime.offer(speed);
        }

        double average = 0.0;

        for (double d : this.speedOverTime) {
            average += d;
        }

        return average / this.speedOverTime.size();
    }

    public boolean everyNthTickUnique(int n) {
        return CommonHelper.everyNthTickUnique(this.getId(), this.tickCount, n);
    }

    protected void addPassenger(Entity passenger) {
        if (passenger instanceof VehiclePart) {
            super.addPassenger(passenger);
        }
    }

    public ItemStack getPickResult() {
        return new ItemStack(this.getDropItem());
    }

    protected void dropAllDestructionLoot(DamageSource damageSource, ServerLevel serverLevel) {
        this.holds.values().forEach(CargoHold::wreck);
        this.holds.clear();
        this.syncHolds();
        this.dropFromLootTable(serverLevel, damageSource);
        this.dropCustomDestructionLoot(damageSource);
    }

    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !this.level().isClientSide() && !this.holds.isEmpty()) {
            if (this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
                this.holds.values().forEach(CargoHold::wreck);
            }

            this.holds.clear();
            this.syncHolds();
        }

        super.remove(reason);
    }

    protected void dropCustomDestructionLoot(DamageSource damageSource) {
    }

    protected void dropFromLootTable(ServerLevel serverLevel, DamageSource damageSource) {
        ResourceLocation resourcelocation = this.getLootTable();
        LootTable loottable = serverLevel.getServer().reloadableRegistries().getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE, resourcelocation));
        Builder lootBuilder = new Builder(serverLevel)
            .withParameter(LootContextParams.THIS_ENTITY, this)
            .withParameter(LootContextParams.ORIGIN, this.position())
            .withParameter(LootContextParams.DAMAGE_SOURCE, damageSource)
            .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, damageSource.getEntity())
            .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, damageSource.getDirectEntity());
        LootParams lootparams = lootBuilder.create(LootContextParamSets.ENTITY);
        loottable.getRandomItems(lootparams, this.getLootTableSeed(), this::spawnAtLocation);
    }

    public AABB getBoundingBoxForCulling() {
        float bbRadius = this.getBbWidth() * 3.0F + 1.0F;
        Vec3 startingPoint = new Vec3(this.getX() - bbRadius, this.getY() - bbRadius, this.getZ() - bbRadius);
        Vec3 endingPoint = new Vec3(this.getX() + bbRadius, this.getY() + bbRadius, this.getZ() + bbRadius);
        return new AABB(startingPoint, endingPoint);
    }

    @NotNull
    protected Vec3 collide(Vec3 pVec) {
        return super.collide(pVec);
    }

    public int getCompartmentBlockLight() {
        return this.blockLightLevel;
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        return new ArrayList<>();
    }

    public void onAboveBubbleCol(boolean pDownwards) {
    }

    public void onInsideBubbleColumn(boolean pDownwards) {
    }

    public ResourceLocation getLootTable() {
        return this.getType().getDefaultLootTable().location();
    }

    public long getLootTableSeed() {
        return 0L;
    }

    public static enum MediumStatus {
        IN_WATER,
        UNDER_WATER,
        UNDER_FLOWING_WATER,
        ON_LAND,
        IN_AIR,
        IN_LAVA,
        UNDER_LAVA,
        UNDER_FLOWING_LAVA;
    }
}
