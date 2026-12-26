package com.yab1oko.yblkships.gametest;

import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraft.world.InteractionHand;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("yblk_ships")
@PrefixGameTestTemplate(false)
public final class ReleaseTests {
    @GameTest(template="water_test", batch="deckCollision")
    public static void deckCollision(GameTestHelper h) {
        DeckCollisionCheck.run(h);
    }

    @GameTest(template="water_test",batch="fieldCharge")
    public static void fieldCharge(GameTestHelper h) {
        var level=h.getLevel();
        var player=h.makeMockPlayer();
        player.getAbilities().instabuild=false;
        player.getAbilities().mayBuild=true;
        var cannon=(com.yab1oko.yblkships.common.entity.CannonEntity)
            net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(
                new net.minecraft.resources.ResourceLocation("yblk_ships","cannon")).create(level);
        cannon.setPos(player.position());
        h.assertTrue(player.startRiding(cannon),"Cannot occupy stationary cannon");
        var powder=net.minecraft.world.item.Items.GUNPOWDER;
        player.getInventory().add(new net.minecraft.world.item.ItemStack(powder,4));
        int action=com.yab1oko.yblkships.drakkar.ShipHardware.GUN_POWDER;
        var slow=new com.yab1oko.yblkships.common.entity.CannonballEntity(cannon);
        for (int i=0;i<4;i++) cannon.gunCommand(player,action,1);
        h.assertTrue(cannon.powder()==3 && player.getInventory().countItem(powder)==1,"Charge cap or cost");
        var fast=new com.yab1oko.yblkships.common.entity.CannonballEntity(cannon);
        h.assertTrue(fast.getDeltaMovement().length()>slow.getDeltaMovement().length()+.5,"Charge ignored");
        cannon.gunCommand(player,action,-1);
        h.assertTrue(cannon.powder()==2 && player.getInventory().countItem(powder)==2,"Refund powder");
        cannon.aim(player, 17, -12535);
        player.stopRiding();
        cannon.aim(player, 0, 0);
        cannon.load(cannon.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
        h.assertTrue(cannon.powder()==2,"Lost charge on reload");
        h.assertTrue(cannon.getXRot()==-17 && Math.abs(cannon.getYRot()+125.35F)<.01F, "Lost aim on reload");
        h.succeed();
    }

    @GameTest(template = "water_test", batch = "release_detachedMenus")
    public static void detachedMenus(GameTestHelper h) {
        ReleaseCheck.detachedMenus(h);
    }

    @GameTest(template = "water_test", batch = "release_buildPermissions")
    public static void buildPermissions(GameTestHelper h) {
        ReleaseCheck.buildPermissions(h);
    }

    @GameTest(template = "water_test", batch = "release_plans")
    public static void plans(GameTestHelper h) {
        ReleaseCheck.plansAndSalvage(h);
    }

    @GameTest(template = "water_test", batch = "release_drops")
    public static void drops(GameTestHelper h) {
        ReleaseCheck.drops(h);
    }

    @GameTest(template = "water_test", batch = "release_shipyardCosts")
    public static void shipyardCosts(GameTestHelper h) {
        ReleaseCheck.shipyardCosts(h);
    }

    @GameTest(
        template = "harbour",
        batch = "smallCraftSeats"
    )
    public static void smallCraftSeats(GameTestHelper h) {
        SmallCraftCheck.run(h, FakePlayerFactory.getMinecraft(h.getLevel()));
    }

    @GameTest(
        template = "water_test",
        batch = "brigWaterline"
    )
    public static void brigLaunchWaterline(GameTestHelper helper) {
        ShipyardCheck.brigLaunchWaterline(helper, FakePlayerFactory.getMinecraft(helper.getLevel()));
    }

    @GameTest(
        template = "water_test",
        batch = "drakkar"
    )
    public static void buildDrakkar(GameTestHelper helper) {
        DrakkarCheck.run(helper, FakePlayerFactory.getMinecraft(helper.getLevel()));
    }

    @GameTest(
        template = "water_test",
        batch = "launchFitting"
    )
    public static void fishingLaunch(GameTestHelper helper) {
        ShipyardCheck.fishingLaunch(helper, FakePlayerFactory.getMinecraft(helper.getLevel()));
    }

    @GameTest(
        template = "water_test",
        batch = "shipyardRowboat"
    )
    public static void assembleAndPaintRowboat(GameTestHelper helper) {
        ShipyardCheck.run(helper, FakePlayerFactory.getMinecraft(helper.getLevel()), false, (ship, player) -> {});
    }

    @GameTest(
        template = "water_test",
        batch = "shipyardSloop"
    )
    public static void assembleAndPaintSloop(GameTestHelper helper) {
        // At the edge of the test grid the structure can load before its entities are queryable.
        var chunk = new net.minecraft.world.level.ChunkPos(helper.absolutePos(new net.minecraft.core.BlockPos(2, 3, 2)));
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(helper.getLevel().areEntitiesLoaded(chunk.toLong()), "Sloop test chunk unavailable");
            ShipyardCheck.run(helper, FakePlayerFactory.getMinecraft(helper.getLevel()), true,
                (ship, player) -> ship.interact(player, InteractionHand.MAIN_HAND));
        });
    }
}
