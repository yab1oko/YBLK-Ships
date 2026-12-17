package com.yab1oko.yblkships.drakkar;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("yblk_ships")
@PrefixGameTestTemplate(false)
public final class CaptainTests {
    @GameTest(template="water_test", timeoutTicks=500)
    public static void captainVoyages(GameTestHelper h) {
        CaptainVoyages.run(h, profile -> FakePlayerFactory.get(h.getLevel(),profile));
    }

    @GameTest(template="water_test", timeoutTicks=2900, batch="fleetpassage")
    public static void fleetPassage(GameTestHelper h) {
        FleetPassage.run(h, profile -> FakePlayerFactory.get(h.getLevel(),profile));
    }

    @GameTest(template="water_test", timeoutTicks=2900, batch="mixedfleet")
    public static void mixedFleet(GameTestHelper h) {
        MixedFleet.run(h, profile -> FakePlayerFactory.get(h.getLevel(),profile));
    }

    @GameTest(template="water_test", timeoutTicks=500, batch="seats")
    public static void seats(GameTestHelper h) {
        PortTrials.seats(h, profile -> FakePlayerFactory.get(h.getLevel(),profile));
    }

    @GameTest(template="water_test", timeoutTicks=500, batch="port")
    public static void port(GameTestHelper h) {
        PortTrials.port(h, profile -> FakePlayerFactory.get(h.getLevel(),profile));
    }

    @GameTest(template="water_test", timeoutTicks=500, batch="encounter")
    public static void encounter(GameTestHelper h) { EncounterTrial.run(h); }

    @GameTest(template="water_test", timeoutTicks=500, batch="deckOrders")
    public static void deckOrders(GameTestHelper h) { DeckOrdersTrial.run(h); }

    @GameTest(template="water_test", timeoutTicks=500, batch="escort")
    public static void escort(GameTestHelper h) { PortTrials.escort(h); }

    @GameTest(template="water_test", timeoutTicks=580, batch="naval")
    public static void naval(GameTestHelper h) { FactionTrial.run(h); }

    @GameTest(template="water_test", timeoutTicks=40, batch="arrows")
    public static void arrows(GameTestHelper h) { FactionTrial.arrows(h); }

    @GameTest(template="water_test", timeoutTicks=40, batch="motion")
    public static void motion(GameTestHelper h) { FactionTrial.motion(h); }
}
