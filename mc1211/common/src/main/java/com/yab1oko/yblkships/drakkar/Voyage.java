package com.yab1oko.yblkships.drakkar;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

final class Voyage {
    static void award(Player player, String id) {
        if (player instanceof ServerPlayer server) {
            var entry = server.getServer().getAdvancements().get(ResourceLocation.fromNamespaceAndPath("yblk_ships", id));
            if (entry != null) server.getAdvancements().award(entry, "done");
        }
    }
}
