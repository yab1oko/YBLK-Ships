package com.yab1oko.yblkships.drakkar;

import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.BlastFurnaceMenu;
import net.minecraft.world.inventory.BrewingStandMenu;
import net.minecraft.world.inventory.CartographyTableMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.GrindstoneMenu;
import net.minecraft.world.inventory.LoomMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.inventory.SmokerMenu;
import net.minecraft.world.inventory.StonecutterMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ShulkerBoxBlock;

public final class ShipFittings {
    public static boolean isShulker(ItemStack stack) {
        return stack.getItem() instanceof BlockItem block && block.getBlock() instanceof ShulkerBoxBlock;
    }

    public static boolean craftingTable(ItemStack stack) {
        return stack.is(Items.CRAFTING_TABLE) || stack.is(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("yblk_ships", "crafting_tables")));
    }

    public static boolean supported(ItemStack stack) {
        return ShipFurnace.supported(stack)
            || isShulker(stack)
            || stack.is(Items.CHEST)
            || stack.is(Items.BARREL)
            || stack.is(Items.ENDER_CHEST)
            || craftingTable(stack)
            || stack.is(Items.JUKEBOX)
            || stack.is(Items.STONECUTTER)
            || stack.is(Items.LOOM)
            || stack.is(Items.CARTOGRAPHY_TABLE)
            || stack.is(Items.GRINDSTONE)
            || stack.is(Items.SMITHING_TABLE)
            || stack.is(Items.BREWING_STAND)
            || stack.is(Items.NOTE_BLOCK);
    }

    static ContainerLevelAccess levelAccess(Entity ship) {
        return new ContainerLevelAccess() {
            public <T> Optional<T> evaluate(BiFunction<Level, BlockPos, T> levelPosConsumer) {
                return Optional.ofNullable(levelPosConsumer.apply(ship.level(), ship.blockPosition()));
            }
        };
    }

    static void open(Entity ship, Player player, ItemStack fitting, SimpleContainer cargo, ShipFurnace furnace, ContainerData brewing) {
        ContainerLevelAccess access = levelAccess(ship);
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> {
            if (fitting.is(Items.BREWING_STAND)) {
                return new BrewingStandMenu(id, inv, cargo, brewing);
            } else if (fitting.is(Items.FURNACE)) {
                return new FurnaceMenu(id, inv, furnace, furnace.progress);
            } else if (fitting.is(Items.SMOKER)) {
                return new SmokerMenu(id, inv, furnace, furnace.progress);
            } else if (fitting.is(Items.BLAST_FURNACE)) {
                return new BlastFurnaceMenu(id, inv, furnace, furnace.progress);
            } else if (isShulker(fitting)) {
                return new ShulkerBoxMenu(id, inv, cargo);
            } else if (fitting.is(Items.ENDER_CHEST)) {
                cargo.startOpen(p);
                return new ChestMenu(MenuType.GENERIC_9x3, id, inv, p.getEnderChestInventory(), 3) {
                    public void removed(Player player) {
                        super.removed(player);
                        cargo.stopOpen(player);
                    }

                    public boolean stillValid(Player player) {
                        return cargo.stillValid(player);
                    }
                };
            } else if (craftingTable(fitting)) {
                return new CraftingMenu(id, inv, access) {
                    public boolean stillValid(Player player) {
                        return cargo.stillValid(player);
                    }
                };
            } else if (fitting.is(Items.STONECUTTER)) {
                return new StonecutterMenu(id, inv, access) {
                    public boolean stillValid(Player player) {
                        return cargo.stillValid(player);
                    }
                };
            } else if (fitting.is(Items.LOOM)) {
                return new LoomMenu(id, inv, access) {
                    public boolean stillValid(Player player) {
                        return cargo.stillValid(player);
                    }
                };
            } else if (fitting.is(Items.CARTOGRAPHY_TABLE)) {
                return new CartographyTableMenu(id, inv, access) {
                    public boolean stillValid(Player player) {
                        return cargo.stillValid(player);
                    }
                };
            } else if (fitting.is(Items.GRINDSTONE)) {
                return new GrindstoneMenu(id, inv, access) {
                    public boolean stillValid(Player player) {
                        return cargo.stillValid(player);
                    }
                };
            } else {
                return (AbstractContainerMenu)(fitting.is(Items.SMITHING_TABLE) ? new SmithingMenu(id, inv, access) {
                    public boolean stillValid(Player player) {
                        return cargo.stillValid(player);
                    }
                } : ChestMenu.threeRows(id, inv, cargo));
            }
        }, fitting.getHoverName()));
    }
}
