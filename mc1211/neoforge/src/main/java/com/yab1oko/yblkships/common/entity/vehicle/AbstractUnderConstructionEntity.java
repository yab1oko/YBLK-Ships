package com.yab1oko.yblkships.common.entity.vehicle;

import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveConstructionEntities;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public abstract class AbstractUnderConstructionEntity extends AbstractVehicle implements IHaveConstructionEntities {
    public AbstractUnderConstructionEntity(EntityType entityType, Level level) {
        super(entityType, level);
    }

    @Override
    public int getMaxPassengers() {
        return 1;
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        return InteractionResult.PASS;
    }

    public abstract void interactFromConstructionEntity(Player var1, InteractionHand var2);
}
