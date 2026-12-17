package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.util.CommonHelper;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySelector;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags.Items;

public class MastEntity extends AbstractPassthroughHelper {
    protected static final EntityDataAccessor<ItemStack> DATA_ID_BANNER = SynchedEntityData.defineId(MastEntity.class, EntityDataSerializers.ITEM_STACK);

    public MastEntity(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide()) {
            List<Entity> playersToMoveWithMast = new ArrayList<>();
            playersToMoveWithMast.addAll(
                this.level().getEntities(this, this.getBoundingBox().inflate(0.0, 0.0, 0.0).move(0.0, 0.0, 0.0), EntitySelector.NO_SPECTATORS)
            );

            for (Entity entity : playersToMoveWithMast) {
                if (entity instanceof LocalPlayer player) {
                    Vec3 vehicleMovement = this.getRootVehicle().getDeltaMovement();
                    player.setPos(new Vec3(this.position().x + 0.3F, player.position().y, this.position().z + 0.3F));
                    if (player.input.jumping) {
                        player.setDeltaMovement(player.getDeltaMovement().multiply(1.0, 0.0, 1.0).add(0.0, 0.1, 0.0));
                    } else if (player.input.shiftKeyDown) {
                        player.setDeltaMovement(player.getDeltaMovement().multiply(1.0, 0.0, 1.0).add(0.0, 0.0, 0.0));
                    } else {
                        player.setDeltaMovement(player.getDeltaMovement().multiply(1.0, 0.0, 1.0).add(0.0, -0.1, 0.0));
                    }
                }

                if (entity instanceof Player playerx) {
                    playerx.resetFallDistance();
                }
            }
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (stack.getItem() instanceof BannerItem bannerItem && !stack.is(this.getBanner().getItem())) {
            CommonHelper.giveItemToPlayer(player, this.getBanner());
            this.setBanner(stack.split(1));
            this.level().playSound(null, this, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 1.5F, this.level().getRandom().nextFloat() * 0.1F + 0.9F);
            return InteractionResult.SUCCESS;
        } else if (stack.is(net.minecraft.world.item.Items.SHEARS)) {
            CommonHelper.giveItemToPlayer(player, this.getBanner());
            this.setBanner(ItemStack.EMPTY);
            this.level().playSound(null, this, SoundEvents.SHEEP_SHEAR, SoundSource.BLOCKS, 1.5F, this.level().getRandom().nextFloat() * 0.1F + 0.9F);
            return InteractionResult.SUCCESS;
        } else {
            return super.interact(player, hand);
        }
    }

    public void setBanner(ItemStack banner) {
        this.entityData.set(DATA_ID_BANNER, banner);
    }

    public ItemStack getBanner() {
        return (ItemStack)this.entityData.get(DATA_ID_BANNER);
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(DATA_ID_BANNER, ItemStack.EMPTY);
    }

    protected void readAdditionalSaveData(CompoundTag pCompound) {
        this.setBanner(com.yab1oko.yblkships.ShipStacks.read(registryAccess(), pCompound.getCompound("banner")));
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        ArrayList<IngameOverlays.IconState> states = new ArrayList<>();

        for (ItemStack itemStack : player.getHandSlots()) {
            if (itemStack.getItem() instanceof BannerItem && !itemStack.is(this.getBanner().getItem())) {
                states.add(IngameOverlays.IconState.BRUSH);
                return states;
            }
        }

        return super.getIconStates(player);
    }

    protected void addAdditionalSaveData(CompoundTag pCompound) {
        pCompound.put("banner", this.getBanner().saveOptional(registryAccess()));
    }
}
