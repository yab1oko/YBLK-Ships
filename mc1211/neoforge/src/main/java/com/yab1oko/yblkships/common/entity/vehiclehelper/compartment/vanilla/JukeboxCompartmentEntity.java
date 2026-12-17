package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla;

import com.yab1oko.yblkships.common.entity.vehiclehelper.CompartmentType;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.CompartmentCloneable;
import com.yab1oko.yblkships.network.ClientboundJukeboxStartMusicPacket;
import com.yab1oko.yblkships.network.ClientboundJukeboxStopMusicPacket;
import com.yab1oko.yblkships.network.PacketHandler;
import java.util.Objects;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.JukeboxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.ticks.ContainerSingleItem;
import net.neoforged.neoforge.network.PacketDistributor;

public class JukeboxCompartmentEntity extends BlockCompartmentEntity implements ContainerSingleItem, CompartmentCloneable {
    private static final int SONG_END_PADDING = 20;
    private final NonNullList<ItemStack> items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);
    private int ticksSinceLastEvent;
    private long tickCount;
    private long recordStartedTick;
    private boolean isPlaying;

    public JukeboxCompartmentEntity(CompartmentType<? extends JukeboxCompartmentEntity> compartmentType, Level level) {
        super(compartmentType, level);
    }

    public JukeboxCompartmentEntity(CompartmentType<? extends JukeboxCompartmentEntity> compartmentType, Level level, ItemStack itemStack) {
        super(compartmentType, level, itemStack);
        CompoundTag compoundtag = com.yab1oko.yblkships.util.CommonHelper.blockData(itemStack);
        if (compoundtag != null && compoundtag.contains("RecordItem")) {
            this.readCommonNBTData(compoundtag);
        }
    }

    @Override
    public void tick() {
        super.tick();
        this.ticksSinceLastEvent++;
        var recorditem=JukeboxSong.fromStack(registryAccess(),getTheItem()).map(net.minecraft.core.Holder::value).orElse(null);
        if (this.isRecordPlaying() && recorditem!=null) {
            if (this.shouldRecordStopPlaying(recorditem)) {
                this.stopPlaying();
            } else if (this.shouldSendJukeboxPlayingEvent()) {
                this.ticksSinceLastEvent = 0;
                if (this.level() instanceof ServerLevel serverLevel) {
                    serverLevel.sendParticles(
                        ParticleTypes.NOTE, this.getX(), this.getY() + 1.2, this.getZ(), 0, serverLevel.getRandom().nextInt(4) / 24.0F, 0.0, 0.0, 1.0
                    );
                }
            }
        }

        this.tickCount++;
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if ((Boolean)this.getDisplayBlockState().getValue(JukeboxBlock.HAS_RECORD)) {
            this.popOutRecord();
            return InteractionResult.sidedSuccess(this.level().isClientSide);
        } else {
            ItemStack heldItem = player.getItemInHand(hand);
            if (heldItem.has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE)) {
                this.setTheItem(heldItem.split(1));
                player.awardStat(Stats.PLAY_RECORD);
                return InteractionResult.sidedSuccess(this.level().isClientSide);
            } else {
                return InteractionResult.PASS;
            }
        }
    }

    @Override
    protected void onBreak() {
        super.onBreak();
        this.popOutRecord();
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag compoundTag) {
        super.readAdditionalSaveData(compoundTag);
        this.readCommonNBTData(compoundTag);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag compoundTag) {
        super.addAdditionalSaveData(compoundTag);
        this.writeCommonNBTData(compoundTag);
    }

    private void readCommonNBTData(CompoundTag compoundTag) {
        if (compoundTag.contains("RecordItem", 10)) {
            this.items.set(0, com.yab1oko.yblkships.ShipStacks.read(registryAccess(), compoundTag.getCompound("RecordItem")));
            this.setDisplayBlockState((BlockState)this.getDisplayBlockState().setValue(JukeboxBlock.HAS_RECORD, true));
        }

        this.isPlaying = compoundTag.getBoolean("IsPlaying");
        this.recordStartedTick = compoundTag.getLong("RecordStartTick");
        this.tickCount = compoundTag.getLong("TickCount");
    }

    private void writeCommonNBTData(CompoundTag compoundTag) {
        if (!this.getTheItem().isEmpty()) {
            compoundTag.put("RecordItem", this.getTheItem().saveOptional(registryAccess()));
        }

        compoundTag.putBoolean("IsPlaying", this.isPlaying);
        compoundTag.putLong("RecordStartTick", this.recordStartedTick);
        compoundTag.putLong("TickCount", this.tickCount);
    }

    @Override
    public CompoundTag saveForItemStack() {
        CompoundTag compoundTag = new CompoundTag();
        this.writeCommonNBTData(compoundTag);
        return compoundTag;
    }

    public ItemStack getTheItem() { return getItem(0); }
    public void setTheItem(ItemStack stack) {
        if(stack.isEmpty()) removeItem(0,1);
        else setItem(0,stack);
    }

    public ItemStack getItem(int slotIndex) {
        return (ItemStack)this.items.get(slotIndex);
    }

    public void setItem(int slotIndex, ItemStack itemStack) {
        if (itemStack.has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE)) {
            this.items.set(slotIndex, itemStack);
            this.setDisplayBlockState((BlockState)this.getDisplayBlockState().setValue(JukeboxBlock.HAS_RECORD, true));
            this.startPlaying();
        }
    }

    public ItemStack removeItem(int slotIndex, int amount) {
        ItemStack itemStack = Objects.requireNonNullElse((ItemStack)this.items.get(slotIndex), ItemStack.EMPTY);
        this.items.set(slotIndex, ItemStack.EMPTY);
        if (!itemStack.isEmpty()) {
            this.setDisplayBlockState((BlockState)this.getDisplayBlockState().setValue(JukeboxBlock.HAS_RECORD, false));
            this.stopPlaying();
        }

        return itemStack;
    }

    public boolean canPlaceItem(int slotIndex, ItemStack itemStack) {
        return itemStack.has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE) && this.getItem(slotIndex).isEmpty();
    }

    public boolean canTakeItem(Container container, int slotIndex, ItemStack itemStack) {
        return container.hasAnyMatching(ItemStack::isEmpty);
    }

    public boolean stillValid(Player player) {
        return !this.isRemoved() && this.position().closerThan(player.position(), 8.0);
    }

    public final void popOutRecord() {
        ItemStack itemStack = this.getTheItem();
        if (!itemStack.isEmpty()) {
            this.removeTheItem();
            double yPos = this.getY();

            for (Entity entity : this.level().getEntities(this, this.getBoundingBox(), Entity::canBeCollidedWith)) {
                if (entity.getBoundingBox().maxY > yPos) {
                    yPos = entity.getBoundingBox().maxY;
                }
            }

            Containers.dropItemStack(this.level(), this.getX(), yPos, this.getZ(), itemStack);
        }
    }

    private void startPlaying() {
        this.recordStartedTick = this.tickCount;
        this.isPlaying = true;
        if (!this.level().isClientSide) {
            PacketHandler.send(this, new ClientboundJukeboxStartMusicPacket(this));
        }

        this.setChanged();
    }

    private void stopPlaying() {
        this.isPlaying = false;
        if (!this.level().isClientSide) {
            PacketHandler.send(this, new ClientboundJukeboxStopMusicPacket(this));
        }

        this.setChanged();
    }

    private boolean shouldRecordStopPlaying(JukeboxSong recorditem) {
        return this.tickCount >= this.recordStartedTick + recorditem.lengthInTicks() + 20L;
    }

    private boolean shouldSendJukeboxPlayingEvent() {
        return this.ticksSinceLastEvent >= 20;
    }

    private boolean isRecordPlaying() {
        return !this.getTheItem().isEmpty() && this.isPlaying;
    }

    public int getMaxStackSize() {
        return 1;
    }

    public void setChanged() {
    }
}
