package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.stats.Stat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuConstructor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

public abstract class SimpleBlockMenuCompartmentEntity extends BlockCompartmentEntity implements SimpleBlockMenuCompartment, MenuConstructor {
    public SimpleBlockMenuCompartmentEntity(CompartmentType<? extends SimpleBlockMenuCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    public SimpleBlockMenuCompartmentEntity(CompartmentType<? extends SimpleBlockMenuCompartmentEntity> entityType, Level level, ItemStack itemStack) {
        super(entityType, level, itemStack);
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (player.level().isClientSide) {
            return InteractionResult.SUCCESS;
        } else {
            player.openMenu(this.getMenuProvider());
            Stat<ResourceLocation> interactionStat = this.getInteractionStat();
            if (interactionStat != null) {
                player.awardStat(interactionStat);
            }

            return InteractionResult.CONSUME;
        }
    }

    @Override
    public final MenuProvider getMenuProvider() {
        return new SimpleMenuProvider(this, this.getContainerTitle());
    }

    @Nullable
    protected abstract Stat<ResourceLocation> getInteractionStat();

    protected abstract Component getContainerTitle();

    @Nullable
    public abstract AbstractContainerMenu createMenu(int var1, Inventory var2, Player var3);
}
