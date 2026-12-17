package com.yab1oko.yblkships.common.entity.vehicle;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

final class CargoHold extends SimpleContainer {
    final ItemStack fitting;
    int facing;
    private int viewers;
    private final AbstractVehicle ship;
    private final int slot;

    CargoHold(AbstractVehicle ship, int slot, ItemStack fitting) {
        super(27);
        this.ship = ship;
        this.slot = slot;
        this.fitting = fitting.copyWithCount(1);
    }

    static boolean accepts(ItemStack stack) {
        return stack.getComponentsPatch().isEmpty() && (stack.is(Items.CHEST) || stack.is(Items.BARREL));
    }

    void open(Player player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, who) -> ChestMenu.threeRows(id, inventory, this), this.fitting.getHoverName()));
    }

    public void startOpen(Player player) {
        if (this.viewers++ == 0) {
            this.playLidSound(true);
        }
    }

    public void stopOpen(Player player) {
        if (this.viewers > 0 && --this.viewers == 0) {
            this.playLidSound(false);
        }
    }

    private void playLidSound(boolean opening) {
        SoundEvent sound = this.fitting.is(Items.BARREL)
            ? (opening ? SoundEvents.BARREL_OPEN : SoundEvents.BARREL_CLOSE)
            : (opening ? SoundEvents.CHEST_OPEN : SoundEvents.CHEST_CLOSE);
        Vec3 pos = this.ship.slotWorldPosition(this.slot);
        this.ship.level().playSound(null, pos.x, pos.y, pos.z, sound, SoundSource.BLOCKS, 0.5F, 0.9F + this.ship.level().random.nextFloat() * 0.1F);
    }

    public boolean stillValid(Player player) {
        return this.ship.isAlive() && this.ship.holds.get(this.slot) == this && player.distanceToSqr(this.ship.slotWorldPosition(this.slot)) <= 64.0;
    }

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Facing", this.facing);
        tag.put("fitting", this.fitting.saveOptional(ship.registryAccess()));
        NonNullList<ItemStack> items = NonNullList.withSize(this.getContainerSize(), ItemStack.EMPTY);

        for (int i = 0; i < items.size(); i++) {
            items.set(i, this.getItem(i));
        }

        ContainerHelper.saveAllItems(tag, items, ship.registryAccess());
        return tag;
    }

    static CargoHold load(AbstractVehicle ship, int slot, CompoundTag tag) {
        ItemStack fitting = com.yab1oko.yblkships.ShipStacks.read(ship.registryAccess(), tag.getCompound("fitting"));
        if (!accepts(fitting)) {
            return null;
        } else {
            CargoHold hold = new CargoHold(ship, slot, fitting);
            hold.facing = tag.getInt("Facing") & 3;
            NonNullList<ItemStack> items = NonNullList.withSize(hold.getContainerSize(), ItemStack.EMPTY);
            com.yab1oko.yblkships.ShipStacks.loadCargo(tag, items, ship.registryAccess());

            for (int i = 0; i < items.size(); i++) {
                hold.setItem(i, (ItemStack)items.get(i));
            }

            return hold;
        }
    }

    void wreck() {
        if (!com.yab1oko.yblkships.drakkar.WreckChest.salvage(ship, fitting, this)) drop(true);
    }

    void drop(boolean dropFitting) {
        Vec3 pos = this.ship.slotWorldPosition(this.slot);
        Containers.dropContents(this.ship.level(), BlockPos.containing(pos), this);
        if (dropFitting) {
            this.ship.spawnAtLocation(this.fitting.copy());
        }
    }
}
