package com.yab1oko.yblkships.common.entity.vehicle;

import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.commands.CrewManifest;
import com.yab1oko.yblkships.commands.RaiderPatrol;
import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.commands.ShipNames;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IBreakIce;
import com.yab1oko.yblkships.common.entity.vehiclecapability.ICannonable;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IDestroyPlants;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveAnchorWindlass;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveBlockOnlyCompartments;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveMasts;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveMultipleCleats;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveSailSwitches;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IPaintable;
import com.yab1oko.yblkships.common.entity.vehiclehelper.MastEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.SailSwitchEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.VehiclePart;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.events.config.YblkShipsConfig;
import com.yab1oko.yblkships.events.config.ClientConfig;
import com.yab1oko.yblkships.network.YblkShipsEntityDataSerializers;
import com.yab1oko.yblkships.physics.HullGrowth;
import com.yab1oko.yblkships.physics.SailForces;
import com.yab1oko.yblkships.physics.SailingOptions;
import com.yab1oko.yblkships.util.YblkShipsTags;
import com.yab1oko.yblkships.util.BoatMaterial;
import java.util.ArrayList;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SloopEntity
    extends AbstractYblkBoatEntity
    implements HullGrowth.Owner,
    RaiderShips.Vessel,
    IBreakIce,
    IPaintable,
    IHaveAnchorWindlass,
    IHaveSailSwitches,
    IHaveMasts,
    ICannonable,
    IHaveBlockOnlyCompartments,
    IDestroyPlants,
    IHaveMultipleCleats {
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.INT);
    private final HullGrowth growth = new HullGrowth(this, GROWTH);
    public final int PASSENGER_NUMBER = 25;
    public final int[] CLEATS = new int[]{18, 19, 20, 21};
    public final int[] COLLIDERS = new int[]{14, 15, 16};
    public final int[] SAIL_SWITCHES = new int[]{17, 24};
    public final int[] WINDLASSES = new int[]{22};
    public final int[] MASTS = new int[]{23};
    public final int[] CAN_ADD_CANNONS = new int[]{7, 8, 9, 10, 11, 12};
    public final int[] CAN_ADD_ONLY_BLOCKS = new int[]{1, 2, 3, 4, 5, 6};
    public final int[] COMPARTMENTS = new int[]{0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13};
    protected static final EntityDataAccessor<Float> DATA_ID_MAIN_BOOM_ROTATION = SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float> DATA_ID_MAINSHEET_LENGTH = SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Float> DATA_ID_RUDDER_ROTATION = SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.FLOAT);
    protected static final EntityDataAccessor<Boolean> DATA_ID_MAINSAIL_ACTIVE = SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.BOOLEAN);
    protected static final EntityDataAccessor<Boolean> DATA_ID_ICEBREAKER = SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.BOOLEAN);
    protected static final EntityDataAccessor<Boolean> DATA_ID_JIBSAIL_ACTIVE = SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.BOOLEAN);
    protected static final EntityDataAccessor<Integer> DATA_ID_TICKS_NO_RIDERS = SynchedEntityData.defineId(SloopEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<DyeColor> DATA_ID_MAINSAIL_DYE = SynchedEntityData.defineId(
        SloopEntity.class, (EntityDataSerializer)YblkShipsEntityDataSerializers.DYE_COLOR.get()
    );
    private static final EntityDataAccessor<DyeColor> DATA_ID_JIBSAIL_DYE = SynchedEntityData.defineId(
        SloopEntity.class, (EntityDataSerializer)YblkShipsEntityDataSerializers.DYE_COLOR.get()
    );
    private static final EntityDataAccessor<Optional<DyeColor>> DATA_ID_PAINT_COLOR = SynchedEntityData.defineId(
        SloopEntity.class, (EntityDataSerializer)YblkShipsEntityDataSerializers.OPTIONAL_DYE_COLOR.get()
    );
    public final int[][] COMPARTMENT_ROTATIONS = new int[][]{{7, 85}, {8, 85}, {9, 85}, {10, -85}, {11, -85}, {12, -85}};
    protected final float PASSENGER_SIZE_LIMIT = 1.4F;
    private static final int UNATTENDED_SAIL_TICKS = 200;
    protected final float DAMAGE_THRESHOLD = 512.0F;
    protected final float DAMAGE_RECOVERY = 5.333F;
    private final RaiderShips.Broadside broadside = new RaiderShips.Broadside();
    private final RaiderPatrol patrol = new RaiderPatrol();

    @Override
    public HullGrowth growth() {
        return this.growth;
    }

    public SloopEntity(EntityType<? extends SloopEntity> entityType, Level level, BoatMaterial boatMaterial) {
        super(entityType, level, boatMaterial);
        this.initializeEmptySlots(this.COMPARTMENTS);
    }

    @Override
    public float getPassengerSizeLimit() {
        return 1.4F;
    }

    @Override
    public int getMaxPassengers() {
        return 25;
    }

    @Override
    public int[] getCleatIndices() {
        return this.CLEATS;
    }

    @Override
    public int[] getSailSwitchIndices() {
        return this.SAIL_SWITCHES;
    }

    @Override
    public void outfit(ServerLevel level, ItemStack banner) {
        this.setPaintColor(DyeColor.GRAY);
        this.setMainsailDye(DyeColor.RED);
        this.setJibsailDye(DyeColor.BLACK);
        CargoHold hold = new CargoHold(this, 9, new ItemStack(Items.CHEST));
        RaiderShips.treasure(level, this, hold);
        this.holds.put(9, hold);
        this.syncHolds();
        if (this.openSlot(this.MASTS[0]) instanceof MastEntity mast) {
            mast.setBanner(banner);
        }

        for (int slot : new int[]{7, 10}) {
            Entity seat = this.openSlot(slot);
            CannonEntity gun = (CannonEntity)((EntityType)YblkShipsEntities.CANNON_ENTITY.get()).create(level);
            if (seat != null && gun != null) {
                gun.moveTo(seat.position());
                level.addFreshEntity(gun);
                if (!gun.startRiding(seat)) {
                    gun.discard();
                }
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && RaiderShips.isRaid(this)) {
            CrewManifest.forget(this);
        }

        super.remove(reason);
    }

    @Override
    public void floodDamage(float fraction) {
        this.setDamage(Math.max(this.getDamage(), fraction * (this.getDeathDamageThreshold() - 1.0F)));
    }

    @Override
    public void upgradeHold() {
        CargoHold old = this.holds.get(1);
        if (old != null && old.fitting.is(Items.BARREL) && !this.holds.containsKey(9) && this.partAt(9) == null) {
            CargoHold chest = new CargoHold(this, 9, new ItemStack(Items.CHEST));

            for (int i = 0; i < old.getContainerSize(); i++) {
                chest.setItem(i, old.removeItemNoUpdate(i));
            }

            this.holds.remove(1);
            this.holds.put(9, chest);
            this.syncHolds();
        }
    }

    @Override
    public Vec3 gunPosition(boolean port) {
        VehiclePart part = this.partAt(port ? 7 : 10);
        return part != null && part.getFirstPassenger() != null && part.getFirstPassenger().getFirstPassenger() instanceof CannonEntity gun
            ? gun.position().add(0.0, 0.55, 0.0)
            : null;
    }

    @Override
    public Projectile createRound(ServerLevel level) {
        return (Projectile)((EntityType)YblkShipsEntities.CANNONBALL_ENTITY.get()).create(level);
    }

    @Override
    public int[] getMastIndices() {
        return this.MASTS;
    }

    @Override
    public int[] getCompartmentIndices() {
        return this.COMPARTMENTS;
    }

    @Override
    public int[] getCanAddCannonsIndices() {
        return this.CAN_ADD_CANNONS;
    }

    @Override
    public int[] getColliderIndices() {
        return this.COLLIDERS;
    }

    @Override
    public int[] getCanAddOnlyBlocksIndices() {
        return this.CAN_ADD_ONLY_BLOCKS;
    }

    @Override
    public int getCompartmentRotation(int i) {
        return this.COMPARTMENT_ROTATIONS[i][0];
    }

    @Override
    public int[][] getCompartmentRotationsArray() {
        return this.COMPARTMENT_ROTATIONS;
    }

    @Override
    public float[] getDefaultColliderDimensions() {
        return new float[]{1.5F, 0.75F};
    }

    @Override
    protected Vec3 positionRiderByIndex(int index) {
        float localX = 0.0F;
        float localZ = 0.0F;
        float localY = (float)(this.isRemoved() ? 0.01F : this.getPassengersRidingOffset());
        float holdLevel = -0.05F;
        float deckLevel = 0.625F;
        switch (index) {
            case 0:
                localZ = 0.6F;
                localX = -2.3F;
                localY += deckLevel;
                break;
            case 1:
                localZ = -0.4075F;
                localX = -0.61950004F;
                localY += holdLevel;
                break;
            case 2:
                localZ = 0.4075F;
                localX = -0.61950004F;
                localY += holdLevel;
                break;
            case 3:
                localZ = -0.4075F;
                localX = 0.31799996F;
                localY += holdLevel;
                break;
            case 4:
                localZ = 0.4075F;
                localX = 0.31799996F;
                localY += holdLevel;
                break;
            case 5:
                localZ = -0.4075F;
                localX = 1.2555F;
                localY += holdLevel;
                break;
            case 6:
                localZ = 0.4075F;
                localX = 1.2555F;
                localY += holdLevel;
                break;
            case 7:
                localX = 0.3F;
                localZ = -1.4F;
                localY += deckLevel;
                break;
            case 8:
                localX = -0.5F;
                localZ = -1.33F;
                localY += deckLevel;
                break;
            case 9:
                localX = -1.3F;
                localZ = -1.26F;
                localY += deckLevel;
                break;
            case 10:
                localX = 0.3F;
                localZ = 1.4F;
                localY += deckLevel;
                break;
            case 11:
                localX = -0.5F;
                localZ = 1.33F;
                localY += deckLevel;
                break;
            case 12:
                localX = -1.3F;
                localZ = 1.26F;
                localY += deckLevel;
                break;
            case 13:
                localZ = -0.6F;
                localX = -2.3F;
                localY += deckLevel;
                break;
            case 14:
                localZ = 0.6F;
                localX = -2.0F;
                localY += -0.0F;
                break;
            case 15:
                localZ = -0.6F;
                localX = -2.0F;
                localY += -0.0F;
                break;
            case 16:
                localZ = 0.0F;
                localX = 2.0F;
                localY += -0.0F;
                break;
            case 17:
                localZ = 0.0F;
                localX = 1.8F;
                localY += 2.625F;
                break;
            case 18:
                localZ = -1.75F;
                localX = 1.33F;
                localY++;
                break;
            case 19:
                localZ = 1.75F;
                localX = 1.33F;
                localY++;
                break;
            case 20:
                localZ = -1.75F;
                localX = -2.405F;
                localY++;
                break;
            case 21:
                localZ = 1.75F;
                localX = -2.405F;
                localY++;
                break;
            case 22:
                localZ = -1.34F;
                localX = 2.52F;
                localY++;
                break;
            case 23:
                localZ = 0.0F;
                localX = 2.1F;
                localY += 2.9F;
                break;
            case 24:
                localZ = 0.0F;
                localX = 3.1F;
                localY++;
        }

        return new Vec3(localX, localY, localZ);
    }

    @Override
    public float getDamageThreshold() {
        return 512.0F;
    }

    @Override
    public float getDamageRecovery() {
        return 5.333F;
    }

    @Override
    public void tick() {
        this.growth.tick();
        if (this.level() instanceof ServerLevel server) {
            this.broadside.tick(server, this, this);
        }

        if (this.everyNthTickUnique(2)) {
            this.tickBreakIce();
            this.tickDestroyPlants();
            if (!this.level().isClientSide()) {
                for (SailSwitchEntity switchEntity : this.getSailSwitches()) {
                    if (switchEntity.getVehicle() instanceof VehiclePart part) {
                        if (part.slot() == this.SAIL_SWITCHES[0]) {
                            this.setMainsailActive(switchEntity.getSwitched() && !this.isUnderWater());
                        }

                        if (part.slot() == this.SAIL_SWITCHES[1]) {
                            this.setJibsailActive(switchEntity.getSwitched() && !this.isUnderWater());
                        }
                    }
                }

                if ((this.getMainsailActive() || this.getJibsailActive())
                    && this.getControllingPassenger() == null
                    && this.collectPlayersToTakeWith().isEmpty()
                    && this.collectPlayerPassengers().isEmpty()) {
                    this.setTicksNoRiders(this.getTicksNoRiders() + 2);
                    if (this.getTicksNoRiders() >= 200) {
                        for (SailSwitchEntity switchEntityx : this.getSailSwitches()) {
                            switchEntityx.setSwitched(false);
                        }

                        this.setJibsailActive(false);
                        this.setMainsailActive(false);
                    }
                } else {
                    this.setTicksNoRiders(0);
                }

                if (!this.getMainsailActive() && !this.getJibsailActive()) {
                    this.setMainsheetLength(0.0F);
                }
            }
        }

        if (!this.level().isClientSide && RaiderShips.isRaid(this)) {
            this.setMainsailActive(true);
            this.setJibsailActive(true);
        }



        super.tick();
    }

    @Override
    protected void tickControlBoat() {
        if (RaiderShips.isRaid(this)) {
            if (this.level() instanceof ServerLevel server) {
                this.setDeltaMovement(this.patrol.steer(server, this, this.getDeltaMovement().y));
                this.setDeltaRotation(this.patrol.turn);
            }
        } else {
            EmptyCompartmentEntity pilot = this.getPilotCompartment();
            boolean occupied = pilot != null && this.getControllingPassenger() != null;
            float rudder = this.getRudderRotation();
            int steering = occupied ? Boolean.compare(pilot.getInputLeft(), pilot.getInputRight()) : 0;
            if (steering != 0) {
                rudder += steering * (rudder * steering < 0.0F ? 2 : 1);
            } else if (!SailingOptions.current().keepRudder() && YblkShipsConfig.SERVER.rudderScheme.get() == ClientConfig.RudderSchemes.RETURN_TO_CENTER) {
                rudder = Mth.approach(rudder, 0.0F, 0.3F);
            }

            this.setRudderRotation(rudder);
            if (occupied) {
                int trim = Boolean.compare(pilot.getInputUp(), pilot.getInputDown());
                if (trim != 0) {
                    this.setMainsheetLength(this.getMainsheetLength() + trim);
                }
            }

            SailingOptions options = SailingOptions.current();
            if (!options.autoTrim() || occupied && pilot.getInputUp() != pilot.getInputDown()) {
                this.setMainBoomRotation(options.signedSheet(this.getYRot(), this.getLocalWindAngle(), this.getMainsheetLength()));
            } else {
                float angle = Mth.approach(this.getMainBoomRotation(), options.trim(this.getYRot(), this.getLocalWindAngle()), 0.5F);
                this.setMainsheetLength(Math.abs(angle));
                this.setMainBoomRotation(angle);
            }

            if (this.status == AbstractVehicle.MediumStatus.IN_WATER) {
                float helm = !this.getMainsailActive() && !this.getJibsailActive()
                    ? 0.0F
                    : options.helm(this.getYRot(), this.getLocalWindAngle(), this.getDeltaMovement().horizontalDistance());
                this.setDeltaRotation(helm + options.rudderTurn(-this.getRudderRotation(), this.getDeltaMovement().horizontalDistance()));
            }
        }
    }

    @Override
    public void tickCleatInput() {
        if (!this.getJibsailActive() && !this.getMainsailActive()) {
            IHaveMultipleCleats.super.tickCleatInput();
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        InteractionResult cleaning = this.growth.shear(player, hand);
        if (cleaning.consumesAction()) {
            return cleaning;
        } else {
            InteractionResult result = this.interactPaint(player, hand);
            ItemStack heldItem = player.getItemInHand(hand);
            if (heldItem.is(YblkShipsTags.Items.ICEBREAKER_UPGRADES) && !this.breaksIce()) {
                this.setIceBreaker(true);
                if (!player.getAbilities().instabuild) {
                    heldItem.shrink(1);
                }

                this.level().playSound(null, this, SoundEvents.METAL_PLACE, SoundSource.BLOCKS, 1.5F, this.level().getRandom().nextFloat() * 0.1F + 0.9F);
                return InteractionResult.SUCCESS;
            } else if (heldItem.is(Items.NAME_TAG) && this.isFunctional()) {
                boolean changed = heldItem.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME) && !heldItem.getHoverName().equals(this.getCustomName());
                InteractionResult renamed = ShipNames.apply(this, player, hand);

                return renamed;
            } else {
                return result == null ? super.interact(player, hand) : result;
            }
        }
    }

    @Override
    public float getCleatMovementMultiplier() {
        return 5.0F;
    }

    @Override
    protected void tickTurnSpeedFactor() {
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROWTH, 0);
        builder.define(DATA_ID_MAIN_BOOM_ROTATION, 0.0F);
        builder.define(DATA_ID_RUDDER_ROTATION, 0.0F);
        builder.define(DATA_ID_MAINSAIL_ACTIVE, false);
        builder.define(DATA_ID_JIBSAIL_ACTIVE, false);
        builder.define(DATA_ID_TICKS_NO_RIDERS, 0);
        builder.define(DATA_ID_MAINSHEET_LENGTH, 0.0F);
        builder.define(DATA_ID_JIBSAIL_DYE, DyeColor.WHITE);
        builder.define(DATA_ID_MAINSAIL_DYE, DyeColor.WHITE);
        builder.define(DATA_ID_PAINT_COLOR, Optional.empty());
        builder.define(DATA_ID_ICEBREAKER, false);
    }

    @Override
    public int[] getWindlassIndices() {
        return this.WINDLASSES;
    }

    public float getSailWorldRotation() {
        return Mth.wrapDegrees(this.getMainBoomRotation() + Mth.wrapDegrees(this.getYRot()));
    }

    @Nullable
    public Entity getSailingVehiclePartAsEntity() {
        return this.partAt(13);
    }

    @Override
    public Item getDropItem() {
        return this.boatMaterial.getDeckItem();
    }

    @Nullable
    public EmptyCompartmentEntity getSailingCompartment() {
        Entity vehiclePart = this.getSailingVehiclePartAsEntity();
        if (vehiclePart instanceof VehiclePart && vehiclePart.isVehicle()) {
            return vehiclePart.getFirstPassenger() instanceof EmptyCompartmentEntity emptyCompartmentEntity ? emptyCompartmentEntity : null;
        } else {
            return null;
        }
    }

    @Override
    protected void tickPaddlingEffects() {
    }

    @Override
    protected float getPaddleMultiplier() {
        return 0.0F;
    }

    @Override
    protected float[] getPaddleAcceleration() {
        return new float[]{0.0F, 0.0F, 0.0F};
    }

    @Override
    protected float getMomentumSubtractor() {
        return 5.0E-4F;
    }

    @Override
    protected void tickWindInput() {
        super.tickWindInput();
        if (this.status == AbstractVehicle.MediumStatus.IN_WATER) {
            if (this.getControllingPassenger() == null || !this.getMainsailActive() && !this.getJibsailActive()) {
                Vec3 v = this.getDeltaMovement();
                this.setDeltaMovement(v.horizontalDistanceSqr() < 4.0E-6 ? new Vec3(0.0, v.y, 0.0) : v.multiply(0.84, 1.0, 0.84));
            } else {
                Vec3 thrust = this.sailThrust();
                this.setDeltaMovement(this.getDeltaMovement().add(thrust));
                if (this.isAnchorDown()) {
                    this.setDeltaMovement(this.getDeltaMovement().multiply(0.5, 1.0, 0.5));
                }
            }
        }
    }

    private Vec3 sailThrust() {
        return SailForces.thrust(
            this.getYRot(),
            this.getLocalWindAngle(),
            this.getLocalWindSpeed(),
            this.getDeltaMovement(),
            this.getMainBoomRotation(),
            this.getMainsailActive(),
            this.getJibsailActive()
        );
    }

    @Override
    protected double windDriftMultiplier() {
        return this.getControllingPassenger() == null || !this.getMainsailActive() && !this.getJibsailActive() ? 0.0 : 0.3;
    }

    @Override
    public void tickAnchorInput() {
        if (!this.getMainsailActive() && !this.getJibsailActive()) {
            IHaveAnchorWindlass.super.tickAnchorInput();
        }
    }

    public float[] getMainsailWindAngleAndForce() {
        Vec3 thrust = this.sailThrust();
        float yaw = (float)Math.toDegrees(Math.atan2(-thrust.x, thrust.z));
        return new float[]{yaw, (float)thrust.length()};
    }

    public float getMainBoomRotation() {
        return Mth.wrapDegrees((Float)this.entityData.get(DATA_ID_MAIN_BOOM_ROTATION));
    }

    public void setMainBoomRotation(float rotation) {
        this.entityData.set(DATA_ID_MAIN_BOOM_ROTATION, Mth.clamp(rotation, -1.0F * this.getMainsheetLength(), this.getMainsheetLength()));
    }

    public float getMainsheetLength() {
        return Mth.wrapDegrees((Float)this.entityData.get(DATA_ID_MAINSHEET_LENGTH));
    }

    public void setMainsheetLength(float length) {
        this.entityData.set(DATA_ID_MAINSHEET_LENGTH, Mth.clamp(length, 0.0F, 45.0F));
    }

    public void setRudderRotation(float rotation) {
        this.entityData.set(DATA_ID_RUDDER_ROTATION, Mth.clamp(rotation, -45.0F, 45.0F));
    }

    public float getRudderRotation() {
        return (Float)this.entityData.get(DATA_ID_RUDDER_ROTATION);
    }

    public void setMainsailActive(boolean mainsail) {
        this.entityData.set(DATA_ID_MAINSAIL_ACTIVE, mainsail);
    }

    public boolean getMainsailActive() {
        return (Boolean)this.entityData.get(DATA_ID_MAINSAIL_ACTIVE);
    }

    public void setJibsailActive(boolean jibsail) {
        this.entityData.set(DATA_ID_JIBSAIL_ACTIVE, jibsail);
    }

    public boolean getJibsailActive() {
        return (Boolean)this.entityData.get(DATA_ID_JIBSAIL_ACTIVE);
    }

    public void setTicksNoRiders(int ticks) {
        this.entityData.set(DATA_ID_TICKS_NO_RIDERS, ticks);
    }

    public int getTicksNoRiders() {
        return (Integer)this.entityData.get(DATA_ID_TICKS_NO_RIDERS);
    }

    public DyeColor getMainsailDye() {
        return (DyeColor)this.entityData.get(DATA_ID_MAINSAIL_DYE);
    }

    public void setMainsailDye(DyeColor paintColor) {
        this.entityData.set(DATA_ID_MAINSAIL_DYE, paintColor);
    }

    public void clearMainsailDye() {
        this.entityData.set(DATA_ID_MAINSAIL_DYE, DyeColor.WHITE);
    }

    public DyeColor getJibsailDye() {
        return (DyeColor)this.entityData.get(DATA_ID_JIBSAIL_DYE);
    }

    public void setJibsailDye(DyeColor paintColor) {
        this.entityData.set(DATA_ID_JIBSAIL_DYE, paintColor);
    }

    public void clearJibsailDye() {
        this.entityData.set(DATA_ID_JIBSAIL_DYE, DyeColor.WHITE);
    }

    @Override
    public void setPaintColor(DyeColor paintColor) {
        this.entityData.set(DATA_ID_PAINT_COLOR, Optional.of(paintColor));
    }

    public void setIceBreaker(boolean icebreaker) {
        this.entityData.set(DATA_ID_ICEBREAKER, icebreaker);
    }

    @Override
    public Optional<DyeColor> getPaintColor() {
        return (Optional<DyeColor>)this.entityData.get(DATA_ID_PAINT_COLOR);
    }

    @Override
    public void clearPaint() {
        this.entityData.set(DATA_ID_PAINT_COLOR, Optional.empty());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag pCompound) {
        this.growth.load(pCompound);
        this.broadside.load(pCompound);
        super.readAdditionalSaveData(pCompound);
        this.setMainsheetLength(pCompound.getFloat("mainSheetLength"));
        this.setMainBoomRotation(pCompound.getFloat("mainBoomRotation"));
        this.setRudderRotation(pCompound.getFloat("rudderRotation"));
        this.setMainsailActive(pCompound.getBoolean("mainsailActive"));
        this.setJibsailActive(pCompound.getBoolean("jibsailActive"));
        this.setTicksNoRiders(pCompound.getInt("ticksNoRiders"));
        this.setIceBreaker(pCompound.getBoolean("icebreaker"));
        if (pCompound.contains("jibsailDye", 1)) {
            this.setJibsailDye(DyeColor.byId(pCompound.getByte("jibsailDye")));
        }

        if (pCompound.contains("mainsailDye", 1)) {
            this.setMainsailDye(DyeColor.byId(pCompound.getByte("mainsailDye")));
        }

        if (pCompound.contains("paint", 1)) {
            this.setPaintColor(DyeColor.byId(pCompound.getByte("paint")));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag pCompound) {
        this.growth.save(pCompound);
        this.broadside.save(pCompound);
        super.addAdditionalSaveData(pCompound);
        pCompound.putFloat("mainBoomRotation", this.getMainBoomRotation());
        pCompound.putFloat("rudderRotation", this.getRudderRotation());
        pCompound.putBoolean("mainsailActive", this.getMainsailActive());
        pCompound.putBoolean("jibsailActive", this.getJibsailActive());
        pCompound.putInt("ticksNoRiders", this.getTicksNoRiders());
        pCompound.putFloat("mainSheetLength", this.getMainsheetLength());
        pCompound.putBoolean("icebreaker", this.breaksIce());
        DyeColor paintColor = this.getJibsailDye();
        if (paintColor != DyeColor.WHITE) {
            pCompound.putByte("jibsailDye", (byte)paintColor.getId());
        }

        paintColor = this.getMainsailDye();
        if (paintColor != DyeColor.WHITE) {
            pCompound.putByte("mainsailDye", (byte)paintColor.getId());
        }

        this.getPaintColor().ifPresent(dyeColor -> pCompound.putByte("paint", (byte)dyeColor.getId()));
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        ArrayList<IngameOverlays.IconState> states = new ArrayList<>();

        for (ItemStack itemStack : player.getHandSlots()) {
            if (itemStack.is(YblkShipsTags.Items.ICEBREAKER_UPGRADES) && !this.breaksIce()) {
                states.add(IngameOverlays.IconState.HAMMER);
                return states;
            }
        }

        for (ItemStack itemStackx : player.getHandSlots()) {
            if (itemStackx.is(Items.NAME_TAG)) {
                states.add(IngameOverlays.IconState.BRUSH);
                return states;
            }
        }

        return super.getIconStates(player);
    }

    @Override
    public boolean breaksIce() {
        return (Boolean)this.entityData.get(DATA_ID_ICEBREAKER);
    }
}
