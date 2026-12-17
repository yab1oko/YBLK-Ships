package com.yab1oko.yblkships.shipyard;

import java.util.WeakHashMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

public final class DeckWork {
    private static final WeakHashMap<Player, DeckWork.Gesture> ACTIVE = new WeakHashMap<>();

    public interface HaulSender {
        void send(ServerPlayer player, InteractionHand hand, int station);
    }

    public static HaulSender broadcastHaul = (player, hand, station) -> {};

    public static void haul(Player player, InteractionHand hand, net.minecraft.world.entity.Entity station) {
        if (player instanceof ServerPlayer crew && station != null) broadcastHaul.send(crew, hand, station.getId());
        begin(player, hand, true);
    }

    private DeckWork() {
    }

    public static void begin(Player player, InteractionHand hand, boolean haul) {
        if (!player.level().isClientSide) {
            player.swing(hand, true);
            ACTIVE.put(player, new DeckWork.Gesture(player.level().getGameTime(), hand, haul));
        }
    }

    public static void tick(ServerLevel level) {
        for (ServerPlayer player : level.players()) {
            com.yab1oko.yblkships.drakkar.ShipRepair.tick(player);
            DeckWork.Gesture action = ACTIVE.get(player);
            if (action != null) {
                long age = level.getGameTime() - action.start();
                if (age == 6L) {
                    InteractionHand opposite = action.hand() == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                    player.swing(action.haul() ? opposite : action.hand(), true);
                }

                if (age >= 12L) {
                    if (action.haul() && age == 12L) {
                        player.swing(action.hand(), true);
                    }

                    ACTIVE.remove(player);
                }
            }
        }
    }

    private record Gesture(long start, InteractionHand hand, boolean haul) {
    }
}
