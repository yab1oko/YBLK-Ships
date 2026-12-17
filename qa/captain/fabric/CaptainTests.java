package com.yab1oko.yblkships.drakkar;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;

public final class CaptainTests implements FabricGameTest {
    @GameTest(template="yblk_ships:water_test", timeoutTicks=500)
    public void captainVoyages(GameTestHelper h) {
        // Fabric FakePlayer explicitly returns false from startRiding.
        CaptainVoyages.run(h, profile -> {
            var server = h.getLevel().getServer();
            var player = new ServerPlayer(server,h.getLevel(),profile);
            player.connection = new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),player);
            return player;
        });
    }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=2900, batch="fleetpassage")
    public void fleetPassage(GameTestHelper h) {
        // Fabric FakePlayer explicitly returns false from startRiding.
        FleetPassage.run(h, profile -> {
            var server = h.getLevel().getServer();
            var player = new ServerPlayer(server,h.getLevel(),profile);
            player.connection = new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),player);
            return player;
        });
    }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=2900, batch="mixedfleet")
    public void mixedFleet(GameTestHelper h) {
        // Fabric FakePlayer explicitly returns false from startRiding.
        MixedFleet.run(h, profile -> {
            var server = h.getLevel().getServer();
            var player = new ServerPlayer(server,h.getLevel(),profile);
            player.connection = new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),player);
            return player;
        });
    }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=500, batch="seats")
    public void seats(GameTestHelper h) {
        // Fabric FakePlayer explicitly returns false from startRiding.
        PortTrials.seats(h, profile -> {
            var server = h.getLevel().getServer();
            var player = new ServerPlayer(server,h.getLevel(),profile);
            player.connection = new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),player);
            return player;
        });
    }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=500, batch="port")
    public void port(GameTestHelper h) {
        // Fabric FakePlayer explicitly returns false from startRiding.
        PortTrials.port(h, profile -> {
            var server = h.getLevel().getServer();
            var player = new ServerPlayer(server,h.getLevel(),profile);
            player.connection = new ServerGamePacketListenerImpl(server,new Connection(PacketFlow.SERVERBOUND),player);
            return player;
        });
    }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=500, batch="encounter")
    public void encounter(GameTestHelper h) { EncounterTrial.run(h); }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=500, batch="deckOrders")
    public void deckOrders(GameTestHelper h) { DeckOrdersTrial.run(h); }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=500, batch="escort")
    public void escort(GameTestHelper h) { PortTrials.escort(h); }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=580, batch="naval")
    public void naval(GameTestHelper h) { FactionTrial.run(h); }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=40, batch="arrows")
    public void arrows(GameTestHelper h) { FactionTrial.arrows(h); }

    @GameTest(template="yblk_ships:water_test", timeoutTicks=40, batch="motion")
    public void motion(GameTestHelper h) { FactionTrial.motion(h); }
}
