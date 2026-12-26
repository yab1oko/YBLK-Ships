package com.yab1oko.yblkships.gametest;

import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.minecraft.world.InteractionHand;
import com.yab1oko.yblkships.drakkar.ShipBay;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.phys.AABB;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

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
        var player=h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        player.getAbilities().instabuild=false;
        player.getAbilities().mayBuild=true;
        var cannon=(com.yab1oko.yblkships.common.entity.CannonEntity)
            net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.get(
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("yblk_ships","cannon")).create(level);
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

    @GameTest(template = "water_test", batch = "release_packedShulker")
    public static void packedShulker(GameTestHelper h) {
        var level = h.getLevel();
        var ship = com.yab1oko.yblkships.common.entity.YblkShipsEntities.DINGHY.get().create(level);
        var pos = h.absolutePos(new BlockPos(4, 12, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ());
        var bay = new ShipBay(ship);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var contents = NonNullList.withSize(27, ItemStack.EMPTY);
        contents.set(8, new ItemStack(Items.DIAMOND, 3));
        var box = new ItemStack(Items.BLUE_SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        box.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Tools"));
        h.assertTrue(bay.install(player, box) && box.isEmpty(), "Installed box remained in hand");
        h.assertTrue(bay.cargo.getItem(8).getCount() == 3, "Missing contents");
        var restored = new ShipBay(ship);
        restored.load(bay.save());
        restored.drop(false);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2.0));
        h.assertTrue(drops.size() == 1, "Expected exactly one packed shulker");
        var dropped = drops.get(0).getItem();
        h.assertTrue(dropped.is(Items.BLUE_SHULKER_BOX) && "Tools".equals(dropped.getHoverName().getString()), "Shulker changed");
        contents.clear();
        dropped.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(contents);
        h.assertTrue(contents.get(8).is(Items.DIAMOND) && contents.get(8).getCount() == 3, "Shulker slot changed");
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
        ShipyardCheck.run(helper, FakePlayerFactory.getMinecraft(helper.getLevel()), true, (ship, player) -> ship.interact(player, InteractionHand.MAIN_HAND));
    }
}
