package com.yab1oko.yblkships.util;

import java.util.Optional;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;

public interface BoatMaterial extends StringRepresentable {
    default Item getDeckItem() {
        return this.getDeckBlock().getBlock().asItem();
    }

    Item getRailing();

    Item getStrippedLog();

    boolean withstandsLava();

    BlockState getDeckBlock();

    Optional<EntityType<?>> getEntityType(BoatMaterial.BoatType var1);

    public static enum BoatType {
        ROWBOAT,
        SLOOP,
        CONSTRUCTION_SLOOP;
    }
}
