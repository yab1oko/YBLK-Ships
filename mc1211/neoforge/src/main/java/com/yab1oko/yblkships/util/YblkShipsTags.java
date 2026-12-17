package com.yab1oko.yblkships.util;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.Structure;

public final class YblkShipsTags {
    public static final class Blocks {
        public static final TagKey<Block> PLANTS_THAT_GET_MOWED = create("plants_that_get_mowed");
        public static final TagKey<Block> WOODEN_WATERCRAFT_FRAMES = create("wooden_watercraft_frames");

        private static TagKey<Block> create(String id) {
            return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("yblk_ships", id));
        }
    }

    public static final class Entities {
        public static final TagKey<EntityType<?>> SLOOPS = create("sloops");
        public static final TagKey<EntityType<?>> ROWBOATS = create("rowboats");
        public static final TagKey<EntityType<?>> VEHICLE_HELPERS = create("vehicle_helpers");
        public static final TagKey<EntityType<?>> COMPARTMENTS = create("compartments");

        public static TagKey<EntityType<?>> create(String id) {
            return TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath("yblk_ships", id));
        }
    }

    public static final class Items {
        public static final TagKey<Item> CRAFTING_TABLES = create("crafting_tables");
        public static final TagKey<Item> SHULKER_BOXES = create("shulker_boxes");
        public static final TagKey<Item> CAN_PLACE_IN_COMPARTMENTS = create("can_place_in_compartments");
        public static final TagKey<Item> ICEBREAKER_UPGRADES = create("icebreaker_upgrades");

        public static TagKey<Item> create(String id) {
            return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("yblk_ships", id));
        }
    }

    public static final class Structures {
        public static final TagKey<Structure> UNFINISHED_SLOOP = create("unfinished_sloop");
        public static final TagKey<Structure> UNFINISHED_ROWBOAT = create("unfinished_rowboat");

        public static TagKey<Structure> create(String id) {
            return TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("yblk_ships", id));
        }
    }
}
