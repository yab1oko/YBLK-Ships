package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.util.VanillaWood;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** Oak is the reference material in the meshes. Preserve all unrelated fittings and cloth. */
final class ShipWood {
    private static final String ROOT = "textures/entity/wood/";
    private static final Map<VanillaWood, Map<ResourceLocation, ResourceLocation>> PALETTES = new EnumMap<>(VanillaWood.class);

    static {
        for (VanillaWood wood : VanillaWood.values()) {
            String name = wood.getSerializedName();
            String trunk = name + (wood == VanillaWood.BAMBOO ? "_block" : wood.withstandsLava() ? "_stem" : "_log");
            var palette = new java.util.HashMap<ResourceLocation, ResourceLocation>(Map.of(
                block("spruce_planks"), block(name + "_planks"),
                block("stripped_spruce_log"), block("stripped_" + trunk),
                block("stripped_dark_oak_log"), block("stripped_" + trunk),
                block("stripped_oak_log_top"), block("stripped_" + trunk + "_top"),
                block("oak_planks"), block(name + "_planks"),
                block("oak_log"), block(trunk),
                block("stripped_oak_log"), block("stripped_" + trunk),
                tile("oak", "soft"), tile(name, "soft"),
                tile("oak", "dark"), tile(name, "dark"),
                tile("oak", "deck"), tile(name, "deck")
            ));
            palette.put(block("stripped_spruce_log_top"), block("stripped_" + trunk + "_top"));
            for (String source : new String[]{"brig", "raider_brig", "spruce"}) {
                for (int panel=16; panel<=20; panel++)
                    palette.put(panel(source,panel),panel(name,panel));
            }
            PALETTES.put(wood, Map.copyOf(palette));
        }
    }

    private static ResourceLocation panel(String name, int id) {
        return ResourceLocation.tryParse("yblk_ships:textures/entity/watercraft/brig/" + name + "/" + id + ".png");
    }

    // Mean RGB of each hull's soft.png, sampled before lighting.
    static int grain(String name) {
        return switch(name) {
            case "acacia" -> 0xaf5e34;
            case "bamboo" -> 0xc9b454;
            case "birch" -> 0xc8b67e;
            case "cherry" -> 0xecbab4;
            case "crimson" -> 0x693349;
            case "dark_oak" -> 0x452d15;
            case "jungle" -> 0xa77854;
            case "mangrove" -> 0x7b3833;
            case "oak" -> 0xa98852;
            case "spruce" -> 0x785833;
            case "warped" -> 0x2d6d67;
            default -> 0xa98852;
        };
    }

    private static ResourceLocation block(String name) {
        return ResourceLocation.fromNamespaceAndPath("minecraft", "textures/block/" + name + ".png");
    }

    private static ResourceLocation tile(String species, String name) {
        return ResourceLocation.fromNamespaceAndPath("yblk_ships", ROOT + species + "/" + name + ".png");
    }

    private static final ResourceLocation PLANKS = block("oak_planks");

    static ResourceLocation planks(VanillaWood wood) {
        return select(PLANKS, wood);
    }

    static VanillaWood of(net.minecraft.world.entity.Entity ship) {
        if (ship instanceof com.yab1oko.yblkships.drakkar.WoodenShip vessel) return vessel.wood();
        if (ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat) return boat.wood();
        return VanillaWood.OAK;
    }

    static ResourceLocation select(ResourceLocation original, VanillaWood wood) {
        return PALETTES.get(wood).getOrDefault(original, original);
    }
}
