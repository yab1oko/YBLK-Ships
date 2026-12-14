package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;

public class BlastFurnaceCompartmentEntity extends AbstractFurnaceCompartmentEntity {
    public BlastFurnaceCompartmentEntity(CompartmentType<? extends BlastFurnaceCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level, RecipeType.BLASTING);
    }

    public BlastFurnaceCompartmentEntity(CompartmentType<? extends BlastFurnaceCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, RecipeType.BLASTING, itemStack);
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

            double randomOffset = this.random.nextDouble() * 50.0 - 25.0;
            double xOffset = Mth.sin((float)((-this.getYRot() + randomOffset) * (float) (Math.PI / 180.0))) * 0.4;
            double yOffset = this.random.nextDouble() * 6.0 / 16.0;
            double zOffset = Mth.cos((float)((-this.getYRot() + randomOffset) * (float) (Math.PI / 180.0))) * 0.4;
            this.level().addParticle(ParticleTypes.SMOKE, xPos + xOffset, yPos + yOffset, zPos + zOffset, 0.0, 0.0, 0.0);
        }
    }

    @Override
    protected int getBurnDuration(ItemStack itemStack) {
        return super.getBurnDuration(itemStack) / 2;
    }

    @Override
    protected AbstractFurnaceMenu createMenu(int id, Inventory playerInventory) {
        return new BlastFurnaceMenu(id, playerInventory, this, this.dataAccess);
    }
}
