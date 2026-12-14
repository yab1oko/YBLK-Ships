package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.crafting;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.SimpleBlockMenuCompartmentEntity;
import com.yab1oko.yblkships.util.CommonHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stat;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class CartographyTableCompartmentEntity extends SimpleBlockMenuCompartmentEntity {
    private static final Component CONTAINER_TITLE = Component.translatable("container.cartography_table");

    public CartographyTableCompartmentEntity(CompartmentType<? extends CartographyTableCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    public CartographyTableCompartmentEntity(CompartmentType<? extends CartographyTableCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, itemStack);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new CartographyTableMenu(id, playerInventory, CommonHelper.createEntityContainerLevelAccess(this)) {
            public boolean stillValid(Player player) {
                return CommonHelper.stillValidEntity(CartographyTableCompartmentEntity.this, player);
            }
        };
    }

    @Override
    protected Stat<ResourceLocation> getInteractionStat() {
        return Stats.CUSTOM.get(Stats.INTERACT_WITH_CARTOGRAPHY_TABLE);
    }

    @Override
    protected Component getContainerTitle() {
        return CONTAINER_TITLE;
    }
}
