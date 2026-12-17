package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.YblkShips;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.ArrayList;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("yblk_ships")
@PrefixGameTestTemplate(false)
public final class FleetTests {
    @GameTest(
        template = "harbour",
        timeoutTicks = 550,
        batch = "fleet"
    )
    public static void eightSloops(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(0, 1, 0));

        for (BlockPos p : BlockPos.betweenClosed(origin, origin.offset(41, 1, 23))) {
            level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
        }

        final long start = level.getGameTime() + 100L;
        FleetTests.LevelSamples levelSamples = new FleetTests.LevelSamples(level, start);
        NeoForge.EVENT_BUS.register(levelSamples);
        final long[] total = new long[400];
        final int[] count = new int[400];
        ArrayList<SloopEntity> ships = new ArrayList<>();

        for (int i = 0; i < 8; i++) {
            var ship = new SloopEntity((EntityType)YblkShipsEntities.SLOOPS.get(VanillaWood.OAK).get(), level, VanillaWood.OAK) {
                @Override
                public void tick() {
                    long index = this.level().getGameTime() - start;
                    long before = System.nanoTime();
                    super.tick();
                    if (index >= 0L && index < total.length) {
                        total[(int)index] = total[(int)index] + (System.nanoTime() - before);
                        count[(int)index]++;
                    }
                }
            };
            ship.moveTo(origin.getX() + 6 + i % 4 * 10, origin.getY() + 2, origin.getZ() + 6 + i / 4 * 12);
            level.addFreshEntity(ship);
            ships.add(ship);
        }

        helper.runAtTickTime(
            15L,
            () -> {
                FakePlayer player = FakePlayerFactory.getMinecraft(level);
                InteractionHand hand = InteractionHand.MAIN_HAND;

                for (SloopEntity shipx : ships) {
                    for (int slot : shipx.getCompartmentIndices()) {
                        if (slot != 0) {
                            PartEntity<?> target = shipx.slotTarget(slot);
                            helper.assertTrue(target != null, "Missing hold " + slot);
                            player.moveTo(target.getX(), target.getY(), target.getZ());
                            player.setItemInHand(hand, new ItemStack(Items.CHEST));
                            helper.assertTrue(
                                target.interact(player, hand).consumesAction() && player.getItemInHand(hand).isEmpty(), "Failed to install chest at " + slot
                            );
                        }
                    }
                }

                helper.assertTrue(ships.stream().allMatch(shipxx -> shipxx.holdModels().size() == 13), "Cargo was not stored on hull");
            }
        );
        helper.runAtTickTime(
            510L,
            () -> {
                helper.assertTrue(Arrays.stream(count).allMatch(n -> n == 8), "Missing sloop tick samples");
                double mean = Arrays.stream(total).average().orElseThrow() / 1000000.0;
                double max = Arrays.stream(total).max().orElseThrow() / 1000000.0;
                int parts = 0;

                for (Entity ignored : ships.get(0).getIndirectPassengers()) {
                    parts++;
                }

                YblkShips.LOGGER
                    .info(
                        "Fleet benchmark: 8 root tick calls, 400 ticks, average {} ms, max {} ms, first sloop with helpers {} entities",
                        new Object[]{mean, max, parts + 1}
                    );
                helper.assertTrue(levelSamples.count == 400, "Missing full level tick samples");
                double wholeLevelMean = Arrays.stream(levelSamples.elapsed).average().orElseThrow() / 1000000.0;
                double wholeLevelMax = Arrays.stream(levelSamples.elapsed).max().orElseThrow() / 1000000.0;
                YblkShips.LOGGER.info("Fleet benchmark: whole level with all helpers, 400 ticks, average {} ms, max {} ms", wholeLevelMean, wholeLevelMax);
                helper.assertTrue(wholeLevelMean <= 8.0, "Whole test level averaged " + wholeLevelMean + " ms");
                helper.assertTrue(mean <= 8.0, "Root ticks averaged " + mean + " ms");
                helper.succeed();
            }
        );
    }

    public static final class LevelSamples {
        private final ServerLevel level;
        private final long firstTick;
        private final long[] elapsed = new long[400];
        private long before;
        private int count;

        LevelSamples(ServerLevel level, long firstTick) {
            this.level = level;
            this.firstTick = firstTick;
        }

        @SubscribeEvent
        public void start(LevelTickEvent.Pre event) {
            measure(event);
        }

        @SubscribeEvent
        public void end(LevelTickEvent.Post event) {
            measure(event);
        }

        private void measure(LevelTickEvent event) {
            if (event.getLevel() == this.level && this.level.getGameTime() >= this.firstTick && this.count < this.elapsed.length) {
                if (event instanceof LevelTickEvent.Pre) {
                    this.before = System.nanoTime();
                } else if (this.before != 0L) {
                    this.elapsed[this.count++] = System.nanoTime() - this.before;
                    this.before = 0L;
                    if (this.count == this.elapsed.length) {
                        NeoForge.EVENT_BUS.unregister(this);
                    }
                }
            }
        }
    }
}
