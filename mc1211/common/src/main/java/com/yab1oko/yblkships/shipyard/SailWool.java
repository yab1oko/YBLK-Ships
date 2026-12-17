package com.yab1oko.yblkships.shipyard;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;

public final class SailWool {
    private static final Map<DyeColor, Item> WOOL = new EnumMap<>(DyeColor.class);
    private static final Map<Item, DyeColor> COLORS = new HashMap<>();

    private SailWool() {
    }

    public static Item item(DyeColor color) {
        return WOOL.get(color);
    }

    public static DyeColor color(Item wool) {
        return COLORS.getOrDefault(wool, DyeColor.WHITE);
    }

    public static boolean accepts(Item held, Item selected, boolean first) {
        return COLORS.containsKey(held) && (first || held == selected);
    }

    static {
        for (DyeColor color : DyeColor.values()) {
            Item wool = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("minecraft", color.getName() + "_wool"));
            WOOL.put(color, wool);
            COLORS.put(wool, color);
        }
    }
}
