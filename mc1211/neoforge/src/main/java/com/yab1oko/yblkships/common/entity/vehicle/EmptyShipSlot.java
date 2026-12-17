package com.yab1oko.yblkships.common.entity.vehicle;

import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.common.entity.IHaveIcons;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveBlockOnlyCompartments;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveCleats;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveMasts;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveSailSwitches;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import java.util.ArrayList;
import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.entity.PartEntity;

final class EmptyShipSlot extends PartEntity<AbstractVehicle> implements IHaveIcons {
    private final int slot;
    private final boolean hullContact;
    private final boolean mast;

    EmptyShipSlot(AbstractVehicle ship, int slot, boolean hullContact) {
        super(ship);
        this.slot = slot;
        this.hullContact = hullContact;
        this.mast = ship instanceof IHaveMasts masts && Arrays.stream(masts.getMastIndices()).anyMatch(i -> i == slot);
        this.refreshDimensions();
    }

    void checkMastContact() {
        if (this.mast
            && !this.level().isClientSide
            && this.isPickable()
            && ((AbstractVehicle)this.getParent()).tickCount % 5 == 0
            && !this.level().getEntitiesOfClass(ServerPlayer.class, this.getBoundingBox().inflate(0.15)).isEmpty()) {
            ((AbstractVehicle)this.getParent()).openSlot(this.slot);
        }
    }

    public boolean canBeCollidedWith() {
        return this.hullContact && this.isPickable();
    }

    int slot() {
        return this.slot;
    }

    public boolean isPickable() {
        return ((AbstractVehicle)this.getParent()).isAlive() && ((AbstractVehicle)this.getParent()).partAt(this.slot) == null;
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        ArrayList<IngameOverlays.IconState> states = new ArrayList<>();
        AbstractVehicle ship = (AbstractVehicle)this.getParent();
        if (this.isPickable() && ship.isFunctional()) {
            if (ship instanceof IHaveSailSwitches sails && Arrays.stream(sails.getSailSwitchIndices()).anyMatch(index -> index == this.slot)) {
                states.add(IngameOverlays.IconState.SAIL_ARROW_UP);
                return states;
            } else if (ship instanceof IHaveCleats cleats && Arrays.stream(cleats.getCleatIndices()).anyMatch(index -> index == this.slot)) {
                states.add(IngameOverlays.IconState.LEAD);
                return states;
            } else if (!ship.holdModels().contains(Integer.toString(this.slot))
                && !Arrays.stream(ship.getCompartmentIndices()).noneMatch(index -> index == this.slot)) {
                ItemStack held = player.getMainHandItem();
                boolean blocksOnly = ship instanceof IHaveBlockOnlyCompartments bays
                    && Arrays.stream(bays.getCanAddOnlyBlocksIndices()).anyMatch(index -> index == this.slot);
                if (this.slot == 0) {
                    states.add(IngameOverlays.IconState.HELM);
                } else if (!blocksOnly && !CargoHold.accepts(held) && !CompartmentType.fromStack(held).isPresent()) {
                    states.add(IngameOverlays.IconState.SEAT);
                } else {
                    states.add(IngameOverlays.IconState.BLOCK);
                }

                return states;
            } else {
                return states;
            }
        } else {
            return states;
        }
    }

    public boolean shouldBeSaved() {
        return false;
    }

    public EntityDimensions getDimensions(Pose pose) {
        if (this.hullContact && this.getParent() != null) {
            float[] dimensions = ((AbstractVehicle)this.getParent()).getDefaultColliderDimensions();
            return EntityDimensions.fixed(dimensions[0], dimensions[1]);
        } else {
            return this.mast ? EntityDimensions.fixed(0.3F, 8.79375F) : EntityDimensions.fixed(0.8F, 0.75F);
        }
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.isPickable() || !((AbstractVehicle)this.getParent()).isFunctional() || player.distanceToSqr(this) > 36.0) {
            return InteractionResult.PASS;
        } else if (player.getItemInHand(hand).is(Items.NAME_TAG)) {
            return ((AbstractVehicle)this.getParent()).interact(player, hand);
        } else if (this.hullContact) {
            return ((AbstractVehicle)this.getParent()).interact(player, hand);
        } else if (this.level().isClientSide) {
            return InteractionResult.SUCCESS;
        } else if (((AbstractVehicle)this.getParent()).useHold(this.slot, player, hand)) {
            return InteractionResult.CONSUME;
        } else {
            Entity helper = ((AbstractVehicle)this.getParent()).openSlot(this.slot);
            return helper == null ? InteractionResult.PASS : helper.interact(player, hand);
        }
    }

    public boolean hurt(DamageSource source, float amount) {
        return source.getEntity() instanceof Player && !source.is(DamageTypeTags.IS_EXPLOSION) && ((AbstractVehicle)this.getParent()).hurt(source, amount);
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
    }

    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
