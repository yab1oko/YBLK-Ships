package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartmentEntity;
import javax.annotation.Nullable;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.gameevent.GameEvent;

public class NoteBlockCompartmentEntity extends BlockCompartmentEntity {
    public static final byte PLAY_NOTE_EVENT = 10;
    @Nullable
    private ResourceLocation noteBlockSound;

    public NoteBlockCompartmentEntity(CompartmentType<? extends NoteBlockCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    public NoteBlockCompartmentEntity(CompartmentType<? extends NoteBlockCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, itemStack);
        CompoundTag blockEntityData = com.yab1oko.yblkships.util.CommonHelper.blockData(itemStack);
        if (blockEntityData != null) {
            this.readCommonSaveData(blockEntityData);
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        if (this.noteBlockSound != null) {
            compoundTag.putString("note_block_sound", this.noteBlockSound.toString());
        }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.readCommonSaveData(compoundTag);
    }

    private void readCommonSaveData(CompoundTag compoundTag) {
        if (compoundTag.contains("note_block_sound", 8)) {
            this.noteBlockSound = ResourceLocation.tryParse(compoundTag.getString("note_block_sound"));
        }
    }

    @Override
    protected void onHurt(DamageSource damageSource) {
        if (!this.level().isClientSide && damageSource.getDirectEntity() instanceof Player player) {
            this.playNote(player);
            player.awardStat(Stats.PLAY_NOTEBLOCK);
        }
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (this.level().isClientSide) {
            return InteractionResult.SUCCESS;
        } else {
            ItemStack heldStack = player.getItemInHand(hand);
            if (player.isShiftKeyDown() && heldStack.isEmpty()) {
                this.setDisplayBlockState((BlockState)this.getDisplayBlockState().setValue(NoteBlock.INSTRUMENT, NoteBlockInstrument.HARP));
                this.playNote(player);
                return InteractionResult.CONSUME;
            } else if (heldStack.getItem() instanceof BlockItem blockItem) {
                this.setDisplayBlockState(
                    (BlockState)this.getDisplayBlockState().setValue(NoteBlock.INSTRUMENT, blockItem.getBlock().defaultBlockState().instrument())
                );
                CompoundTag blockEntityData = com.yab1oko.yblkships.util.CommonHelper.blockData(heldStack);
                if (blockEntityData != null) {
                    this.readCommonSaveData(blockEntityData);
                }

                this.playNote(player);
                return InteractionResult.CONSUME;
            } else {
                this.setDisplayBlockState((BlockState)this.getDisplayBlockState().cycle(NoteBlock.NOTE));
                this.playNote(player);
                player.awardStat(Stats.TUNE_NOTEBLOCK);
                return InteractionResult.CONSUME;
            }
        }
    }

    public void handleEntityEvent(byte eventId) {
        if (eventId != 10) {
            super.handleEntityEvent(eventId);
        }

        int noteIndex = (Integer)this.getDisplayBlockState().getValue(NoteBlock.NOTE);
        this.level().addParticle(ParticleTypes.NOTE, this.getX(), this.getY() + 1.2, this.getZ(), noteIndex / 24.0, 0.0, 0.0);
    }

    private void playNote(Entity player) {
        if (((NoteBlockInstrument)this.getDisplayBlockState().getValue(NoteBlock.INSTRUMENT)).isTunable()) {
            this.level().broadcastEntityEvent(this, (byte)10);
        }

        NoteBlockInstrument instrument = (NoteBlockInstrument)this.getDisplayBlockState().getValue(NoteBlock.INSTRUMENT);
        float pitch;
        if (instrument.isTunable()) {
            int noteIndex = (Integer)this.getDisplayBlockState().getValue(NoteBlock.NOTE);
            pitch = NoteBlock.getPitchFromNote(noteIndex);
        } else {
            pitch = 1.0F;
        }

        Holder<SoundEvent> soundEvent;
        if (instrument.hasCustomSound() && this.noteBlockSound != null) {
            soundEvent = Holder.direct(SoundEvent.createVariableRangeEvent(this.noteBlockSound));
        } else {
            soundEvent = instrument.getSoundEvent();
        }

        this.playSound((SoundEvent)soundEvent.value(), SoundSource.RECORDS, 3.0F, pitch);
        this.gameEvent(GameEvent.NOTE_BLOCK_PLAY, player);
    }
}
