package com.yab1oko.yblkships.common.entity.vehicle;

import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IAmTiny;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveAnchorWindlass;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveCleats;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IPaintable;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.network.DeckPose;
import com.yab1oko.yblkships.network.PacketHandler;
import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.RowingSeat;
import com.yab1oko.yblkships.physics.WindField;
import com.yab1oko.yblkships.util.BoatMaterial;
import com.yab1oko.yblkships.wind.Wind;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags.Items;
import net.minecraftforge.network.PacketDistributor;

public abstract class AbstractYblkBoatEntity extends AbstractVehicle implements HullCollision.Vessel, RaiderShips.PassengerSeats {
    public final DeckWalking deck = new DeckWalking(
        this,
        (player, ship, local, lift) -> PacketHandler.send(
            PacketDistributor.TRACKING_ENTITY_AND_SELF.with(() -> player), new DeckPose(player.getId(), ship.getId(), local, lift)
        )
    );
    public static final int PADDLE_LEFT = 0;
    public static final int PADDLE_RIGHT = 1;
    public static final double PADDLE_SOUND_TIME = Math.PI / 4;
    protected static final EntityDataAccessor<Boolean> DATA_ID_PADDLE_LEFT = SynchedEntityData.defineId(
        AbstractYblkBoatEntity.class, EntityDataSerializers.BOOLEAN
    );
    protected static final EntityDataAccessor<Boolean> DATA_ID_PADDLE_RIGHT = SynchedEntityData.defineId(
        AbstractYblkBoatEntity.class, EntityDataSerializers.BOOLEAN
    );
    protected static final EntityDataAccessor<Boolean> DATA_ID_IMMOBILE = SynchedEntityData.defineId(
        AbstractYblkBoatEntity.class, EntityDataSerializers.BOOLEAN
    );
    public static final int WIND_UPDATE_TICKS = 40;
    protected final float[] paddlePositions = new float[2];
    protected final BoatMaterial boatMaterial;

    @Override
    public boolean boardMob(Mob mob) {
        if ((this instanceof RowboatEntity || this instanceof SloopEntity)
            && (RaiderShips.compatible(mob) || RaiderShips.isRaid(this) && RaiderShips.station(mob) >= 0)) {
            int[] seats = this.getCompartmentIndices();
            if (RaiderShips.isRaid(this)) {
                seats = new int[]{RaiderShips.station(mob)};
            }

            for (int slot : seats) {
                if (slot >= 0 && (slot != 0 || mob.getTags().contains("yblk_ships.captain"))) {
                    Entity seat = this.openSlot(slot);
                    if (seat instanceof EmptyCompartmentEntity && !seat.isVehicle() && mob.startRiding(seat)) {
                        mob.getNavigation().stop();
                        return true;
                    }
                }
            }

            return false;
        } else {
            return false;
        }
    }

    @Override
    public HullCollision.Hull hull() {
        return this instanceof RowboatEntity ? HullCollision.Hull.ROWBOAT : HullCollision.Hull.SLOOP;
    }

    public String hullWoodName() {
        return this.boatMaterial.getSerializedName();
    }

    public AbstractYblkBoatEntity(EntityType<? extends AbstractYblkBoatEntity> entityType, Level level, BoatMaterial boatMaterial) {
        super(entityType, level);
        this.boatMaterial = boatMaterial;
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(DATA_ID_PADDLE_LEFT, false);
        this.entityData.define(DATA_ID_PADDLE_RIGHT, false);
        this.entityData.define(DATA_ID_IMMOBILE, false);
    }

    @Override
    public float renderSizeForCompartments() {
        return 0.6875F;
    }

    @Override
    public void tick() {
        super.tick();
        Vec3 previousPosition = this.position();
        float previousYaw = this.getYRot();
        List<Entity> standing = this.deckOccupants();
        if (this.level() instanceof ServerLevel server && this.isFunctional()) {
            if (this instanceof RowboatEntity || this instanceof SloopEntity) {
                RaiderShips.pickup(server, this, this);
            }

            this.deck.acquire();
        }

        if (this.level().isClientSide()) {
            this.tickLerp();
            this.updateSlotTargets();
            this.tickEffects();
            this.tickPaddlingEffects();
            this.carryDeck(standing, previousPosition, previousYaw);
        } else {
            this.oldStatus = this.status;
            this.status = this.getStatus();
            if (this.getHurtTime() > 0) {
                this.setHurtTime(this.getHurtTime() - 1);
            }

            if (!this.isFunctional()) {
                if (this.status == AbstractVehicle.MediumStatus.IN_WATER) {
                    this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.1, 0.0));
                }

                for (Entity entity : this.getPassengers()) {
                    entity.unRide();
                    entity.kill();
                }

                if (this.getDamage() > this.getDeathDamageThreshold()) {
                    this.kill();
                }
            }

            if (this.status == AbstractVehicle.MediumStatus.UNDER_WATER && this.isFunctional() && this.tickCount % 20 == 0) {
                this.hurt(this.damageSources().drown(), this.getDamageRecovery());
            }

            if (this.everyNthTickUnique(5)
                && this.level().getBlockState(this.blockPosition()).is(Blocks.ICE)
                && this.level().getBlockState(this.blockPosition().above()).is(Blocks.AIR)) {
                this.setPos(this.getPosition(0.0F).add(0.0, 1.0, 0.0));
            }

            this.tickEffects();
            this.tickWindInput();
            if (this instanceof IHaveCleats) {
                ((IHaveCleats)this).tickCleatInput();
            }

            if (this instanceof IHaveAnchorWindlass) {
                ((IHaveAnchorWindlass)this).tickAnchorInput();
            }

            this.tickFloatBoat();
            this.tickControlBoat();
            if (this.everyNthTickUnique(4)) {
                Player player = this.level().getNearestPlayer(this, 144.0);
                if (player != null) {
                    if (this.distanceTo(player) < 128.0F) {
                        this.setImmobile(false);
                    }
                } else {
                    this.setImmobile(true);
                }
            }

            if (!this.getImmobile()) {
                Vec3 motion = this.getDeltaMovement();
                double fraction = HullCollision.moveFraction(this, this.hull(), motion, this.getDeltaRotation());
                this.move(MoverType.SELF, motion.multiply(fraction, 1.0, fraction));
                this.setYRot(this.getYRot() + (float)(fraction * this.getDeltaRotation()));
                if (fraction < 1.0) {
                    this.setDeltaMovement(this.getDeltaMovement().multiply(0.0, 1.0, 0.0));
                }
            }

            this.tickPaddlingEffects();
            this.carryDeck(standing, previousPosition, previousYaw);
            this.deck.advance();
            this.updateSlotTargets();
        }
    }

    public boolean isControlledByLocalInstance() {
        return !this.level().isClientSide();
    }

    @Override
    public float getDeathDamageThreshold() {
        return this.getDamageThreshold() * 1.25F;
    }

    protected void tickWindInput() {
        if (this.status == AbstractVehicle.MediumStatus.IN_WATER || this.status == AbstractVehicle.MediumStatus.IN_AIR) {
            double windFunction = Mth.clamp(this.getLocalWindAngleAndSpeed()[1], 0.001, 0.002 * this.getBoundingBox().getXsize()) * this.windDriftMultiplier();
            float windDifference = Mth.degreesDifference(this.getLocalWindAngleAndSpeed()[0], Mth.wrapDegrees(this.getYRot()));
            if (Math.abs(windDifference) < 90.0F) {
                float angleMultiplier = Math.abs((Math.abs(windDifference) - 90.0F) / 90.0F);
                this.setDeltaMovement(
                    this.getDeltaMovement()
                        .add(
                            Mth.sin(-this.getYRot() * (float) (Math.PI / 180.0)) * windFunction * 0.45 * angleMultiplier,
                            0.0,
                            Mth.cos(this.getYRot() * (float) (Math.PI / 180.0)) * windFunction * 0.45 * angleMultiplier
                        )
                );
            }

            this.setDeltaMovement(
                this.getDeltaMovement()
                    .add(
                        Mth.sin(-this.getLocalWindAngleAndSpeed()[0] * (float) (Math.PI / 180.0)) * windFunction * 0.55,
                        0.0,
                        Mth.cos(this.getLocalWindAngleAndSpeed()[0] * (float) (Math.PI / 180.0)) * windFunction * 0.55
                    )
            );
        }
    }

    protected abstract double windDriftMultiplier();

    protected void tickFloatBoat() {
        double gravityAccel = this.isNoGravity() ? 0.0 : -0.04F;
        double d2 = 0.0;
        this.invFriction = 0.05F;
        if (this.oldStatus == AbstractVehicle.MediumStatus.IN_AIR
            && this.status != AbstractVehicle.MediumStatus.IN_AIR
            && this.status != AbstractVehicle.MediumStatus.ON_LAND) {
            this.waterLevel = this.getY(1.0);
            this.setPos(this.getX(), this.getWaterLevelAbove() - this.getBbHeight() + 0.101, this.getZ());
            this.setDeltaMovement(this.getDeltaMovement().multiply(1.0, 0.0, 1.0));
            this.lastYd = 0.0;
            this.status = AbstractVehicle.MediumStatus.IN_WATER;
        } else {
            if (this.status == AbstractVehicle.MediumStatus.IN_WATER || this.status == AbstractVehicle.MediumStatus.UNDER_FLOWING_WATER) {
                d2 = (this.waterLevel - this.getY()) / this.getBbHeight() + 0.1;
                this.invFriction = 0.9F;
            } else if (this.status == AbstractVehicle.MediumStatus.UNDER_WATER) {
                d2 = 0.01F;
                this.invFriction = 0.45F;
            } else if (this.status == AbstractVehicle.MediumStatus.IN_AIR) {
                this.invFriction = 0.9F;
            } else if (this.status == AbstractVehicle.MediumStatus.ON_LAND) {
                this.invFriction = this.landFriction;
                if (this.invFriction > 0.5F) {
                    this.invFriction = 0.5F;
                }

                if (this.getControllingPassenger() instanceof Player) {
                    this.landFriction /= 2.0F;
                }
            }

            if (Math.abs(this.getDeltaRotation()) > 0.0F) {
                float rotationalFriction = Math.abs(this.getDeltaRotation()) / 48.0F;
                float modifiedFriction = this.invFriction - rotationalFriction;
                if (modifiedFriction > 2.0F) {
                    modifiedFriction = 2.0F;
                } else if (modifiedFriction < 0.0F) {
                    modifiedFriction = 0.0F;
                }

                this.invFriction = modifiedFriction;
            }

            this.tickTurnSpeedFactor();
            Vec3 vec3 = this.getDeltaMovement();
            this.setDeltaMovement(vec3.x * this.invFriction, vec3.y + gravityAccel, vec3.z * this.invFriction);
            if (d2 > 0.0) {
                Vec3 movement = this.getDeltaMovement();
                this.setDeltaMovement(movement.x, (movement.y + d2 * 0.06153846016296973) * 0.75, movement.z);
            }

            if (this.status == AbstractVehicle.MediumStatus.UNDER_WATER
                && this.level().getFluidState(this.blockPosition().above(3)).isEmpty()
                && this.isFunctional()) {
                this.setDeltaMovement(this.getDeltaMovement().x, 0.05, this.getDeltaMovement().z);
            }
        }
    }

    protected void tickTurnSpeedFactor() {
        if (this.getPilotCompartment() != null) {
            double turnSpeedFactor = this.getDeltaMovement().length() * 12.0;
            if (!this.getPilotCompartment().getInputLeft() && !this.getPilotCompartment().getInputRight()) {
                this.setDeltaRotation(this.getDeltaRotation() * (this.invFriction / 2.0F));
            } else {
                this.setDeltaRotation(this.invFriction / 3.0F * this.getDeltaRotation());
                this.setDeltaRotation((float)(turnSpeedFactor * this.getDeltaRotation()));
            }
        }
    }

    protected void tickControlBoat() {
        if (this.getPilotCompartment() != null) {
            boolean inputUp = this.getPilotCompartment().getInputUp();
            boolean inputDown = this.getPilotCompartment().getInputDown();
            boolean inputLeft = this.getPilotCompartment().getInputLeft();
            boolean inputRight = this.getPilotCompartment().getInputRight();
            float acceleration = 0.0F;
            float paddleMultiplier = this.getPaddleMultiplier();
            float forward = this.getPaddleAcceleration()[0];
            float backward = this.getPaddleAcceleration()[1];
            float turning = this.getPaddleAcceleration()[2];
            if (inputLeft) {
                this.setDeltaRotation(this.getDeltaRotation() - this.getTurnSpeed());
            }

            if (inputRight) {
                this.setDeltaRotation(this.getDeltaRotation() + this.getTurnSpeed());
            }

            if (inputRight != inputLeft && !inputUp && !inputDown) {
                acceleration += turning * paddleMultiplier;
            }

            if (inputUp) {
                acceleration += forward * paddleMultiplier;
            }

            if (inputDown) {
                acceleration -= backward * paddleMultiplier;
            }

            if (Math.abs(acceleration) > Math.abs(this.getAcceleration())) {
                this.setAcceleration(acceleration);
            } else {
                if (Math.abs(this.getAcceleration()) < 1.0F) {
                    this.setAcceleration(0.0F);
                } else if (this.getAcceleration() > 0.0F) {
                    this.setAcceleration(this.getAcceleration() - this.getMomentumSubtractor());
                } else if (this.getAcceleration() < 0.0F) {
                    this.setAcceleration(this.getAcceleration() + this.getMomentumSubtractor());
                }

                acceleration = this.getAcceleration();
            }

            this.setDeltaMovement(
                this.getDeltaMovement()
                    .add(
                        Mth.sin(-this.getYRot() * (float) (Math.PI / 180.0)) * acceleration,
                        0.0,
                        Mth.cos(this.getYRot() * (float) (Math.PI / 180.0)) * acceleration
                    )
            );
            if (this instanceof RowboatEntity rowboat) {
                int count = rowboat.getOars().getId();
                int thrust = Boolean.compare(inputUp, inputDown);
                int turn = Boolean.compare(inputRight, inputLeft);
                this.setPaddleState(RowingSeat.drivesOar(count, 0, thrust, turn), RowingSeat.drivesOar(count, 1, thrust, turn));
            } else {
                this.setPaddleState(inputRight && !inputLeft || inputUp, inputLeft && !inputRight || inputUp);
            }
        }
    }

    protected abstract float getPaddleMultiplier();

    protected float[] getPaddleAcceleration() {
        float forward = 0.055F;
        float backward = 0.025F;
        float turning = 0.005F;
        return new float[]{forward, backward, turning};
    }

    protected float getTurnSpeed() {
        return 1.0F;
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.is(this.getDropItem()) || stack.is(ItemTags.PLANKS) && this.getDamage() > 0.0F) {
            if (this.level().isClientSide) {
                return InteractionResult.SUCCESS;
            }

            if (player.getAbilities().instabuild) {
                this.setDamage(0.0F);
                return InteractionResult.SUCCESS;
            }

            if (this.getDamage() > 0.0F) {
                this.setDamage(Math.max(0.0F, this.getDamage() - this.getDamageRecovery()));
                stack.split(1);
                player.swing(hand);
                this.level().playSound(null, this, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.5F, this.level().getRandom().nextFloat() * 0.1F + 0.9F);
                return InteractionResult.SUCCESS;
            }
        }

        return InteractionResult.PASS;
    }

    public boolean fireImmune() {
        return this.boatMaterial.withstandsLava();
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        ArrayList<IngameOverlays.IconState> states = new ArrayList<>();
        if (this instanceof IAmTiny) {
            return states;
        } else {
            for (ItemStack itemStack : player.getHandSlots()) {
                if (itemStack.isEmpty()) {
                    return states;
                }

                if (itemStack.is(this.getDropItem()) && this.getDamage() > 0.0F) {
                    states.add(IngameOverlays.IconState.HAMMER);
                    return states;
                }

                if ((itemStack.is(Items.DYES) || itemStack.is(net.minecraft.world.item.Items.WATER_BUCKET))
                    && this instanceof IPaintable paintable
                    && (paintable.getPaintColor().isEmpty() || paintable.getPaintColor().get() != ((DyeItem)itemStack.getItem()).getDyeColor())) {
                    states.add(IngameOverlays.IconState.BRUSH);
                    return states;
                }
            }

            return states;
        }
    }

    protected abstract float getMomentumSubtractor();

    protected void tickEffects() {
        if (this.status == AbstractVehicle.MediumStatus.IN_WATER && !this.getPassengers().isEmpty()) {
            if (Math.abs(this.getDeltaRotation()) > 2.0F) {
                this.level()
                    .addParticle(
                        ParticleTypes.SPLASH, this.getX() + this.random.nextFloat(), this.getY() + 0.7, this.getZ() + this.random.nextFloat(), 0.0, 0.0, 0.0
                    );
                if (this.random.nextInt(20) == 0) {
                    this.level()
                        .playLocalSound(
                            this.getX(),
                            this.getY(),
                            this.getZ(),
                            this.getSwimSound(),
                            this.getSoundSource(),
                            0.2F,
                            0.8F + 0.4F * this.random.nextFloat(),
                            false
                        );
                }

                if (this.getPilotCompartment() != null
                    && Math.abs(this.getDeltaRotation()) > 5.0F
                    && (this.getPilotCompartment().getInputRight() || this.getPilotCompartment().getInputLeft())) {
                    this.level()
                        .playLocalSound(
                            this.getX(),
                            this.getY(),
                            this.getZ(),
                            this.getSwimHighSpeedSplashSound(),
                            this.getSoundSource(),
                            0.2F,
                            0.8F + 0.4F * this.random.nextFloat(),
                            false
                        );
                    Vec3 splashOffset = this.getDeltaMovement().yRot(45.0F);
                    if (this.getPilotCompartment().getInputLeft()) {
                        splashOffset = this.getDeltaMovement().yRot(-45.0F);
                    }

                    splashOffset.normalize();

                    for (int i = 0; i < 8; i++) {
                        this.level()
                            .addParticle(
                                ParticleTypes.BUBBLE_POP,
                                this.getX() + this.random.nextFloat() + splashOffset.x * 2.0 + this.getDeltaMovement().x * i,
                                this.getY() + 0.7,
                                this.getZ() + this.random.nextFloat() + splashOffset.z * 2.0 + this.getDeltaMovement().x * i,
                                0.0,
                                0.0,
                                0.0
                            );
                        this.level()
                            .addParticle(
                                ParticleTypes.SPLASH,
                                this.getX() + this.random.nextFloat() + splashOffset.x * 2.0 + this.getDeltaMovement().x * i,
                                this.getY() + 0.7,
                                this.getZ() + this.random.nextFloat() + splashOffset.z * 2.0 + this.getDeltaMovement().x * i,
                                0.0,
                                0.0,
                                0.0
                            );
                    }
                }
            } else if (this.getDeltaMovement().length() > 0.1 && this.random.nextInt(8) == 0) {
                this.level()
                    .playLocalSound(
                        this.getX(), this.getY(), this.getZ(), this.getSwimSound(), this.getSoundSource(), 0.1F, 0.8F + 0.4F * this.random.nextFloat(), false
                    );
                this.level()
                    .addParticle(
                        ParticleTypes.SPLASH, this.getX() + this.random.nextFloat(), this.getY() + 0.7, this.getZ() + this.random.nextFloat(), 0.0, 0.0, 0.0
                    );
            }
        }
    }

    protected void tickPaddlingEffects() {
        for (int i = 0; i <= 1; i++) {
            if (this.getPaddleState(i)) {
                if (!this.isSilent()
                    && this.paddlePositions[i] % (float) (Math.PI * 2) <= (float) (Math.PI / 4)
                    && (this.paddlePositions[i] + (float) (Math.PI / 8)) % (float) (Math.PI * 2) >= (float) (Math.PI / 4)) {
                    SoundEvent soundevent = this.getPaddleSound();
                    if (soundevent != null) {
                        Vec3 vec3 = this.getViewVector(1.0F);
                        double d0 = i == 1 ? -vec3.z : vec3.z;
                        double d1 = i == 1 ? vec3.x : -vec3.x;
                        this.level()
                            .playSound(
                                null,
                                this.getX() + d0,
                                this.getY(),
                                this.getZ() + d1,
                                soundevent,
                                this.getSoundSource(),
                                1.0F,
                                0.8F + 0.4F * this.random.nextFloat()
                            );
                        this.level()
                            .gameEvent(
                                this.getControllingPassenger(),
                                GameEvent.SPLASH,
                                new BlockPos((int)(this.getX() + d0), (int)this.getY(), (int)(this.getZ() + d1))
                            );
                    }
                }

                this.paddlePositions[i] = this.paddlePositions[i] + (float) (Math.PI / 8);
            } else {
                this.paddlePositions[i] = 0.0F;
            }
        }
    }

    @Deprecated(
        forRemoval = true
    )
    public float[] getLocalWindAngleAndSpeed() {
        return new float[]{this.getLocalWindAngle(), this.getLocalWindSpeed()};
    }

    public float getLocalWindAngle() {
        return this.getWind().angle;
    }

    public float getLocalWindSpeed() {
        return Math.max(0.0F, this.getWind().speed);
    }

    @Nullable
    protected SoundEvent getPaddleSound() {
        switch (this.getStatus()) {
            case IN_WATER:
            case UNDER_WATER:
            case UNDER_FLOWING_WATER:
                return SoundEvents.BOAT_PADDLE_WATER;
            case ON_LAND:
                return SoundEvents.BOAT_PADDLE_LAND;
            case IN_AIR:
            default:
                return null;
        }
    }

    public void setPaddleState(boolean pLeft, boolean pRight) {
        this.entityData.set(DATA_ID_PADDLE_LEFT, pLeft);
        this.entityData.set(DATA_ID_PADDLE_RIGHT, pRight);
    }

    public float getRowingTime(int pSide, float pLimbSwing) {
        return this.getPaddleState(pSide)
            ? Mth.clampedLerp(this.paddlePositions[pSide] - (float) (Math.PI / 8), this.paddlePositions[pSide], pLimbSwing)
            : 0.0F;
    }

    public boolean getPaddleState(int side) {
        return (Boolean)this.entityData.get(side == 0 ? DATA_ID_PADDLE_LEFT : DATA_ID_PADDLE_RIGHT) && this.getControllingPassenger() != null;
    }

    public Wind getWind() {
        WindField field = DimensionWind.sample(this.level(), this.blockPosition());
        return new Wind(field.speed(), field.yaw());
    }

    public void setImmobile(boolean immobile) {
        this.entityData.set(DATA_ID_IMMOBILE, immobile);
    }

    public boolean getImmobile() {
        return (Boolean)this.entityData.get(DATA_ID_IMMOBILE);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag pCompound) {
        super.readAdditionalSaveData(pCompound);
        this.setImmobile(pCompound.getBoolean("immobile"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag pCompound) {
        super.addAdditionalSaveData(pCompound);
        pCompound.putBoolean("immobile", this.getImmobile());
    }

    public float getWindLocalRotation() {
        return Mth.wrapDegrees(this.getLocalWindAngleAndSpeed()[0] - Mth.wrapDegrees(this.getYRot()));
    }
}
