package com.yab1oko.yblkships.fabric;

import java.util.ArrayList;
import java.util.Arrays;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.EndWorldTick;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.StartWorldTick;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.LoggerFactory;

public final class FabricFleetTests implements FabricGameTest {
    private static ServerLevel measuring;
    private static long start;
    private static long before;
    private static int count;
    private static final long[] samples = new long[400];
    private static boolean installed;

    @GameTest(
        template = "yblk_ships:water_test",
        timeoutTicks = 550,
        batch = "fleet"
    )
    public void eightSloops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));
        ArrayList<com.yab1oko.yblkships.rowboat.YblkRowboat> ships = new ArrayList<>();

        for (BlockPos pos : BlockPos.betweenClosed(origin, origin.offset(41, 1, 23))) {
            level.setBlock(pos, Blocks.WATER.defaultBlockState(), 2);
        }

        for (int i = 0; i < 8; i++) {
            var ship = FabricShips.sailingSloop.create(level);
            ship.moveTo(origin.getX() + 6 + i % 4 * 10, origin.getY() + 2, origin.getZ() + 6 + i / 4 * 12);
            level.addFreshEntity(ship);
            FakePlayer player = FakePlayer.get(level);
            InteractionHand hand = InteractionHand.MAIN_HAND;
            player.moveTo(ship.getX(), ship.getY(), ship.getZ());

            for (int slot = 1; slot < ship.bayCount(); slot++) {
                if (ship.fitting(slot).isEmpty()) {
                    player.setItemInHand(hand, new ItemStack(Items.CHEST));
                    helper.assertTrue(ship.useSlot(slot, player, hand).consumesAction(), "Failed to equip hold");
                }
                helper.assertTrue(!ship.fitting(slot).isEmpty(), "Empty hold " + slot);
            }
            ships.add(ship);
        }

        measuring = level;
        count = 0;
        before = 0L;
        start = level.getGameTime() + 100L;
        if (!installed) {
            installed = true;
            ServerTickEvents.START_WORLD_TICK.register((StartWorldTick)world -> {
                if (world == measuring && world.getGameTime() >= start && count < samples.length) {
                    before = System.nanoTime();
                }
            });
            ServerTickEvents.END_WORLD_TICK.register((EndWorldTick)world -> {
                if (world == measuring && before != 0L) {
                    samples[count++] = System.nanoTime() - before;
                    before = 0L;
                    if (count == samples.length) {
                        measuring = null;
                    }
                }
            });
        }

        helper.runAtTickTime(510L, () -> {
            helper.assertTrue(count == samples.length, "Missing full tick samples");
            helper.assertTrue(ships.stream().allMatch(shipx -> shipx.isAlive() && shipx.getPassengers().isEmpty()), "Unexpected passenger entities");
            double mean = Arrays.stream(samples).average().orElseThrow() / 1000000.0;
            double max = Arrays.stream(samples).max().orElseThrow() / 1000000.0;
            LoggerFactory.getLogger("FleetQA").info("8 Fabric sloops, 400 whole world ticks, average {} ms, max {} ms", mean, max);
            helper.assertTrue(mean <= 8.0, "Whole test world averaged " + mean + " ms");
            helper.succeed();
        });
    }
}
