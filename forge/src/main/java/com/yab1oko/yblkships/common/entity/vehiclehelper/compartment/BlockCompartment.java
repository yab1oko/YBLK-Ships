package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment;

import com.yab1oko.yblkships.util.CommonHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

public interface BlockCompartment {
    String HELD_BLOCK_KEY = "heldBlock";

    static void readBlockstate(BlockCompartment blockCompartment, CompoundTag compoundTag) {
        blockCompartment.setDisplayBlockState(
            NbtUtils.readBlockState(blockCompartment.level().holderLookup(Registries.BLOCK), compoundTag.getCompound("heldBlock"))
        );
    }

    static void saveBlockstate(BlockCompartment blockCompartment, CompoundTag compoundTag) {
        compoundTag.put("heldBlock", NbtUtils.writeBlockState(blockCompartment.getDisplayBlockState()));
    }

    static void playHitSound(BlockCompartment blockCompartment) {
        CommonHelper.playHitSound(blockCompartment::playSound, blockCompartment.getDisplayBlockState().getSoundType());
    }

    static void playBreakSound(BlockCompartment blockCompartment) {
        CommonHelper.playBreakSound(blockCompartment::playSound, blockCompartment.getDisplayBlockState().getSoundType());
    }

    static void playPlaceSound(BlockCompartment blockCompartment) {
        CommonHelper.playPlaceSound(blockCompartment::playSound, blockCompartment.getDisplayBlockState().getSoundType());
    }

    BlockState getDisplayBlockState();

    void setDisplayBlockState(BlockState var1);

    Level level();

    void playSound(SoundEvent var1, SoundSource var2, float var3, float var4);
}
