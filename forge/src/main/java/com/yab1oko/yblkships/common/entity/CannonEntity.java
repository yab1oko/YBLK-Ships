package com.yab1oko.yblkships.common.entity;

import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import javax.annotation.Nullable;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;

public class CannonEntity extends Entity implements ShipHardware.FieldCharge {
    private static final EntityDataAccessor<Integer> POWDER = SynchedEntityData.defineId(CannonEntity.class, EntityDataSerializers.INT);
    public int powder() { return entityData.get(POWDER); }
    public static final byte EVENT_LIGHT = 10;
    public static final String FUSE_KEY = "Fuse";
    public static final String CANNONBALL_KEY = "Cannonball";
    public static final String DAMAGE_KEY = "Damage";
    protected static final EntityDataAccessor<Float> DATA_ID_DAMAGE = SynchedEntityData.defineId(CannonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<ItemStack> DATA_ID_CANNONBALL_ITEM = SynchedEntityData.defineId(
        CannonEntity.class, EntityDataSerializers.ITEM_STACK
    );
    private static final EntityDataAccessor<Float> DATA_ID_X_ROT = SynchedEntityData.defineId(CannonEntity.class, EntityDataSerializers.FLOAT);
    private static final ItemStack CANNONBALL = new ItemStack((ItemLike)YblkShipsItems.CANNONBALL.get());
    private static final float DAMAGE_TO_BREAK = 8.0F;
    private static final float DAMAGE_RECOVERY = 0.5F;
    protected int lerpSteps;
    protected double lerpX;
    protected double lerpY;
    protected double lerpZ;
    protected double lerpYRot;
    protected double lerpXRot;
    private int recentlyFired;
    private static final EntityDataAccessor<Float> BEARING = SynchedEntityData.defineId(CannonEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Long> READY = SynchedEntityData.defineId(CannonEntity.class, EntityDataSerializers.LONG);

    public int cooldown() {
        return (int)Mth.clamp(entityData.get(READY) - level().getGameTime(), 0L, (long)ShipHardware.COOLDOWN_TICKS);
    }
    private int fuse = -1;
    @Nullable
    private LivingEntity igniter;

    public CannonEntity(EntityType<? extends CannonEntity> entityType, Level level) {
        super(entityType, level);
        this.fuse = -1;
    }

    protected void defineSynchedData() {
        entityData.define(POWDER,0);
        entityData.define(READY,0L);
        entityData.define(BEARING,Float.NaN);
        this.entityData.define(DATA_ID_DAMAGE, 0.0F);
        this.entityData.define(DATA_ID_CANNONBALL_ITEM, ItemStack.EMPTY);
        this.entityData.define(DATA_ID_X_ROT, 0.0F);
    }

    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        this.fuse = compoundTag.getInt("Fuse");
        entityData.set(READY,compoundTag.getLong("Ready"));
        entityData.set(BEARING,getYRot());
        entityData.set(POWDER,Mth.clamp(compoundTag.getInt("Powder"),0,3));
        this.setCannonball(ItemStack.of(compoundTag.getCompound("Cannonball")));
        this.setDamage(compoundTag.getFloat("Damage"));
    }

    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        compoundTag.putInt("Fuse", this.fuse);
        compoundTag.putLong("Ready",entityData.get(READY));
        compoundTag.putInt("Powder",powder());
        compoundTag.put("Cannonball", this.getCannonball().save(new CompoundTag()));
        compoundTag.putFloat("Damage", this.getDamage());
    }

    public void tick() {
        if (this.recentlyFired > 0) {
            this.recentlyFired--;
        }

        if (this.tickCount <= 1) {
            this.fuse = -1;
        }

        if (!this.isPassenger()) {
            this.setDeltaMovement(this.getDeltaMovement().add(0.0, -0.04, 0.0));
            if (this.isInWater()) {
                this.setDeltaMovement(0.0, -0.01, 0.0);
                if (!this.onGround()) {
                    this.setYRot(this.getYRot() + 0.4F);
                    if (!level().isClientSide) entityData.set(BEARING, Float.NaN);
                }
            }

            if (!this.onGround() || this.getDeltaMovement().horizontalDistanceSqr() > 1.0E-5F || (this.tickCount + this.getId()) % 4 == 0) {
                this.checkInsideBlocks();
                this.move(MoverType.SELF, this.getDeltaMovement());
                float f1 = 0.8F;
                this.setDeltaMovement(this.getDeltaMovement().multiply(f1, 0.98, f1));
                if (this.onGround()) {
                    Vec3 vec31 = this.getDeltaMovement();
                    if (vec31.y < 0.0) {
                        this.setDeltaMovement(vec31.multiply(1.0, -0.5, 1.0));
                    }
                }
            }

            this.updateInWaterStateAndDoFluidPushing();
        }

        this.tickLerp();
        if (this.getDamage() > 0.0F) {
            this.setDamage(this.getDamage() - 0.5F);
        }

        if (this.fuse > 0) {
            this.fuse--;
            com.yab1oko.yblkships.drakkar.ShotEffects.spark(level(), position().add(0, .48, 0),
                Vec3.directionFromRotation(getXRot(), getYRot()), fuse + 1);
        } else if (this.fuse == 0) {
            this.fire();
            this.recentlyFired = 60;
        }
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack heldItem = player.getItemInHand(hand);
        InteractionResult insertResult = this.insertItem(heldItem);
        if (insertResult.consumesAction()) {
            return insertResult;
        } else if (this.isLoaded() && heldItem.is(Items.FLINT_AND_STEEL)) {
            if (this.isLit() || cooldown() > 0) {
                return InteractionResult.FAIL;
            } else {
                this.light(player);
                player.swing(hand);
                heldItem.hurtAndBreak(1, player, p -> p.broadcastBreakEvent(hand));
                return InteractionResult.SUCCESS;
            }
        } else if (heldItem.is(Items.FLINT_AND_STEEL)) {
            return InteractionResult.FAIL;
        } else if (heldItem.isEmpty() && !player.isSecondaryUseActive() && (!player.isPassenger() || player.getVehicle() == this)) {
            if (!this.level().isClientSide && player.getVehicle() != this) {
                float bearing = getYRot(), tilt = getXRot();
                if (player.startRiding(this)) {
                    player.setYRot(bearing);
                    player.setYHeadRot(bearing);
                    player.setXRot(tilt);
                }
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide);
        } else {
            return InteractionResult.PASS;
        }
    }

    public void gunCommand(Player player, int action, int delta) {
        if (player == null || this.level().isClientSide || player.getVehicle() != this || this.isLit() || !player.mayBuild()) {
            return;
        }

        if (action == ShipHardware.GUN_POWDER) {
            if (delta>0 && powder()<3) {
                if (ShipHardware.takePowder(player,1)==1) entityData.set(POWDER,powder()+1);
                else player.displayClientMessage(Component.translatable("ship.yblk_ships.gun_need_powder"),true);
            } else if (delta<0 && powder()>0) {
                entityData.set(POWDER,powder()-1);
                if (!player.getAbilities().instabuild) {
                    var back=new ItemStack(Items.GUNPOWDER);
                    if (!player.getInventory().add(back)) player.drop(back,false);
                }
            }
            return;
        }
        if (action != ShipHardware.GUN_FIRE) return;
        if (!this.isLoaded()) {
            player.displayClientMessage(Component.translatable("ship.yblk_ships.gun_need_ball"), true);
        } else {
            this.light(player);
        }
    }

    // A dismount or a teleport can rotate the rider before the passenger list updates.
    // Only explicit input from the seated player may change the saved view.
    public void aim(Player player, int elevation, int bearing) {
        if (player.getVehicle() != this || !player.mayBuild() || player.isSpectator()) return;
        setXRot(Mth.clamp(-elevation, -40, 18));
        float yaw = Mth.wrapDegrees(bearing / 100F);
        setYRot(yaw);
        entityData.set(BEARING, yaw);
    }

    public float savedYaw() {
        float yaw = entityData.get(BEARING);
        return Float.isNaN(yaw) || isInWater() ? getYRot() : yaw;
    }

    protected InteractionResult insertItem(ItemStack itemStack) {
        if (itemStack.is((Item)YblkShipsItems.CANNONBALL.get())) {
            if (this.getCannonball().isEmpty()) {
                this.setCannonball(itemStack.split(1));
                return InteractionResult.SUCCESS;
            } else {
                return InteractionResult.CONSUME;
            }
        } else {
            return InteractionResult.PASS;
        }
    }

    public void light(@Nullable LivingEntity igniter) {
        if (this.isLit() || cooldown() > 0) {
            return;
        }

        if (!this.level().isClientSide && (this.isInWater() || !this.isLoaded())) {
            return;
        }

        if (!this.isInWater()) {
            this.igniter = igniter;
            this.fuse = ShipHardware.FUSE_TICKS;
            if (!this.level().isClientSide()) {
                this.level().broadcastEntityEvent(this, (byte)10);
                if (!this.isSilent()) {
                    this.playSound(SoundEvents.TNT_PRIMED, 1.5F, this.level().getRandom().nextFloat() * 0.05F + 0.91F);
                }
            }
        }
    }

    public void fire() {
        this.fuse = -1;
        if (cooldown() > 0) return;
        if (!level().isClientSide) entityData.set(READY, level().getGameTime() + ShipHardware.COOLDOWN_TICKS);
        this.setCannonball(ItemStack.EMPTY);
        this.playSound(SoundEvents.GENERIC_EXPLODE, 1.5F, this.level().getRandom().nextFloat() * 0.05F + 0.01F);
        CannonballEntity cannonball = new CannonballEntity(this);
        entityData.set(POWDER,0);
        Vec3 direction = Vec3.directionFromRotation(this.getXRot(), this.getYRot());
        cannonball.setPos(this.position().add(0.0, 0.48, 0.0).add(direction.scale(1.05)));
        if (level().addFreshEntity(cannonball)) com.yab1oko.yblkships.drakkar.ShotEffects.flash(level(), cannonball.position(), direction);
        Vec3 movement = new Vec3(
                Mth.sin(-this.getYRot() * (float) (Math.PI / 180.0)) * 0.04,
                this.getDeltaMovement().y,
                Mth.cos(this.getYRot() * (float) (Math.PI / 180.0)) * 0.04
            )
            .multiply(-1.0, 1.0, -1.0);
        this.setDeltaMovement(this.getDeltaMovement().add(movement));
    }

    public boolean hurt(DamageSource damageSource, float amount) {
        if (this.isInvulnerableTo(damageSource)) {
            return false;
        } else if (!this.level().isClientSide && !this.isRemoved()) {
            this.setDamage(this.getDamage() + amount * 10.0F);
            this.markHurt();
            this.gameEvent(GameEvent.ENTITY_DAMAGE, damageSource.getEntity());
            boolean instantKill = damageSource.getEntity() instanceof Player player && player.getAbilities().instabuild;
            if (instantKill) {
                this.kill();
            } else if (this.getDamage() > 8.0F) {
                this.destroy(damageSource);
                this.remove(RemovalReason.KILLED);
            }

            return true;
        } else {
            return true;
        }
    }

    public boolean isInvulnerableTo(DamageSource damageSource) {
        return damageSource.is(DamageTypeTags.IS_EXPLOSION) ? true : super.isInvulnerableTo(damageSource);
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

    protected void destroy(DamageSource damageSource) {
        if (powder()>0) this.spawnAtLocation(new ItemStack(Items.GUNPOWDER,powder()));
        this.spawnAtLocation(this.getCannonball(), 1.0F);
        this.spawnAtLocation(new ItemStack(this.getDropItem()), 1.0F);
    }

    public void handleEntityEvent(byte eventID) {
        if (eventID == 10) {
            this.light(null);
        } else {
            super.handleEntityEvent(eventID);
        }
    }

    public ItemStack getCannonball() {
        return (ItemStack)this.entityData.get(DATA_ID_CANNONBALL_ITEM);
    }

    protected void setCannonball(ItemStack itemStack) {
        this.entityData.set(DATA_ID_CANNONBALL_ITEM, itemStack.copy());
    }

    public float getDamage() {
        return (Float)this.entityData.get(DATA_ID_DAMAGE);
    }

    public void setDamage(float damageTaken) {
        this.entityData.set(DATA_ID_DAMAGE, damageTaken);
    }

    public int getFuseTime() {
        return this.fuse;
    }

    public boolean recentlyFired() {
        return this.recentlyFired > 0;
    }

    public Item getDropItem() {
        return (Item)YblkShipsItems.CANNON.get();
    }

    public ItemStack getPickResult() {
        return new ItemStack(this.getDropItem());
    }

    public boolean isPickable() {
        return !this.isRemoved();
    }

    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().isEmpty() && passenger instanceof Player;
    }

    protected void positionRider(Entity passenger, MoveFunction callback) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.getYRot());
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
        Vec3 seat = this.position().add(forward.scale(-0.9)).add(right.scale(0.65));
        callback.accept(passenger, seat.x, this.getY(), seat.z);
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        Vec3 forward = Vec3.directionFromRotation(0.0F, this.getYRot());
        Vec3 right = new Vec3(-forward.z, 0.0, forward.x);
        return this.position().add(forward.scale(-1.35)).add(right.scale(0.65));
    }

    public boolean canBeCollidedWith() {
        return !this.isPassenger();
    }

    public boolean isPushable() {
        return true;
    }

    public ItemStack nextRequiredItem() {
        return CANNONBALL;
    }

    public float getXRot() {
        return (Float)this.entityData.get(DATA_ID_X_ROT);
    }

    public void setXRot(float xRot) {
        this.entityData.set(DATA_ID_X_ROT, xRot);
    }

    public boolean isLoaded() {
        return !this.getCannonball().isEmpty();
    }

    public boolean isLit() {
        return this.fuse > -1;
    }
}
