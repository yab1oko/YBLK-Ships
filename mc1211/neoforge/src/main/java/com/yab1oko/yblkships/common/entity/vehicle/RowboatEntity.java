package com.yab1oko.yblkships.common.entity.vehicle;

import com.yab1oko.yblkships.commands.ShipNames;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IBoatNoAnchor;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveBlockOnlyCompartments;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveCleats;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IPaintable;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.network.YblkShipsEntityDataSerializers;
import com.yab1oko.yblkships.physics.HullGrowth;
import com.yab1oko.yblkships.physics.RowingSeat;
import com.yab1oko.yblkships.util.BoatMaterial;
import java.util.Optional;
import java.util.function.IntFunction;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.ByIdMap.OutOfBoundsStrategy;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class RowboatEntity
    extends AbstractYblkBoatEntity
    implements HullGrowth.Owner,
    RowingSeat,
    IPaintable,
    IHaveBlockOnlyCompartments,
    IHaveCleats,
    IBoatNoAnchor {
    private static final EntityDataAccessor<Integer> GROWTH = SynchedEntityData.defineId(RowboatEntity.class, EntityDataSerializers.INT);
    private final HullGrowth growth = new HullGrowth(this, GROWTH);
    private static final EntityDataAccessor<Byte> DATA_ID_OARS = SynchedEntityData.defineId(RowboatEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Optional<DyeColor>> DATA_ID_PAINT_COLOR = SynchedEntityData.defineId(
        RowboatEntity.class, (EntityDataSerializer)YblkShipsEntityDataSerializers.OPTIONAL_DYE_COLOR.get()
    );
    public final int PASSENGER_NUMBER = 6;
    public final int[] CLEATS = new int[]{5};
    public final int[][] COMPARTMENT_ROTATIONS = new int[][]{{0, 180}};
    public final int[] CAN_ADD_ONLY_BLOCKS = new int[]{2, 1};
    public final int[] COMPARTMENTS = new int[]{0, 1, 2, 3, 4};
    protected final float PASSENGER_SIZE_LIMIT = 1.4F;
    protected final float DAMAGE_THRESHOLD = 128.0F;
    protected final float DAMAGE_RECOVERY = 5.333F;

    @Override
    public void tick() {
        super.tick();
        this.growth.tick();
    }

    @Override
    public HullGrowth growth() {
        return this.growth;
    }

    public RowboatEntity(EntityType<? extends RowboatEntity> entityType, Level level, BoatMaterial boatMaterial) {
        super(entityType, level, boatMaterial);
        this.initializeEmptySlots(this.COMPARTMENTS);
    }

    @Override
    public float getPassengerSizeLimit() {
        return 1.4F;
    }

    @Override
    protected void tickWindInput() {
        if (this.windShouldAffect()) {
            super.tickWindInput();
        }
    }

    @Override
    public int getMaxPassengers() {
        return 6;
    }

    @Override
    public int[] getCleatIndices() {
        return this.CLEATS;
    }

    @Override
    public int[] getColliderIndices() {
        return new int[0];
    }

    @Override
    public int[] getCompartmentIndices() {
        return this.COMPARTMENTS;
    }

    @Override
    public int[] getCanAddOnlyBlocksIndices() {
        return this.CAN_ADD_ONLY_BLOCKS;
    }

    @Override
    public float getCleatMovementMultiplier() {
        return 10.0F;
    }

    @Override
    public AbstractCompartmentEntity.RidingPose[] getRidingPoses() {
        if (this.ridingPoses.length == 0) {
            AbstractCompartmentEntity.RidingPose[] poses = new AbstractCompartmentEntity.RidingPose[this.getMaxPassengers()];

            for (int i = 1; i < this.getMaxPassengers(); i++) {
                poses[i] = AbstractCompartmentEntity.RidingPose.COMPACT;
            }

            poses[0] = AbstractCompartmentEntity.RidingPose.STANDARD;
            this.ridingPoses = poses;
        }

        return this.ridingPoses;
    }

    @Override
    protected Vec3 positionRiderByIndex(int index) {
        float localX = 0.0F;
        float localZ = 0.0F;
        float localY = (float)(this.isRemoved() ? 0.01F : this.getPassengersRidingOffset());
        switch (index) {
            case 0:
                localX = 1.1F;
                localZ = 0.0F;
                localY += 0.2F;
                break;
            case 1:
                localX = -0.95F;
                localZ = 0.375F;
                localY += 0.1F;
                break;
            case 2:
                localX = -0.95F;
                localZ = -0.375F;
                localY += 0.1F;
                break;
            case 3:
                localX = -0.1F;
                localZ = 0.375F;
                localY += 0.1F;
                break;
            case 4:
                localX = -0.1F;
                localZ = -0.375F;
                localY += 0.1F;
                break;
            case 5:
                localX = 1.72F;
                localZ = 0.0F;
                localY += 0.937F;
        }

        return new Vec3(localX, localY, localZ);
    }

    @Override
    public float getDamageThreshold() {
        return 128.0F;
    }

    @Override
    public float getDamageRecovery() {
        return 5.333F;
    }

    @Override
    public void remove(RemovalReason removalReason) {
        if (!this.level().isClientSide && removalReason.shouldDestroy()) {
            this.playSound(SoundEvents.WOOD_BREAK, 1.0F, this.level().getRandom().nextFloat() * 0.1F + 0.9F);
        }

        super.remove(removalReason);
    }

    @Override
    protected float getPaddleMultiplier() {
        float paddleMultiplier = 1.0F;
        if (this.getOars() != RowboatEntity.Oars.ZERO) {
            paddleMultiplier = 1.6F;
        }

        return paddleMultiplier;
    }

    @Override
    protected float getTurnSpeed() {
        return 0.7F;
    }

    @Override
    protected float getMomentumSubtractor() {
        return 0.005F;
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
    public Item getDropItem() {
        return this.boatMaterial.getDeckItem();
    }

    @Override
    protected void dropCustomDestructionLoot(DamageSource damageSource) {
        super.dropCustomDestructionLoot(damageSource);
        switch (this.getOars()) {
            case TWO:
                this.spawnAtLocation((ItemLike)YblkShipsItems.OAR.get());
            case ONE:
                this.spawnAtLocation((ItemLike)YblkShipsItems.OAR.get());
            case ZERO:
        }
    }

    @Nullable
    @Override
    public Entity getPilotVehiclePartAsEntity() {
        return this.partAt(0);
    }

    @Override
    public boolean isRower(Entity rider) {
        return rider == this.getControllingPassenger();
    }

    @Override
    public float strokePhase(int side, float partialTick) {
        if (this.getOars() != RowboatEntity.Oars.ZERO && (this.getOars() != RowboatEntity.Oars.ONE || side != 0) && this.getPaddleState(side)) {
            EmptyCompartmentEntity pilot = this.getPilotCompartment();
            float phase = this.getRowingTime(side, partialTick);
            return pilot != null && pilot.getInputDown() && !pilot.getInputUp() ? -phase : phase;
        } else {
            return Float.NaN;
        }
    }

    public RowboatEntity.Oars getOars() {
        return RowboatEntity.Oars.byId((Byte)this.entityData.get(DATA_ID_OARS));
    }

    public void setOars(RowboatEntity.Oars oars) {
        this.entityData.set(DATA_ID_OARS, (byte)oars.ordinal());
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        InteractionResult cleaning = this.growth.shear(player, hand);
        if (cleaning.consumesAction()) {
            return cleaning;
        } else if (this.isFunctional() && player.getItemInHand(hand).is(Items.NAME_TAG)) {
            return ShipNames.apply(this, player, hand);
        } else {
            ItemStack heldItem = player.getItemInHand(hand);
            InteractionResult result = this.interactPaint(player, hand);
            if (result != null) {
                return result;
            } else if (heldItem.is((Item)YblkShipsItems.OAR.get()) && this.getOars() != RowboatEntity.Oars.TWO) {
                this.addOar();
                heldItem.split(1);
                return InteractionResult.SUCCESS;
            } else {
                return super.interact(player, hand);
            }
        }
    }

    public void addOar() {
        switch (this.getOars()) {
            case ZERO:
                this.setOars(RowboatEntity.Oars.ONE);
            case TWO:
            default:
                break;
            case ONE:
                this.setOars(RowboatEntity.Oars.TWO);
        }
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GROWTH, 0);
        builder.define(DATA_ID_OARS, (byte)RowboatEntity.Oars.ZERO.getId());
        builder.define(DATA_ID_PAINT_COLOR, Optional.empty());
    }

    @Override
    protected double windDriftMultiplier() {
        return 0.5;
    }

    @Override
    public Optional<DyeColor> getPaintColor() {
        return (Optional<DyeColor>)this.entityData.get(DATA_ID_PAINT_COLOR);
    }

    @Override
    public void setPaintColor(DyeColor paintColor) {
        this.entityData.set(DATA_ID_PAINT_COLOR, Optional.of(paintColor));
    }

    @Override
    public void clearPaint() {
        this.entityData.set(DATA_ID_PAINT_COLOR, Optional.empty());
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        this.growth.load(compoundTag);
        super.readAdditionalSaveData(compoundTag);
        this.setOars(RowboatEntity.Oars.byId(compoundTag.getByte("oars")));
        if (compoundTag.contains("paint", 1)) {
            this.setPaintColor(DyeColor.byId(compoundTag.getByte("paint")));
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        this.growth.save(compoundTag);
        super.addAdditionalSaveData(compoundTag);
        compoundTag.putByte("oars", (byte)this.getOars().getId());
        this.getPaintColor().ifPresent(dyeColor -> compoundTag.putByte("paint", (byte)dyeColor.getId()));
    }

    public float getStepHeight() {
        return 0.0F;
    }

    public static enum Oars {
        ZERO(0),
        ONE(1),
        TWO(2);

        private static final IntFunction<RowboatEntity.Oars> BY_ID = ByIdMap.continuous(RowboatEntity.Oars::getId, values(), OutOfBoundsStrategy.ZERO);
        private final int id;

        private Oars(int id) {
            this.id = id;
        }

        public static RowboatEntity.Oars byId(int id) {
            return BY_ID.apply(id);
        }

        public int getId() {
            return this.id;
        }
    }
}
