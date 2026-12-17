package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment;

import com.google.common.collect.Lists;
import com.google.common.collect.UnmodifiableIterator;
import com.yab1oko.yblkships.YblkShips;
import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehicle.RowboatEntity;
import com.yab1oko.yblkships.common.entity.vehiclecapability.ICannonable;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveBlockOnlyCompartments;
import com.yab1oko.yblkships.common.entity.vehiclehelper.AbstractPassthroughHelper;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.VehiclePart;
import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.network.PacketHandler;
import com.yab1oko.yblkships.network.ServerboundCompartmentInputPacket;
import com.yab1oko.yblkships.util.YblkShipsTags;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.Entity.MoveFunction;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.DismountHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

public class EmptyCompartmentEntity extends AbstractCompartmentEntity {
    protected static final EntityDataAccessor<Boolean> DATA_ID_INPUT_LEFT = SynchedEntityData.defineId(
        EmptyCompartmentEntity.class, EntityDataSerializers.BOOLEAN
    );
    protected static final EntityDataAccessor<Boolean> DATA_ID_INPUT_RIGHT = SynchedEntityData.defineId(
        EmptyCompartmentEntity.class, EntityDataSerializers.BOOLEAN
    );
    protected static final EntityDataAccessor<Boolean> DATA_ID_INPUT_UP = SynchedEntityData.defineId(
        EmptyCompartmentEntity.class, EntityDataSerializers.BOOLEAN
    );
    protected static final EntityDataAccessor<Boolean> DATA_ID_INPUT_DOWN = SynchedEntityData.defineId(
        EmptyCompartmentEntity.class, EntityDataSerializers.BOOLEAN
    );
    protected boolean canAddNonPlayers = true;
    protected boolean canAddOnlyBlocks = false;
    protected boolean canAddCannons = false;

    public EmptyCompartmentEntity(CompartmentType<? extends EmptyCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_ID_INPUT_LEFT, false);
        builder.define(DATA_ID_INPUT_RIGHT, false);
        builder.define(DATA_ID_INPUT_UP, false);
        builder.define(DATA_ID_INPUT_DOWN, false);
    }

    public boolean canAddNonPlayers() {
        return this.canAddNonPlayers;
    }

    public boolean canAddOnlyBLocks() {
        return this.canAddOnlyBlocks;
    }

    public boolean canAddCannons() {
        return this.canAddCannons;
    }

    protected void addPassenger(Entity pPassenger) {
        super.addPassenger(pPassenger);
        if (this.isPassenger()) {
            this.setYRot(this.getVehicle().getYRot());
        }
    }

    protected boolean canAddPassenger(Entity passenger) {
        return passenger instanceof Player && this.getRootVehicle() instanceof AbstractVehicle ship && RaiderShips.isRaid(ship)
            ? false
            : this.getPassengers().isEmpty() && !this.isRemoved();
    }

    protected void positionRider(Entity passenger, MoveFunction moveFunction) {
        super.positionRider(passenger, moveFunction);
        float localX = 0.0F;
        float localZ = 0.0F;
        float localY = (float)((this.isRemoved() ? 0.01 : this.getPassengersRidingOffset()) + passenger.getVehicleAttachmentPoint(this).y * -1.0);
        if (passenger instanceof Player) {
            localY = 0.0F;
            if (this.getTrueVehicle() instanceof RowboatEntity rowboatEntity) {
                localY = 0.25F;
                if (rowboatEntity.getPilotVehiclePartAsEntity() != this.ridingThisPart) {
                    localX = -0.25F;
                }
            }
        }

        if (passenger.getBbHeight() <= 0.7) {
            localY -= 0.2F;
        }

        if (passenger instanceof CannonEntity) {
            localY += 0.15F;
        }

        if (passenger.getBbWidth() > 0.9F) {
            localX += 0.2F;
            if (this.getTrueVehicle() instanceof RowboatEntity) {
                localX -= 0.6F;
            }
        }

        double eyepos = passenger.getEyePosition().get(Axis.Y);
        double thisY = this.getY() + 1.1F;
        if (eyepos < thisY) {
            localY += (float)Math.abs(eyepos - thisY);
        }

        Vec3 vec3 = this.positionPassengerLocally(localX, localY - 0.57F, localZ);
        moveFunction.accept(passenger, this.getX() + vec3.x, this.getY() - 0.57 + localY, this.getZ() + vec3.z);
        if (passenger instanceof LivingEntity livingEntity) {
            livingEntity.setYBodyRot(this.getYRot());
            livingEntity.setYHeadRot(livingEntity.getYHeadRot() + this.getYRot());
            this.clampRotation(livingEntity);
        } else if (passenger instanceof CannonEntity cannon) {
            cannon.setYRot(this.getYRot() - 180.0F);
            if (cannon.getXRot() > 5.0F) {
                cannon.setXRot(5.0F);
            }
        }

        if (passenger instanceof ArmorStand armorStand) {
            armorStand.setYBodyRot(this.getYRot());
            armorStand.setYRot(this.getYRot());
            armorStand.setNoBasePlate(true);
        }
    }

    public double getPassengersRidingOffset() {
        return 0.44999999999999996;
    }

    protected Vec3 positionPassengerLocally(float localX, float localY, float localZ) {
        return new Vec3(localX, localY, localZ).yRot(-this.getYRot() * (float) (Math.PI / 180.0) - (float) (Math.PI / 2));
    }

    private void refreshSlotContext() {
        if (this.getVehicle() instanceof VehiclePart part && part.getVehicle() instanceof AbstractVehicle vehicle) {
            this.ridingThisPart = part;
            this.vehiclePassengerIndex = part.slot();
            this.canAddNonPlayers = vehicle.pilotCompartmentAcceptsNonPlayers() || vehicle.getPilotVehiclePartAsEntity() != part;
            this.canAddOnlyBlocks = vehicle instanceof IHaveBlockOnlyCompartments blocks
                && Arrays.stream(blocks.getCanAddOnlyBlocksIndices()).anyMatch(i -> i == part.slot());
            this.canAddCannons = vehicle instanceof ICannonable guns && Arrays.stream(guns.getCanAddCannonsIndices()).anyMatch(i -> i == part.slot());
        }
    }

    @Override
    public void tick() {
        if (this.tickCount < 10) {
            this.refreshSlotContext();
        }

        if (this.everyNthTickUnique(5)) {
            if (this.isVehicle()
                && !this.level().isClientSide()
                && this.getFirstPassenger() != null
                && this.getTrueVehicle() != null
                && this.getFirstPassenger().getBbWidth() > this.getTrueVehicle().getPassengerSizeLimit()) {
                this.ejectPassengers();
            }

            List<Entity> list = this.level().getEntities(this, this.getBoundingBox().inflate(0.2, -0.01, 0.2), EntitySelector.pushableBy(this));
            if (!list.isEmpty() && this.canAddNonPlayers() && !this.canAddOnlyBLocks() && !this.level().isClientSide() && this.getTrueVehicle() != null) {
                for (Entity entity : list) {
                    if (!entity.hasPassenger(this)) {
                        float maxSize = 0.6F;
                        maxSize = this.getTrueVehicle().getPassengerSizeLimit();
                        if (this.getPassengers().size() == 0
                            && !entity.isPassenger()
                            && entity.getBbWidth() <= maxSize
                            && entity instanceof LivingEntity
                            && !(entity instanceof WaterAnimal)
                            && !(entity instanceof Player)) {
                            entity.startRiding(this);
                        }
                    }
                }
            }
        }

        if (!(this.getFirstPassenger() instanceof Player)) {
            this.setInputLeft(false);
            this.setInputRight(false);
            this.setInputUp(false);
            this.setInputDown(false);
        }

        super.tick();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag pCompound) {
        pCompound.getBoolean("inputLeft");
        pCompound.getBoolean("inputRight");
        pCompound.getBoolean("inputUp");
        pCompound.getBoolean("inputDown");
        super.readAdditionalSaveData(pCompound);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag pCompound) {
        pCompound.putBoolean("inputLeft", this.getInputLeft());
        pCompound.putBoolean("inputRight", this.getInputRight());
        pCompound.putBoolean("inputUp", this.getInputUp());
        pCompound.putBoolean("inputDown", this.getInputDown());
        super.addAdditionalSaveData(pCompound);
    }

    protected void clampRotation(Entity entity) {
        entity.setYBodyRot(this.getYRot());
        float f = Mth.wrapDegrees(entity.getYRot() - this.getYRot());
        float f1 = Mth.clamp(f, -105.0F, 105.0F);
        entity.yRotO += f1 - f;
        entity.setYRot(entity.getYRot() + f1 - f);
        entity.setYHeadRot(entity.getYRot());
    }

    public void setInput(boolean inputLeft, boolean inputRight, boolean inputUp, boolean inputDown) {
        if (this.getFirstPassenger() instanceof Player) {
            boolean shouldUpdateServer = false;
            if (this.getInputLeft() != inputLeft) {
                this.setInputLeft(inputLeft);
                shouldUpdateServer = true;
            }

            if (this.getInputRight() != inputRight) {
                this.setInputRight(inputRight);
                shouldUpdateServer = true;
            }

            if (this.getInputUp() != inputUp) {
                this.setInputUp(inputUp);
                shouldUpdateServer = true;
            }

            if (this.getInputDown() != inputDown) {
                this.setInputDown(inputDown);
                shouldUpdateServer = true;
            }

            if (this.level().isClientSide() && shouldUpdateServer) {
                PacketHandler.send(
                    PacketHandler.Server.INSTANCE, new ServerboundCompartmentInputPacket(inputLeft, inputRight, inputUp, inputDown, this.getId())
                );
            }
        } else {
            this.setInputLeft(false);
            this.setInputRight(false);
            this.setInputUp(false);
            this.setInputDown(false);
            if (this.level().isClientSide()) {
                PacketHandler.send(PacketHandler.Server.INSTANCE, new ServerboundCompartmentInputPacket(false, false, false, false, this.getId()));
            }
        }
    }

    public boolean getInputLeft() {
        return (Boolean)this.entityData.get(DATA_ID_INPUT_LEFT);
    }

    public boolean getInputRight() {
        return (Boolean)this.entityData.get(DATA_ID_INPUT_RIGHT);
    }

    public boolean getInputUp() {
        return (Boolean)this.entityData.get(DATA_ID_INPUT_UP);
    }

    public boolean getInputDown() {
        return (Boolean)this.entityData.get(DATA_ID_INPUT_DOWN);
    }

    public void setInputLeft(boolean input) {
        this.entityData.set(DATA_ID_INPUT_LEFT, input);
    }

    public void setInputRight(boolean input) {
        this.entityData.set(DATA_ID_INPUT_RIGHT, input);
    }

    public void setInputUp(boolean input) {
        this.entityData.set(DATA_ID_INPUT_UP, input);
    }

    public void setInputDown(boolean input) {
        this.entityData.set(DATA_ID_INPUT_DOWN, input);
    }

    public void onPassengerTurned(Entity entity) {
        this.clampRotation(entity);
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        this.refreshSlotContext();
        ItemStack heldStack = player.getItemInHand(hand);
        if (heldStack.is(Items.NAME_TAG) && this.getTrueVehicle() != null) {
            return this.getTrueVehicle().interact(player, hand);
        } else if (heldStack.is((Item)YblkShipsItems.OAR.get())
            && this.getTrueVehicle() instanceof RowboatEntity rowboat
            && !rowboat.getOars().equals(RowboatEntity.Oars.TWO)) {
            return rowboat.interact(player, hand);
        } else if (this.canAddNonPlayers()
            && !this.canAddOnlyBLocks()
            && heldStack.is((Item)YblkShipsItems.CANNON.get())
            && this.getRootVehicle() instanceof ICannonable
            && this.getVehicle() instanceof VehiclePart part
            && this.canAddCannons) {
            CannonEntity cannon = (CannonEntity)((EntityType)YblkShipsEntities.CANNON_ENTITY.get()).create(this.level());

            assert cannon != null;

            cannon.moveTo(this.position());
            cannon.setYRot(this.getYRot() - 180.0F);
            if (!this.level().isClientSide()) {
                this.level().addFreshEntity(cannon);
                if (!cannon.startRiding(this)) {
                    YblkShips.LOGGER.error("New Cannon: {} unable to ride Compartment: {}", cannon, this);
                }
            }

            player.awardStat(Stats.ITEM_USED.get((Item)YblkShipsItems.CANNON.get()));
            if (!player.getAbilities().instabuild) {
                heldStack.shrink(1);
            }

            return InteractionResult.SUCCESS;
        } else if (this.canAddNonPlayers() && !this.canAddOnlyBLocks() && heldStack.is(Items.ARMOR_STAND)) {
            ArmorStand armorStand = (ArmorStand)EntityType.ARMOR_STAND.create(this.level());

            assert armorStand != null;

            armorStand.moveTo(this.position());
            armorStand.setYRot(this.getYRot() - 180.0F);
            armorStand.setYBodyRot(this.getYRot() - 180.0F);
            armorStand.setYHeadRot(this.getYRot() - 180.0F);
            if (!this.level().isClientSide()) {
                this.level().addFreshEntity(armorStand);
                if (!armorStand.startRiding(this)) {
                    YblkShips.LOGGER.error("New Armor Stand: {} unable to ride Compartment: {}", armorStand, this);
                }
            }

            player.awardStat(Stats.ITEM_USED.get(Items.ARMOR_STAND));
            if (!player.getAbilities().instabuild) {
                heldStack.shrink(1);
            }


            return InteractionResult.SUCCESS;
        } else if (player.isSecondaryUseActive()) {
            if (!this.getPassengers().isEmpty() && !(this.getFirstPassenger() instanceof Player)) {
                this.ejectPassengers();
                return InteractionResult.SUCCESS;
            } else {
                return InteractionResult.PASS;
            }
        } else if (this.ridingThisPart == null) {
            return InteractionResult.FAIL;
        } else {
            Optional<CompartmentType<?>> compartmentType = CompartmentType.fromStack(heldStack);
            if (compartmentType.isPresent()) {
                if (this.getRootVehicle() instanceof AbstractVehicle vehicle
                    && !vehicle.pilotCompartmentAcceptsNonPlayers()
                    && vehicle.getPilotCompartment() == this) {
                    return InteractionResult.FAIL;
                } else {
                    AbstractCompartmentEntity compartmentEntity = compartmentType.get().create(this.level(), heldStack.copy());
                    if (null == compartmentEntity) {
                        if (this.canAddOnlyBLocks()) {
                            return InteractionResult.FAIL;
                        } else {
                            return !this.level().isClientSide && !player.startRiding(this) ? InteractionResult.PASS : InteractionResult.SUCCESS;
                        }
                    } else {
                        heldStack.shrink(1);
                        if (!this.level().isClientSide && this.getRootVehicle() instanceof AbstractVehicle ship) {
                            this.ridingThisPart.setCompartmentRotation(180 + 90 * Math.round((player.getYRot() - ship.getYRot()) / 90.0F));
                        }

                        this.swapCompartments(compartmentEntity);
                        compartmentEntity.onPlaced();
                        this.gameEvent(GameEvent.EQUIP);
                        return InteractionResult.sidedSuccess(this.level().isClientSide);
                    }
                }
            } else if (this.canAddOnlyBLocks()) {
                return InteractionResult.FAIL;
            } else {
                return !this.level().isClientSide && !player.startRiding(this) ? InteractionResult.PASS : InteractionResult.SUCCESS;
            }
        }
    }

    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) {
        if (this.getTrueVehicle() == null) {
            return super.getDismountLocationForPassenger(passenger);
        } else if (this.getTrueVehicle().getDeltaMovement().length() > 0.01) {
            return this.getTrueVehicle().getDismountLocationForPassenger(passenger);
        } else {
            double y = this.getTrueVehicle().getDismountLocationForPassenger(passenger).y();
            Vec3 escapeVector = getCollisionHorizontalEscapeVector(this.getBbWidth() * Mth.SQRT_OF_TWO, passenger.getBbWidth(), passenger.getYRot());
            double escapeX = this.getX() + escapeVector.x;
            double escapeZ = this.getZ() + escapeVector.z;
            BlockPos escapePos = BlockPos.containing(escapeX, this.getBoundingBox().maxY, escapeZ);
            BlockPos escapePosBelow = escapePos.below();
            if (this.level().isWaterAt(escapePosBelow)) {
                return super.getDismountLocationForPassenger(passenger);
            } else {
                List<Vec3> dismountOffsets = Lists.newArrayList();
                double floorHeight = this.level().getBlockFloorHeight(escapePos);
                if (DismountHelper.isBlockFloorValid(floorHeight)) {
                    dismountOffsets.add(new Vec3(escapeX, escapePos.getY() + floorHeight, escapeZ));
                }

                floorHeight = this.level().getBlockFloorHeight(escapePosBelow);
                if (DismountHelper.isBlockFloorValid(floorHeight)) {
                    dismountOffsets.add(new Vec3(escapeX, escapePosBelow.getY() + floorHeight, escapeZ));
                }

                UnmodifiableIterator var17 = passenger.getDismountPoses().iterator();

                while (var17.hasNext()) {
                    Pose dismountPose = (Pose)var17.next();

                    for (Vec3 output : dismountOffsets) {
                        if (DismountHelper.canDismountTo(this.level(), output, passenger, dismountPose)) {
                            passenger.setPose(dismountPose);
                            return new Vec3(output.x, y, output.z);
                        }
                    }
                }

                return super.getDismountLocationForPassenger(passenger);
            }
        }
    }

    @Override
    public AbstractCompartmentEntity.RidingPose getRidingPose() {
        return this.getTrueVehicle() != null && this.vehiclePassengerIndex != -1
            ? this.getTrueVehicle().getRidingPoses()[this.vehiclePassengerIndex]
            : AbstractCompartmentEntity.RidingPose.STANDARD;
    }

    @Override
    public boolean hurt(DamageSource damageSource, float amount) {
        return AbstractPassthroughHelper.hurt(this, damageSource, amount);
    }

    @Nullable
    public LivingEntity getControllingPassenger() {
        return this.getFirstPassenger() instanceof LivingEntity livingentity ? livingentity : null;
    }

    @Override
    protected void onPlaced() {
    }

    @Override
    protected void onHurt(DamageSource damageSource) {
    }

    @Override
    protected void onBreak() {
    }

    @Override
    public ItemStack getDropStack() {
        return ItemStack.EMPTY;
    }

    @Nullable
    @Override
    public ItemStack getPickResult() {
        return null;
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        ArrayList<IngameOverlays.IconState> states = new ArrayList<>();
        ItemStack handItem = player.getItemInHand(player.getUsedItemHand());
        if (this.getTrueVehicle() != null && !this.isVehicle()) {
            if (this.getTrueVehicle().getPilotCompartment() != null && this.getTrueVehicle().getPilotCompartment().is(this)) {
                states.add(IngameOverlays.IconState.HELM);
                if (this.getTrueVehicle().pilotCompartmentAcceptsNonPlayers() && handItem.is(YblkShipsTags.Items.CAN_PLACE_IN_COMPARTMENTS)) {
                    states.add(IngameOverlays.IconState.BLOCK);
                }

                return states;
            }

            if (handItem.is(YblkShipsTags.Items.CAN_PLACE_IN_COMPARTMENTS) || handItem.is((Item)YblkShipsItems.CANNON.get()) || this.canAddOnlyBLocks()) {
                states.add(IngameOverlays.IconState.BLOCK);
                return states;
            }

            states.add(IngameOverlays.IconState.SEAT);
        }

        return states;
    }
}
