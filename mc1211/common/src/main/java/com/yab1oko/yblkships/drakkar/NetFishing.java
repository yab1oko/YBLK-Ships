package com.yab1oko.yblkships.drakkar;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Bucketable;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.Salmon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;

public final class NetFishing {
    public static final int CAPACITY = 6;
    private static final ResourceLocation AQUACULTURE = ResourceLocation.fromNamespaceAndPath("aquaculture", "gameplay/fishing/fish");

    private static final ResourceLocation WRASSE = ResourceLocation.fromNamespaceAndPath("hybrid_aquatic", "wrasse");
    private static final ResourceLocation SHEEPSHEAD = ResourceLocation.fromNamespaceAndPath("hybrid_aquatic", "sheepshead_wrasse");

    public static ResourceLocation modelId(ResourceLocation item) {
        return SHEEPSHEAD.equals(item) ? WRASSE : item;
    }

    public static boolean extraFish(ResourceLocation id) {
        return switch (id.getNamespace()) {
            case "upgrade_aquatic", "hybrid_aquatic", "tide" -> true;
            default -> false;
        };
    }

    // Some mods implement their fish as AgeableMob or WaterAnimal, outside AbstractFish.
    // Require a matching fish item as well, so other aquatic mobs cannot enter the net.
    public static boolean catchable(Mob mob) {
        if (!mob.isAlive() || mob.hasCustomName() || !mob.isInWater() || mob.isPassenger()
                || mob.isLeashed() || mob instanceof Bucketable fish && fish.fromBucket()) return false;
        if (mob instanceof AbstractFish) return true;
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType());
        return extraFish(id) && !mob.isPersistenceRequired() && swimmer(mob).is(ItemTags.FISHES);
    }

    public static ItemStack swimmer(Mob fish) {
        var id = BuiltInRegistries.ENTITY_TYPE.getKey(fish.getType());
        if (fish instanceof Salmon && !extraFish(id)) return new ItemStack(Items.SALMON);
        return new ItemStack(BuiltInRegistries.ITEM.get(WRASSE.equals(id) ? SHEEPSHEAD : id));
    }

    // Only ordinary surface species are random catches. Special fish still require a live encounter.
    private static final String[] FRESH = {
        "upgrade_aquatic:perch", "upgrade_aquatic:pike", "hybrid_aquatic:carp", "hybrid_aquatic:trout",
        "tide:bluegill", "tide:carp", "tide:yellow_perch", "tide:brook_trout", "tide:sturgeon"
    };
    private static final String[] SEA = {
        "hybrid_aquatic:herring", "hybrid_aquatic:mackerel", "hybrid_aquatic:sea_bass",
        "tide:anchovy", "tide:tuna", "tide:mackerel", "tide:ocean_perch", "tide:flounder"
    };
    private static final String[] REEF = {
        "upgrade_aquatic:lionfish", "hybrid_aquatic:clownfish", "hybrid_aquatic:sheepshead_wrasse",
        "hybrid_aquatic:parrotfish", "hybrid_aquatic:triggerfish", "tide:angelfish", "tide:red_snapper"
    };

    private static ItemStack regionalFish(ServerLevel sea, BlockPos pos) {
        var biome = sea.getBiome(pos);
        String[] pool = !biome.is(BiomeTags.IS_OCEAN) ? FRESH :
            biome.is(Biomes.WARM_OCEAN) || biome.is(Biomes.LUKEWARM_OCEAN) || biome.is(Biomes.DEEP_LUKEWARM_OCEAN)
                ? REEF : SEA;
        ItemStack pick = ItemStack.EMPTY;
        int available = 0;
        for (String name : pool) {
            var id = ResourceLocation.parse(name);
            if (!BuiltInRegistries.ITEM.containsKey(id) || !BuiltInRegistries.ENTITY_TYPE.containsKey(modelId(id))) continue;
            var stack = new ItemStack(BuiltInRegistries.ITEM.get(id));
            if (allowed(sea,pos,stack) && sea.random.nextInt(++available)==0) pick = stack;
        }
        return pick;
    }

    public static boolean allowed(ServerLevel sea, BlockPos pos, ItemStack stack) {
        if (stack.isEmpty() || !stack.is(ItemTags.FISHES)) return false;
        if (!stack.is(Items.PUFFERFISH) && !stack.is(Items.TROPICAL_FISH)) return true;
        var biome = sea.getBiome(pos);
        return biome.is(Biomes.WARM_OCEAN) || biome.is(Biomes.LUKEWARM_OCEAN)
            || biome.is(Biomes.DEEP_LUKEWARM_OCEAN)
            || biome.value().getBaseTemperature() >= .85F;
    }

    public static ItemStack roll(ServerLevel sea, BlockPos pos, LootParams params) {
        if (sea.random.nextInt(3)==0) {
            var regional = regionalFish(sea,pos);
            if (!regional.isEmpty()) return regional;
        }
        var tables = sea.getServer().reloadableRegistries();
        if (sea.random.nextBoolean()) {
            var extra = tables.getLootTable(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,AQUACULTURE));
            if (extra != LootTable.EMPTY)
                for (var item : extra.getRandomItems(params))
                    if (allowed(sea, pos, item)) return item.copyWithCount(1);
        }
        for (var item : tables.getLootTable(BuiltInLootTables.FISHING_FISH).getRandomItems(params)) {
            if (allowed(sea, pos, item)) return item.copyWithCount(1);
            if (item.is(Items.TROPICAL_FISH) || item.is(Items.PUFFERFISH))
                return new ItemStack(sea.random.nextBoolean() ? Items.COD : Items.SALMON);
        }
        return ItemStack.EMPTY;
    }
}
