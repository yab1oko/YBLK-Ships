package com.yab1oko.yblkships.commands;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.saveddata.SavedData;

public final class CrewManifest extends SavedData {
    private static final String OWNER = "yblk_ships.crew_of.";
    private final Map<UUID, Set<UUID>> crews = new HashMap<>();

    private static CrewManifest get(ServerLevel sea) {
        return (CrewManifest)sea.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(CrewManifest::new,(tag,registry)->CrewManifest.load(tag),null), "yblk_ships_crew");
    }

    private static CrewManifest load(CompoundTag root) {
        CrewManifest data = new CrewManifest();

        for (String id : root.getAllKeys()) {
            HashSet<UUID> roster = new HashSet<>();

            for (Tag value : root.getList(id, 11)) {
                roster.add(NbtUtils.loadUUID(value));
            }

            data.crews.put(UUID.fromString(id), roster);
        }

        return data;
    }

    public CompoundTag save(CompoundTag compoundTag, net.minecraft.core.HolderLookup.Provider registries) {
        this.crews.forEach((id, roster) -> {
            ListTag entries = new ListTag();
            roster.forEach(member -> entries.add(NbtUtils.createUUID(member)));
            compoundTag.put(id.toString(), entries);
        });
        return compoundTag;
    }

    public static void board(ServerLevel sea, Entity ship, Entity mob) {
        mob.addTag("yblk_ships.crew_of." + ship.getUUID());
        CrewManifest data = get(sea);
        if (data.crews.computeIfAbsent(ship.getUUID(), id -> new HashSet<>()).add(mob.getUUID())) {
            data.setDirty();
        }
    }

    public static void died(Entity mob) {
        if (mob.level() instanceof ServerLevel sea) {
            for (String tag : mob.getTags()) {
                if (tag.startsWith("yblk_ships.crew_of.")) {
                    CrewManifest data = get(sea);

                    try {
                        Set<UUID> roster = data.crews.get(UUID.fromString(tag.substring("yblk_ships.crew_of.".length())));
                        if (roster != null && roster.remove(mob.getUUID())) {
                            data.setDirty();
                        }
                    } catch (IllegalArgumentException var6) {
                    }
                }
            }
        }
    }

    public static boolean lost(ServerLevel sea, Entity ship) {
        Set<UUID> roster = get(sea).crews.get(ship.getUUID());
        return roster != null && roster.isEmpty();
    }

    public static void forget(Entity ship) {
        if (ship.level() instanceof ServerLevel sea && get(sea).crews.remove(ship.getUUID()) != null) {
            get(sea).setDirty();
        }
    }
}
