package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment;

import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.common.entity.IHaveIcons;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.VehiclePart;
import com.yab1oko.yblkships.util.CommonHelper;
import java.util.ArrayList;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

public abstract class AbstractCompartmentEntity extends Entity implements IHaveIcons {
    private static final EntityDataAccessor<Integer> DATA_ID_HURT = SynchedEntityData.defineId(AbstractCompartmentEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ID_HURT_DIR = SynchedEntityData.defineId(AbstractCompartmentEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> DATA_ID_DAMAGE = SynchedEntityData.defineId(AbstractCompartmentEntity.class, EntityDataSerializers.FLOAT);
    private static final float DAMAGE_TO_BREAK = 10.0F;
    private static final float DAMAGE_RECOVERY = 0.5F;
    public int lifespan = 6000;
    protected int lerpSteps;
    protected double lerpX;
    protected double lerpY;
    protected double lerpZ;
    protected double lerpYRot;
    protected double lerpXRot;
    @Nullable
    protected VehiclePart ridingThisPart = null;
    protected int vehiclePassengerIndex = -1;
    private int notRidingTicks = 0;

    public AbstractCompartmentEntity(CompartmentType<? extends AbstractCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(DATA_ID_HURT, 0);
        builder.define(DATA_ID_HURT_DIR, 1);
        builder.define(DATA_ID_DAMAGE, 0.0F);
    }

    protected AbstractCompartmentEntity swapCompartments(AbstractCompartmentEntity newCompartment) {
        this.spawnAtLocation(this.getDropStack(), 1.0F);
        this.stopRiding();
        this.discard();
        newCompartment.setYRot(this.getYRot());
        newCompartment.setPos(this.getX(), this.getY(), this.getZ());
        newCompartment.ridingThisPart = this.ridingThisPart;

        assert this.ridingThisPart != null;

        newCompartment.startRiding(this.ridingThisPart);
        this.level().addFreshEntity(newCompartment);
        return newCompartment;
    }

    public void tick() {
        if (this.ridingThisPart == null && this.isPassenger() && this.getVehicle() instanceof VehiclePart) {
            this.ridingThisPart = (VehiclePart)this.getVehicle();
        }

        if (this.vehiclePassengerIndex == -1 && this.isPassenger() && this.getRootVehicle() instanceof AbstractVehicle vehicle && vehicle.hasAllParts()) {
            this.vehiclePassengerIndex = this.getVehicle() instanceof VehiclePart part ? part.slot() : -1;
        }

        if (!this.isPassenger()) {
            this.vehiclePassengerIndex = -1;
            this.checkInsideBlocks();
            if (!(this instanceof EmptyCompartmentEntity)) {
                this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.04, 0.0));
                if (this.isInWater()) {
                    if (this.getFluidTypeHeight(this.getEyeInFluidType()) > this.getEyeHeight() - 0.25) {
                        this.setDeltaMovement(0.0, this.getBuoyancy(), 0.0);
                    }

                    if (!this.onGround()) {
                        this.setYRot(this.getYRot() + 0.4F);
                    }
                }

                if (!this.onGround() || this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5F || (this.tickCount + this.getId()) % 4 == 0) {
                    this.move(MoverType.SELF, this.getDeltaMovement());
                    float f1 = 0.98F;
                    this.setDeltaMovement(this.getDeltaMovement().multiply(f1, 0.98, f1));
                    if (this.onGround()) {
                        Vec3 vec31 = this.getDeltaMovement();
                        if (vec31.y < 0.0) {
                            this.setDeltaMovement(vec31.multiply(1.0, -0.5, 1.0));
                        }
                    }
                }

                if (!this.level().isClientSide()) {
                    this.notRidingTicks++;
                    if (this.notRidingTicks > this.lifespan) {
                        this.spawnAtLocation(this.getDropStack(), 1.0F);
                        this.discard();
                    }
                }

                this.updateInWaterStateAndDoFluidPushing();
            } else if (!this.level().isClientSide()) {
                this.notRidingTicks++;
                if (this.notRidingTicks > 1) {
                    this.spawnAtLocation(this.getDropStack(), 1.0F);
                    this.discard();
                }
            }
        } else if (this.level().isClientSide()) {
            this.notRidingTicks = 0;
        }

        if (this.getHurtTime() > 0) {
            this.setHurtTime(this.getHurtTime() - 1);
        }

        if (this.getDamage() > 0.0F) {
            this.setDamage(this.getDamage() - 0.5F);
        }

        super.tick();
        this.tickLerp();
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

    public void lerpTo(double posX, double posY, double posZ, float yaw, float pitch, int pPosRotationIncrements, boolean teleport) {
        this.lerpX = posX;
        this.lerpY = posY;
        this.lerpZ = posZ;
        this.lerpYRot = yaw;
        this.lerpXRot = pitch;
        this.lerpSteps = 10;
    }

    public boolean isInvulnerableTo(DamageSource pSource) {
        return pSource.is(DamageTypeTags.IS_EXPLOSION) ? true : super.isInvulnerableTo(pSource);
    }

    public boolean adjustFitting(Player player, ItemStack held) {
        if (!(player.mayBuild() && !(this instanceof EmptyCompartmentEntity) && this.getVehicle() instanceof VehiclePart part)) {
            return false;
        } else if (held.is(Items.STICK)) {
            if (!this.level().isClientSide) {
                part.setCompartmentRotation((part.getCompartmentRotation() + 90.0F) % 360.0F);
            }

            return true;
        } else if (!(held.getItem() instanceof AxeItem)) {
            return false;
        } else {
            if (!this.level().isClientSide && !this.isRemoved()) {
                this.destroy(player.damageSources().playerAttack(player));
            }

            return true;
        }
    }

    public boolean everyNthTickUnique(int n) {
        return CommonHelper.everyNthTickUnique(this.getId(), this.tickCount, n);
    }

    public boolean hurt(DamageSource damageSource, float amount) {
        if (this.level().isClientSide || this.isRemoved()) {
            return true;
        } else if (this.isInvulnerableTo(damageSource)) {
            return false;
        } else {
            this.setHurtDir(-this.getHurtDir());
            this.setHurtTime(10);
            this.setDamage(this.getDamage() + amount * 5.0F);
            this.markHurt();
            this.gameEvent(GameEvent.ENTITY_DAMAGE, damageSource.getEntity());
            boolean instantKill = damageSource.getEntity() instanceof Player && ((Player)damageSource.getEntity()).getAbilities().instabuild;
            if (!instantKill && !(this.getDamage() > 10.0F)) {
                this.onHurt(damageSource);
                return true;
            } else {
                this.ejectPassengers();
                if (!instantKill || this.hasCustomName()) {
                    this.destroy(damageSource);
                }

                this.discard();
                return true;
            }
        }
    }

    protected void destroy(DamageSource damageSource) {
        this.kill();
        if (this.level().getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) {
            ItemStack itemStack = this.getDropStack();
            if (this.hasCustomName()) {
                itemStack.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, this.getCustomName());
            }

            Containers.dropItemStack(this.level(), this.getX(), CommonHelper.maxHeightOfCollidableEntities(this), this.getZ(), itemStack);
        }
    }

    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        this.lifespan = compoundTag.getInt("Lifespan");
        this.notRidingTicks = compoundTag.getInt("notRidingTicks");
    }

    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        compoundTag.putInt("Lifespan", this.lifespan);
        compoundTag.putInt("notRidingTicks", this.notRidingTicks);
    }

    public double getBuoyancy() {
        return -0.01;
    }

    public double getMyRidingOffset() {
        return 0.125;
    }

    @Nullable
    public AbstractVehicle getTrueVehicle() {
        return this.getRootVehicle() instanceof AbstractVehicle vehicle ? vehicle : null;
    }

    public float getDamage() {
        return (Float)this.entityData.get(DATA_ID_DAMAGE);
    }

    public void setDamage(float damageTaken) {
        this.entityData.set(DATA_ID_DAMAGE, damageTaken);
    }

    public int getHurtTime() {
        return (Integer)this.entityData.get(DATA_ID_HURT);
    }

    public void setHurtTime(int hurtTime) {
        this.entityData.set(DATA_ID_HURT, hurtTime);
    }

    public int getHurtDir() {
        return (Integer)this.entityData.get(DATA_ID_HURT_DIR);
    }

    public void setHurtDir(int pHurtDirection) {
        this.entityData.set(DATA_ID_HURT_DIR, pHurtDirection);
    }

    public AbstractCompartmentEntity.RidingPose getRidingPose() {
        return AbstractCompartmentEntity.RidingPose.STANDARD;
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        return new ArrayList<>();
    }

    public void remove(RemovalReason removalReason) {
        if (!this.level().isClientSide && removalReason.shouldDestroy()) {
            this.onBreak();
        }

        super.remove(removalReason);
    }

    public boolean canRiderInteract() {
        return true;
    }

    public boolean isPickable() {
        return !this.isRemoved();
    }

    public boolean shouldFaceOtherWay() {
        return false;
    }

    public int getCompartmentBlockLight() {
        return 0;
    }

    protected abstract ItemStack getDropStack();

    @Nullable
    public abstract ItemStack getPickResult();

    protected abstract void onPlaced();

    protected abstract void onHurt(DamageSource var1);

    protected abstract void onBreak();

    public void playSound(SoundEvent soundEvent, SoundSource soundSource, float volume, float pitch) {
        if (!this.isSilent()) {
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(), soundEvent, soundSource, volume, pitch);
        }
    }

    public static enum RidingPose {
        ULTRA_COMPACT,
        COMPACT,
        STANDING,
        STANDARD;
    }
}
