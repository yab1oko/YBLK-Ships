package com.yab1oko.yblkships.util;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;
import org.jetbrains.annotations.NotNull;

public class CommonHelper {
    public static net.minecraft.nbt.CompoundTag blockData(ItemStack stack) {
        var data=stack.get(net.minecraft.core.component.DataComponents.BLOCK_ENTITY_DATA);
        return data==null ? null : data.copyTag();
    }
    @Nullable
    public static Entity getAnyEntityAtCrosshair(Entity entity, double range) {
        Vec3 from = entity.getEyePosition(1.0F);
        Vec3 view = entity.getViewVector(1.0F);
        Vec3 to = from.add(view.x * range, view.y * range, view.z * range);
        AABB aabb = entity.getBoundingBox().expandTowards(view.scale(range)).inflate(1.0, 1.0, 1.0);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(entity, from, to, aabb, e -> !e.isSpectator() && e.isPickable(), range * range);
        return hit != null && from.distanceTo(hit.getLocation()) < range ? hit.getEntity() : null;
    }

    public static double vec2ToWrappedDegrees(double x, double y) {
        double direction = 0.0;
        if (y != 0.0 && x != 0.0) {
            direction = Math.round(Math.toDegrees(Math.atan(y / x)));
            if (x <= 0.0 && y <= 0.0) {
                direction += 90.0;
            } else if (x >= 0.0 && y >= 0.0) {
                direction -= 90.0;
            } else if (x <= 0.0 && y >= 0.0) {
                direction += 90.0;
            } else if (x >= 0.0 && y <= 0.0) {
                direction -= 90.0;
            }
        }

        return Mth.wrapDegrees(direction);
    }

    public static float sailForceMultiplierTable(float sailForceAngle) {
        sailForceAngle = Math.abs(Mth.wrapDegrees(sailForceAngle));
        float multiplier = 0.0F;
        if (sailForceAngle < 15.0F) {
            multiplier = 0.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 20.0F) {
            multiplier = 8.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 25.0F) {
            multiplier = 15.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 30.0F) {
            multiplier = 20.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 45.0F) {
            multiplier = 23.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 60.0F) {
            multiplier = 27.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 75.0F) {
            multiplier = 32.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 90.0F) {
            multiplier = 35.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 105.0F) {
            multiplier = 32.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 120.0F) {
            multiplier = 30.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 135.0F) {
            multiplier = 27.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 150.0F) {
            multiplier = 20.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 165.0F) {
            multiplier = 10.0F;
            return multiplier / 35.0F;
        } else if (sailForceAngle < 180.0F) {
            multiplier = 0.0F;
            return multiplier / 35.0F;
        } else {
            return multiplier / 35.0F;
        }
    }

    public static boolean everyNthTickUnique(int id, int tickCount, int n) {
        return (id + tickCount) % n == 0;
    }

    public static void giveItemToPlayer(Player player, @NotNull ItemStack stack) {
        giveItemToPlayer(player, stack, -1);
    }

    public static void giveItemToPlayer(Player player, @NotNull ItemStack stack, int preferredSlot) {
        if (!stack.isEmpty()) {
            IItemHandler inventory = new PlayerMainInvWrapper(player.getInventory());
            Level level = player.level();
            ItemStack remainder = stack;
            if (preferredSlot >= 0 && preferredSlot < inventory.getSlots()) {
                remainder = inventory.insertItem(preferredSlot, stack, false);
            }

            if (!remainder.isEmpty()) {
                remainder = insertItemStacked(inventory, remainder, false);
            }

            if (remainder.isEmpty() || remainder.getCount() != stack.getCount()) {
                level.playSound(
                    (Player)null,
                    player.getX(),
                    player.getY() + 0.5,
                    player.getZ(),
                    SoundEvents.ITEM_PICKUP,
                    SoundSource.PLAYERS,
                    0.2F,
                    ((level.random.nextFloat() - level.random.nextFloat()) * 0.7F + 1.0F) * 2.0F
                );
            }

            if (!remainder.isEmpty() && !level.isClientSide) {
                ItemEntity entityitem = new ItemEntity(level, player.getX(), player.getY() + 0.5, player.getZ(), remainder);
                entityitem.setPickUpDelay(40);
                entityitem.setDeltaMovement(entityitem.getDeltaMovement().multiply(0.0, 1.0, 0.0));
                level.addFreshEntity(entityitem);
            }
        }
    }

    @NotNull
    public static ItemStack insertItemStacked(IItemHandler inventory, @NotNull ItemStack stack, boolean simulate) {
        if (inventory == null || stack.isEmpty()) {
            return stack;
        } else if (!stack.isStackable()) {
            return insertItem(inventory, stack, simulate);
        } else {
            int sizeInventory = inventory.getSlots();

            for (int i = 0; i < sizeInventory; i++) {
                ItemStack slot = inventory.getStackInSlot(i);
                if (canItemStacksStackRelaxed(slot, stack)) {
                    stack = inventory.insertItem(i, stack, simulate);
                    if (stack.isEmpty()) {
                        break;
                    }
                }
            }

            if (!stack.isEmpty()) {
                for (int var6 = 0; var6 < sizeInventory; var6++) {
                    if (inventory.getStackInSlot(var6).isEmpty()) {
                        stack = inventory.insertItem(var6, stack, simulate);
                        if (stack.isEmpty()) {
                            break;
                        }
                    }
                }
            }

            return stack;
        }
    }

    @NotNull
    public static ItemStack insertItem(IItemHandler dest, @NotNull ItemStack stack, boolean simulate) {
        if (dest != null && !stack.isEmpty()) {
            for (int i = 0; i < dest.getSlots(); i++) {
                stack = dest.insertItem(i, stack, simulate);
                if (stack.isEmpty()) {
                    return ItemStack.EMPTY;
                }
            }

            return stack;
        } else {
            return stack;
        }
    }

    public static boolean canItemStacksStackRelaxed(@NotNull ItemStack a, @NotNull ItemStack b) {
        if (a.isEmpty() || b.isEmpty() || a.getItem() != b.getItem()) {
            return false;
        } else if (!a.isStackable()) {
            return false;
        } else {
            return ItemStack.isSameItemSameComponents(a,b);
        }
    }

    public static <E extends Enum<E>, V> EnumMap<E, V> mapOfKeys(Class<E> enumClass, Function<E, V> valueMapper) {
        return mapOfKeys(enumClass, key -> true, valueMapper);
    }

    public static <E extends Enum<E>, V> EnumMap<E, V> mapOfKeys(Class<E> enumClass, Predicate<E> keyPredicate, Function<E, V> valueMapper) {
        return Arrays.stream(enumClass.getEnumConstants())
            .filter(keyPredicate)
            .collect(Collectors.toMap(Function.identity(), valueMapper, (v, v2) -> v, () -> new EnumMap<>(enumClass)));
    }

    @Nullable
    public static Entity getEntity(@Nullable HitResult hitResult) {
        if (hitResult == null) {
            return null;
        } else {
            return hitResult.getType() != Type.ENTITY ? null : ((EntityHitResult)hitResult).getEntity();
        }
    }

    public static void dropContents(Level pLevel, double pX, double pY, double pZ, Container pInventory) {
        for (int i = 0; i < pInventory.getContainerSize(); i++) {
            Containers.dropItemStack(pLevel, pX, pY, pZ, pInventory.getItem(i));
        }
    }

    public static double maxHeightOfCollidableEntities(Entity entity) {
        return maxHeightOfCollidableEntities(entity, entity.level(), entity.getBoundingBox(), entity.getY());
    }

    public static double maxHeightOfCollidableEntities(@Nullable Entity entity, Level level, AABB boundingBox, double yPos) {
        for (Entity collidableEntity : level.getEntities(entity, boundingBox, Entity::canBeCollidedWith)) {
            double maxY = collidableEntity.getBoundingBox().maxY;
            if (maxY > yPos) {
                yPos = maxY;
            }
        }

        return yPos;
    }

    public static ContainerLevelAccess createEntityContainerLevelAccess(final Entity entity) {
        return new ContainerLevelAccess() {
            public <T> Optional<T> evaluate(BiFunction<Level, BlockPos, T> function) {
                return Optional.of(function.apply(entity.level(), entity.blockPosition()));
            }
        };
    }

    public static boolean stillValidEntity(Entity entity, Player player) {
        return stillValidEntity(entity, player, 8);
    }

    public static boolean stillValidEntity(Entity entity, Player player, int maxDistance) {
        return !entity.isRemoved() && entity.position().closerThan(player.position(), maxDistance);
    }

    public static void playHitSound(CommonHelper.SimpleSoundPlayer simpleSoundPlayer, SoundType soundType) {
        simpleSoundPlayer.playSound(soundType.getHitSound(), SoundSource.BLOCKS, (soundType.getVolume() + 1.0F) / 8.0F, soundType.getPitch() * 0.5F);
    }

    public static void playBreakSound(CommonHelper.SimpleSoundPlayer simpleSoundPlayer, SoundType soundType) {
        simpleSoundPlayer.playSound(soundType.getBreakSound(), SoundSource.BLOCKS, (soundType.getVolume() + 1.0F) / 2.0F, soundType.getPitch() * 0.8F);
    }

    public static void playPlaceSound(CommonHelper.SimpleSoundPlayer simpleSoundPlayer, SoundType soundType) {
        simpleSoundPlayer.playSound(soundType.getPlaceSound(), SoundSource.BLOCKS, (soundType.getVolume() + 1.0F) / 2.0F, soundType.getPitch() * 0.8F);
    }

    @FunctionalInterface
    public interface SimpleSoundPlayer {
        void playSound(SoundEvent var1, SoundSource var2, float var3, float var4);
    }
}
