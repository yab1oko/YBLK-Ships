package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.gametest.DeckCollisionCheck;
import com.yab1oko.yblkships.gametest.DrakkarCheck;
import com.yab1oko.yblkships.gametest.ReleaseCheck;
import com.yab1oko.yblkships.gametest.ShipyardCheck;
import com.yab1oko.yblkships.gametest.SmallCraftCheck;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;

public final class ReleaseTests implements FabricGameTest {
    @GameTest(template = "yblk_ships:water_test", batch = "deckCollision")
    public void deckCollision(GameTestHelper h) {
        DeckCollisionCheck.run(h);
    }

    @GameTest(template = "yblk_ships:water_test", batch = "release_detachedMenus")
    public void detachedMenus(GameTestHelper h) {
        ReleaseCheck.detachedMenus(h);
    }

    @GameTest(template = "yblk_ships:water_test", batch = "release_buildPermissions")
    public void buildPermissions(GameTestHelper h) {
        ReleaseCheck.buildPermissions(h);
    }

    @GameTest(template = "yblk_ships:water_test", batch = "release_plans")
    public void plans(GameTestHelper h) {
        ReleaseCheck.plansAndSalvage(h);
    }

    @GameTest(template = "yblk_ships:water_test", batch = "release_drops")
    public void drops(GameTestHelper h) {
        ReleaseCheck.drops(h);
    }

    @GameTest(template = "yblk_ships:water_test", batch = "release_shipyardCosts")
    public void shipyardCosts(GameTestHelper h) {
        ReleaseCheck.shipyardCosts(h);
    }

    @GameTest(
        template = "yblk_ships:water_test",
        batch = "smallCraftSeats"
    )
    public void smallCraftSeats(GameTestHelper h) {
        SmallCraftCheck.run(h, FakePlayer.get(h.getLevel()));
    }

    @GameTest(
        template = "yblk_ships:water_test",
        batch = "brigWaterline"
    )
    public void brigLaunchWaterline(GameTestHelper helper) {
        ShipyardCheck.brigLaunchWaterline(helper, FakePlayer.get(helper.getLevel()));
    }

    @GameTest(
        template = "yblk_ships:water_test",
        batch = "drakkar"
    )
    public void buildDrakkar(GameTestHelper helper) {
        DrakkarCheck.run(helper, FakePlayer.get(helper.getLevel()));
    }

    @GameTest(
        template = "yblk_ships:water_test",
        batch = "launchFitting"
    )
    public void fishingLaunch(GameTestHelper helper) {
        ShipyardCheck.fishingLaunch(helper, FakePlayer.get(helper.getLevel()));
    }

    @GameTest(
        template = "yblk_ships:water_test",
        batch = "shipyardRowboat"
    )
    public void assembleAndPaintRowboat(GameTestHelper helper) {
        ShipyardCheck.run(helper, FakePlayer.get(helper.getLevel()), false, (ship, player) -> {});
    }

    @GameTest(
        template = "yblk_ships:water_test",
        batch = "shipyardSloop"
    )
    public void assembleAndPaintSloop(GameTestHelper helper) {
        ShipyardCheck.run(helper, FakePlayer.get(helper.getLevel()), true, (ship, player) -> ship.interact(player, InteractionHand.MAIN_HAND));
    }
}
