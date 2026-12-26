package com.yab1oko.yblkships.common.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.Properties;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class YblkShipsItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "yblk_ships");
    public static final RegistryObject<Item> BARNACLE;
    public static final RegistryObject<Item> BARNACLE_CLUSTER;
    public static final RegistryObject<Item> CANNONBALL;
    public static final RegistryObject<Item> CANNON;
    public static final RegistryObject<Item> SHIPWRIGHT_HAMMER;
    public static final RegistryObject<Item> SHIPWRIGHT_BOOK;
    public static final RegistryObject<Item> SHIP_WHEEL;
    public static final RegistryObject<Item> OAR;
    public static final RegistryObject<Item> ANCHOR;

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
