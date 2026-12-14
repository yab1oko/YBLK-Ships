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
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public class StonecutterCompartmentEntity extends SimpleBlockMenuCompartmentEntity {
    private static final Component CONTAINER_TITLE = Component.translatable("container.stonecutter");

    public StonecutterCompartmentEntity(CompartmentType<? extends StonecutterCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    public StonecutterCompartmentEntity(CompartmentType<? extends StonecutterCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, itemStack);
    }

    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new StonecutterMenu(id, playerInventory, CommonHelper.createEntityContainerLevelAccess(this)) {
            public boolean stillValid(Player player) {
                return CommonHelper.stillValidEntity(StonecutterCompartmentEntity.this, player);
            }
        };
    }

    @Override
    protected Stat<ResourceLocation> getInteractionStat() {
        return Stats.CUSTOM.get(Stats.INTERACT_WITH_STONECUTTER);
    }

    @Override
    protected Component getContainerTitle() {
        return CONTAINER_TITLE;
    }
}
