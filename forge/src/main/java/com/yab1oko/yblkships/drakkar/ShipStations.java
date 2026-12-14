package com.yab1oko.yblkships.drakkar;

import java.util.function.Predicate;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

final class ShipStations {
    private ShipStations() {
    }

    static boolean accepts(ItemStack stack) {
        return ShipFittings.supported(stack);
    }

    static void open(WoodenShip ship, int slot, Player player, SimpleContainer storage, ItemStack block, Predicate<Player> valid) {
        ContainerLevelAccess access = ShipFittings.levelAccess(ship);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> {
            if (ShipFurnace.supported(block)) {
                ShipFurnace oven = ship.oven(slot, block);
                if (block.is(Items.SMOKER)) {
                    return new SmokerMenu(id, inv, oven, oven.progress) {
                        public boolean stillValid(Player viewer) {
                            return valid.test(viewer);
                        }
                    };
                } else {
                    return (AbstractContainerMenu)(block.is(Items.BLAST_FURNACE) ? new BlastFurnaceMenu(id, inv, oven, oven.progress) {
                        public boolean stillValid(Player viewer) {
                            return valid.test(viewer);
                        }
                    } : new FurnaceMenu(id, inv, oven, oven.progress) {
                        public boolean stillValid(Player viewer) {
                            return valid.test(viewer);
                        }
                    });
                }
            } else if (ShipFittings.craftingTable(block)) {
                return new CraftingMenu(id, inv, access) {
                    public boolean stillValid(Player viewer) {
                        return valid.test(viewer);
                    }
                };
            } else if (block.is(Items.STONECUTTER)) {
                return new StonecutterMenu(id, inv, access) {
                    public boolean stillValid(Player viewer) {
                        return valid.test(viewer);
                    }
                };
            } else if (block.is(Items.LOOM)) {
                return new LoomMenu(id, inv, access) {
                    public boolean stillValid(Player viewer) {
                        return valid.test(viewer);
                    }
                };
            } else {
                return (AbstractContainerMenu)(block.is(Items.CARTOGRAPHY_TABLE) ? new CartographyTableMenu(id, inv, access) {
                    public boolean stillValid(Player viewer) {
                        return valid.test(viewer);
                    }
                } : new ChestMenu(MenuType.GENERIC_9x3, id, inv, storage, 3) {
                    public boolean stillValid(Player viewer) {
                        return valid.test(viewer);
                    }
                });
            }
        }, block.getHoverName()));
    }
}
