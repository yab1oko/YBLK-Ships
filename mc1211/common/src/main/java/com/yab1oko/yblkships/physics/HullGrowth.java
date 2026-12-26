package com.yab1oko.yblkships.physics;

import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.material.FluidState;

public final class HullGrowth {
    public static final int PATCHES = 6;
    public static final int INTERVAL = 1200;
    private static final int MASK = 63;
    private final Entity hull;
    private final EntityDataAccessor<Integer> key;
    private int wetSeconds;

    public HullGrowth(Entity hull, EntityDataAccessor<Integer> key) {
        this.hull = hull;
        this.key = key;
    }

    public Entity hull() { return hull; }

    public int moss() {
        return (Integer)this.hull.getEntityData().get(this.key) & 63;
    }

    public int shells() {
        return (Integer)this.hull.getEntityData().get(this.key) >>> 6;
    }

    public long colonySeed(int site) {
        return colonySeed(hull.getUUID(),site);
    }

    public static long colonySeed(UUID id,int site) {
        return id.getMostSignificantBits() ^ Long.rotateLeft(id.getLeastSignificantBits(), 23) ^ (site + 1) * -7046029254386353131L;
    }

    public int population(int site) {
        return population(hull.getUUID(),site);
    }

    public static int population(UUID id,int site) {
        Random random = new Random(colonySeed(id,site));

        return switch (random.nextInt(5)) {
            case 0 -> 2;
            case 1 -> 14 + random.nextInt(7);
            default -> 3 + random.nextInt(9);
        };
    }

    public void tick() {
        if (!this.hull.level().isClientSide && (this.hull.tickCount + this.hull.getId()) % 20 == 0 && this.shells() != 63) {
            BlockPos pos = BlockPos.containing(this.hull.getX(), this.hull.getBoundingBox().minY - 0.06, this.hull.getZ());
            FluidState fluid = this.hull.level().getFluidState(pos);
            if (this.hull.isInWater()
                || fluid.is(FluidTags.WATER) && !(pos.getY() + fluid.getHeight(this.hull.level(), pos) < this.hull.getBoundingBox().minY - 0.06)) {
                if (++this.wetSeconds >= 1200) {
                    this.wetSeconds = 0;
                    int moss = this.moss();
                    int shells = this.shells();
                    int available = moss & ~shells;
                    if (available != 0 && this.hull.level().random.nextInt(2) == 0) {
                        shells |= this.choose(available);
                    }

                    if (moss != 63) {
                        moss |= this.choose(63 & ~moss);
                    }

                    this.hull.getEntityData().set(this.key, moss | shells << 6);
                }
            }
        }
    }

    private int choose(int available) {
        int skip = this.hull.level().random.nextInt(Integer.bitCount(available));

        while (skip-- > 0) {
            available &= available - 1;
        }

        return Integer.lowestOneBit(available);
    }

    public InteractionResult shear(Player player, InteractionHand hand) {
        if (player.getItemInHand(hand).is(Items.SHEARS) && this.moss() != 0 && !player.isSpectator() && player.mayBuild()) {
            if (!this.hull.level().isClientSide) {
                if (!player.getAbilities().instabuild) {
                    for (int i = 0; i < 6; i++) {
                        if ((this.shells() & 1 << i) != 0) {
                            ResourceLocation item = ResourceLocation.fromNamespaceAndPath("yblk_ships", this.population(i) >= 10 ? "barnacle_cluster" : "barnacle");
                            this.hull
                                .spawnAtLocation(
                                    new ItemStack(
                                        (ItemLike)BuiltInRegistries.ITEM.get(item), this.population(i) >= 10 ? 1 : Math.max(1, this.population(i) / 2)
                                    )
                                );
                        }
                    }
                }

                this.hull.getEntityData().set(this.key, 0);
                this.wetSeconds = 0;
                if (!player.getAbilities().instabuild) {
                    player.getItemInHand(hand).hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
                }

                this.hull.playSound(SoundEvents.SHEEP_SHEAR, 0.8F, 0.9F);
            }

            return InteractionResult.sidedSuccess(this.hull.level().isClientSide);
        } else {
            return InteractionResult.PASS;
        }
    }

    public void save(CompoundTag tag) {
        tag.putInt("HullWetSeconds", this.wetSeconds);
        tag.putInt("HullGrowth", (Integer)this.hull.getEntityData().get(this.key));
    }

    public void load(CompoundTag tag) {
        this.wetSeconds = Mth.clamp(tag.getInt("HullWetSeconds"), 0, 1199);
        int bits = tag.getInt("HullGrowth");
        int moss = bits & 63;
        this.hull.getEntityData().set(this.key, moss | (bits >>> 6 & moss) << 6);
    }

    public interface Owner {
        HullGrowth growth();
    }
}
