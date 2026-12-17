package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;

public class SmokerCompartmentEntity extends AbstractFurnaceCompartmentEntity {
    public SmokerCompartmentEntity(CompartmentType<? extends SmokerCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level, RecipeType.SMOKING);
    }

    public SmokerCompartmentEntity(CompartmentType<? extends SmokerCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, RecipeType.SMOKING, itemStack);
    }

    @Override
    protected void animateTick() {
        if ((Boolean)this.getDisplayBlockState().getValue(AbstractFurnaceBlock.LIT)) {
            double xPos = this.getX();
            double yPos = this.getY();
            double zPos = this.getZ();
            if (this.random.nextDouble() < 0.1) {
                this.level().playLocalSound(xPos, yPos, zPos, SoundEvents.FURNACE_FIRE_CRACKLE, SoundSource.BLOCKS, 1.0F, 1.0F, false);
            }

            double randomOffset = this.random.nextDouble() * 0.01 - 0.005;
            this.level().addParticle(ParticleTypes.SMOKE, xPos, yPos + 0.4, zPos, randomOffset, 0.02, randomOffset);
        }
    }

    @Override
    protected int getBurnDuration(ItemStack itemStack) {
        return super.getBurnDuration(itemStack) / 2;
    }

    @Override
    protected AbstractFurnaceMenu createMenu(int id, Inventory playerInventory) {
        return new SmokerMenu(id, playerInventory, this, this.dataAccess);
    }
}
