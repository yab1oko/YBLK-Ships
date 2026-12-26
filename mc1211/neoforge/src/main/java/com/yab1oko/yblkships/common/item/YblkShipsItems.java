package com.yab1oko.yblkships.common.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.Registries;


public final class YblkShipsItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, "yblk_ships");
    public static final java.util.function.Supplier<Item> BARNACLE;
    public static final java.util.function.Supplier<Item> BARNACLE_CLUSTER;
    public static final java.util.function.Supplier<Item> CANNONBALL;
    public static final java.util.function.Supplier<Item> CANNON;
    public static final java.util.function.Supplier<Item> SHIPWRIGHT_HAMMER;
    public static final java.util.function.Supplier<Item> SHIPWRIGHT_BOOK;
    public static final java.util.function.Supplier<Item> SHIP_WHEEL;
    public static final java.util.function.Supplier<Item> OAR;
    public static final java.util.function.Supplier<Item> ANCHOR;

    static {
        BARNACLE = ITEMS.register("barnacle", () -> new Item(new Properties()));
        BARNACLE_CLUSTER = ITEMS.register("barnacle_cluster", () -> new Item(new Properties()));
        CANNONBALL = ITEMS.register("cannonball", () -> new Item(new Properties().stacksTo(16)));
        CANNON = ITEMS.register("cannon", () -> new CannonItem(new Properties().stacksTo(1)));
        SHIPWRIGHT_HAMMER = ITEMS.register("shipwright_hammer", () -> new Item(new Properties().stacksTo(1)));
        SHIPWRIGHT_BOOK = ITEMS.register("shipwright_book", com.yab1oko.yblkships.shipyard.PlanBook::new);
        SHIP_WHEEL = ITEMS.register("ship_wheel", () -> new Item(new Properties().stacksTo(1)));
        OAR = ITEMS.register("oar", () -> new Item(new Properties().stacksTo(1)));
        ANCHOR = ITEMS.register("anchor", () -> new Item(new Properties().stacksTo(1)));
    }
}
