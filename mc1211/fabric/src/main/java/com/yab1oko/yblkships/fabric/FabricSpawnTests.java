package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.gametest.RaiderCheck;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.shipyard.SloopBuild;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.List;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class FabricSpawnTests implements FabricGameTest {
    @GameTest(
        template = "yblk_ships:water_test",
        batch = "raiderOcean"
    )
    public void raiderOcean(GameTestHelper helper) {
        RaiderCheck.ocean(helper, l -> FabricShips.raidSloop.create(l), ship -> ship);
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void rowboat(GameTestHelper helper) {
        this.spawn(helper, "rowboat");
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void sloop(GameTestHelper helper) {
        this.spawn(helper, "sloop");
    }

    @GameTest(template = "yblk_ships:water_test")
    public void sailsOnlyAtRigging(GameTestHelper helper) {
        var ship = FabricShips.sailingSloop.create(helper.getLevel());
        var player = FakePlayer.get(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ship.useSlot(ship.bayCount(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(ship.sailSet() && !ship.jibSet(), "Main control selected the wrong sail");
        ship.useSlot(ship.bayCount() + 1, player, InteractionHand.MAIN_HAND);
        helper.assertTrue(ship.sailSet() && ship.jibSet(), "Jib control changed the mainsail");
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void finishSloop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SloopBuild frame = (SloopBuild)FabricShips.SLOOP_BUILDS.get(VanillaWood.OAK).create(level);
        BlockPos location = helper.absolutePos(new BlockPos(4, 1, 4));
        frame.moveTo(location.getX() + 0.5, location.getY(), location.getZ() + 0.5);
        level.addFreshEntity(frame);
        FakePlayer builder = FakePlayer.get(level);
        VanillaWood oak = VanillaWood.OAK;
        Item anchor = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor"));
        List<Item> stages = List.of(
            oak.getStrippedLog(),
            oak.getDeckItem(),
            oak.getStrippedLog(),
            oak.getStrippedLog(),
            oak.getStrippedLog(),
            Items.WHITE_WOOL,
            Items.WHITE_WOOL,
            oak.getRailing(),
            oak.getRailing(),
            anchor,
            Items.LEAD
        );
        int[] required = new int[]{8, 20, 6, 12, 8, 16, 8, 8, 8, 1, 8};

        for (int stage = 0; stage < stages.size(); stage++) {
            ItemStack supplies = new ItemStack((ItemLike)stages.get(stage), required[stage]);
            builder.setItemInHand(InteractionHand.MAIN_HAND, supplies);

            for (int i = 0; i < required[stage]; i++) {
                frame.interact(builder, InteractionHand.MAIN_HAND);
            }

            helper.assertTrue(supplies.isEmpty(), "Stage did not consume exact ingredients: " + stage);
        }

        List<YblkRowboat> finished = level.getEntitiesOfClass(YblkRowboat.class, new AABB(location).inflate(2.0), ship -> ship.sloop());
        helper.assertTrue(frame.isRemoved() && finished.size() == 1, "Construction did not produce one finished sloop");
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void spawnRejectsBlockedBow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos water = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        level.setBlockAndUpdate(water.offset(0, 1, 3), Blocks.STONE.defaultBlockState());
        FakePlayer player = FakePlayer.get(level);
        player.moveTo(water.getX() + 0.5, water.getY() + 5, water.getZ() + 0.5, 0.0F, 90.0F);
        String command = "yblkships spawn sloop";
        CommandSourceStack source = player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        int[] status = { -1 };
        level.getServer().getCommands().performPrefixedCommand(
                source.withCallback((success, value) -> status[0] = value), command);
        helper.assertTrue(status[0] == 0, "Bow intersects the wall");
        helper.assertTrue(level.getEntitiesOfClass(YblkRowboat.class, new AABB(water).inflate(2.0)).isEmpty(), "A blocked spawn left a ship behind");
        helper.succeed();
    }

    private void spawn(GameTestHelper helper, String hull) {
        ServerLevel level = helper.getLevel();
        BlockPos point = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlockAndUpdate(point, Blocks.WATER.defaultBlockState());
        FakePlayer player = FakePlayer.get(level);
        player.moveTo(point.getX() + 0.5, point.getY() + 5, point.getZ() + 0.5, 0.0F, 90.0F);
        CommandSourceStack source = player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        int[] status = { -1 };
        level.getServer().getCommands().performPrefixedCommand(
                source.withCallback((success, value) -> status[0] = value), "yblkships spawn " + hull);
        helper.assertTrue(status[0] == 1, "Could not spawn " + hull);
        List<YblkRowboat> result = level.getEntitiesOfClass(YblkRowboat.class, new AABB(point).inflate(2.0), ship -> ship.sloop() == hull.equals("sloop"));
        helper.assertTrue(result.size() == 1, "Incorrect number of ships");
        result.get(0).discard();
        helper.succeed();
    }
}
