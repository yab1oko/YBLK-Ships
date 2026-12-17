package com.yab1oko.yblkships.shipyard;

import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.util.VanillaWood;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public final class SloopBuild extends Entity {
    public static final int STEPS = 11;
    private static final EntityDataAccessor<Integer> STEP = SynchedEntityData.defineId(SloopBuild.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PAID = SynchedEntityData.defineId(SloopBuild.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> MAIN = SynchedEntityData.defineId(SloopBuild.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> JIB = SynchedEntityData.defineId(SloopBuild.class, EntityDataSerializers.INT);
    private static final String[] PARTS = new String[]{
        "keel", "deck", "bowsprit", "mainmast", "boom", "mainsail", "jib", "stern_rail", "bow_rail", "anchor", "rigging"
    };
    private static final String[] OLD_STACKS = new String[]{
        "keel", "deck", "bowsprit", "mast", "boom", "mainsail", "jibsail", "railingsStern", "railingsBow", "anchor", "rigging"
    };
    public final VanillaWood wood;

    public SloopBuild(EntityType<? extends SloopBuild> type, Level level, VanillaWood wood) {
        super(type, level);
        this.wood = wood;
    }

    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(STEP, 0);
        builder.define(PAID, 0);
        builder.define(MAIN, 0);
        builder.define(JIB, 0);
    }

    public int step() {
        return (Integer)this.entityData.get(STEP);
    }

    public String workName() {
        return PARTS[this.step()];
    }

    public DyeColor sailColor(boolean jib) {
        return DyeColor.byId((Integer)this.entityData.get(jib ? JIB : MAIN));
    }

    public boolean isPickable() {
        return !this.isRemoved();
    }

    public ItemStack requirement() {
        Item item = switch (this.step()) {
            case 0, 2, 3, 4 -> this.wood.getStrippedLog();
            case 1 -> this.wood.getDeckItem();
            case 5, 6 -> SailWool.item(this.sailColor(this.step() == 6));
            case 7, 8 -> this.wood.getRailing();
            case 9 -> (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor"));
            default -> Items.LEAD;
        };
        return new ItemStack(item, Math.max(1, BuildCosts.count(this.level(), this.step()) - (Integer)this.entityData.get(PAID)));
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if (!this.isRemoved() && player.mayBuild()) {
            ItemStack needed = this.requirement();
            boolean sail = this.step() == 5 || this.step() == 6;
            boolean firstCloth = sail && this.entityData.get(PAID) == 0;
            java.util.function.Predicate<ItemStack> matches = stack -> sail
                ? SailWool.accepts(stack.getItem(), needed.getItem(), firstCloth)
                : stack.is(needed.getItem());
            ItemStack held = ShipAssembly.buildingStack(player, hand, matches);
            if (!matches.test(held)) {
                return InteractionResult.PASS;
            } else if (this.level().isClientSide) {
                return InteractionResult.SUCCESS;
            } else {
                if (sail) {
                    this.entityData.set(this.step() == 6 ? JIB : MAIN, SailWool.color(held.getItem()).getId());
                }

                boolean launch = this.step() == 10 && needed.getCount() == 1;
                if (launch) {
                    YblkRowboat ship = (YblkRowboat)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.SLOOP)).create(this.level());
                    if (ship == null) {
                        return InteractionResult.FAIL;
                    }

                    ship.finishRig(this.wood.getSerializedName(), this.sailColor(false).getId(), this.sailColor(true).getId());
                    ship.moveTo(this.getX(), this.getY(), this.getZ(), this.getYRot(), 0.0F);
                    if (this.hasCustomName()) {
                        ship.setCustomName(this.getCustomName());
                    }

                    if (!this.level().addFreshEntity(ship)) {
                        return InteractionResult.FAIL;
                    }
                }

                boolean direct = held == player.getItemInHand(hand);
                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }

                if (direct) player.swing(hand, true);
                this.playSound(SoundEvents.WOOD_PLACE, 0.8F, 1.0F);
                if (launch) {
                    this.discard();
                } else if (needed.getCount() == 1) {
                    this.entityData.set(STEP, this.step() + 1);
                    this.entityData.set(PAID, 0);
                } else {
                    this.entityData.set(PAID, (Integer)this.entityData.get(PAID) + 1);
                }

                return InteractionResult.CONSUME;
            }
        } else {
            return InteractionResult.PASS;
        }
    }

    protected void addAdditionalSaveData(CompoundTag compound) {
        compound.putInt("stage", this.step());
        compound.putInt("materials", (Integer)this.entityData.get(PAID));
        compound.putInt("mainColor", this.sailColor(false).getId());
        compound.putInt("jibColor", this.sailColor(true).getId());
    }

    protected void readAdditionalSaveData(CompoundTag compound) {
        this.entityData.set(STEP, Mth.clamp(compound.getInt("stage"), 0, 10));
        int progress = compound.contains("materials") ? compound.getInt("materials") : com.yab1oko.yblkships.ShipStacks.read(registryAccess(), compound.getCompound(OLD_STACKS[this.step()])).getCount();
        this.entityData.set(PAID, Math.max(0, progress));
        this.entityData.set(MAIN, readColor(compound, "mainColor", "mainsail"));
        this.entityData.set(JIB, readColor(compound, "jibColor", "jibsail"));
    }

    private int readColor(CompoundTag tag, String key, String oldKey) {
        return tag.contains(key) ? Mth.clamp(tag.getInt(key), 0, 15) : SailWool.color(com.yab1oko.yblkships.ShipStacks.read(registryAccess(), tag.getCompound(oldKey)).getItem()).getId();
    }

    private com.yab1oko.yblkships.drakkar.CabinEntrance workSite;

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide) {
            workSite = com.yab1oko.yblkships.drakkar.CabinEntrance.workSite(this, workSite);
        }
    }
}
