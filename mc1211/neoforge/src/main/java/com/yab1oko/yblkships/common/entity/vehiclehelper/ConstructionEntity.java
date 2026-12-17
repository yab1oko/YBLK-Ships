package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractUnderConstructionEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public class ConstructionEntity extends AbstractPassthroughHelper {
    public ConstructionEntity(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
    }

    public float getSpin(float pPartialTicks) {
        return (this.tickCount + pPartialTicks) / 20.0F;
    }

    protected void readAdditionalSaveData(CompoundTag pCompound) {
    }

    protected void addAdditionalSaveData(CompoundTag pCompound) {
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.getRootVehicle() instanceof AbstractUnderConstructionEntity constructionEntity) {
            constructionEntity.interactFromConstructionEntity(player, hand);
            return InteractionResult.SUCCESS;
        } else {
            return InteractionResult.FAIL;
        }
    }
}
