package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.commands.RaiderShips;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

public final class RaiderCheck {
    private static void checkPatrol(GameTestHelper helper, ServerLevel level, Entity ship, BlockPos center) {
        var patrol = new com.yab1oko.yblkships.commands.RaiderPatrol();
        var start = ship.position();
        int age = ship.tickCount;
        float yaw = ship.getYRot();
        var water = new java.util.HashMap<BlockPos, net.minecraft.world.level.block.state.BlockState>();
        try {
            // Run two minutes of steering in a bounded pool, independent of wall-clock tick rate.
            for (BlockPos p : BlockPos.betweenClosed(center.offset(-12,-1,-12), center.offset(12,0,12))) {
                water.put(p.immutable(), level.getBlockState(p));
                level.setBlock(p, Blocks.WATER.defaultBlockState(), 2);
            }
            ship.setPos(center.getX()+.5, center.getY()+.5, center.getZ()+.5);
            double distance = 0, rotation = 0, speed = 0;
            float turn = 0;
            for (int i = 0; i < 2400; i++) {
                ship.tickCount++;
                var motion = patrol.steer(level, ship, 0);
                double now = motion.horizontalDistance();
                helper.assertTrue(Math.abs(now-speed) < .0041 && Math.abs(patrol.turn-turn) < .221,
                    "Sudden change in patrol motion at tick " + i);
                speed = now;
                turn = patrol.turn;
                distance += now;
                rotation += Math.abs(turn);
                ship.setYRot(ship.getYRot() + turn);
                ship.setPos(ship.position().add(motion));
            }
            helper.assertTrue(distance > 35 && rotation > 180, "Raider stalled or failed to turn");
        } finally {
            ship.tickCount = age;
            ship.setPos(start);
            ship.setYRot(yaw);
            water.forEach((p,state) -> level.setBlock(p, state, 2));
        }
    }

    public static void ocean(GameTestHelper helper, Function<ServerLevel, Entity> factory, Function<Entity, Entity> helm) {
        ServerLevel level = helper.getLevel();
        BlockPos center = helper.absolutePos(new BlockPos(4, 15, 4));
        BlockPos low = center.offset(-6, -2, -6);
        BlockPos high = center.offset(6, 2, 6);
        Commands commands = level.getServer().getCommands();
        CommandSourceStack source = level.getServer().createCommandSourceStack().withLevel(level).withSuppressedOutput();
        String bounds = low.getX() + " " + low.getY() + " " + low.getZ() + " " + high.getX() + " " + high.getY() + " " + high.getZ();
        commands.performPrefixedCommand(source, "fillbiome " + bounds + " minecraft:ocean");
        if (!level.getBiome(center).is(net.minecraft.world.level.biome.Biomes.OCEAN)) {
            throw new IllegalStateException("Could not initialize ocean biome");
        } else {
            helper.assertTrue(!RaiderShips.tryOceanSite(level, center, factory), "Spawned on a dry site");

            for (BlockPos cell : BlockPos.betweenClosed(center.offset(-5, -1, -5), center.offset(5, 0, 5))) {
                level.setBlock(cell, Blocks.WATER.defaultBlockState(), 2);
            }

            helper.assertTrue(RaiderShips.tryOceanSite(level, center, factory), "Two-block-deep ocean rejected");
            List<Entity> hulls = level.getEntities((Entity)null, new AABB(center).inflate(5.0), RaiderShips::isRaid);
            helper.assertTrue(hulls.size() == 1, "Expected one raider ship");
            Entity ship = hulls.get(0);
            int crew = 0, captains = 0, port = 0, starboard = 0;

            for (Entity p : ship.getIndirectPassengers()) {
                if (p instanceof Raider) {
                    crew++;
                    if (p.getTags().contains("yblk_ships.captain")) captains++;
                    if (p.getTags().contains("yblk_ships.port_gunner")) port++;
                    if (p.getTags().contains("yblk_ships.starboard_gunner")) starboard++;
                }
            }

            checkPatrol(helper, level, ship, center);
            // Patrol sloops mount one or two guns and choose 3–5 crew after fitting out.
            var sloop = (com.yab1oko.yblkships.rowboat.RaiderSloop)ship;
            helper.assertTrue(crew >= 3 && crew <= 5 && captains == 1, "Invalid patrol crew: " + crew);
            helper.assertTrue(sloop.hasGun(4) || sloop.hasGun(3), "Unarmed patrol");
            helper.assertTrue(port == (sloop.hasGun(4) ? 1 : 0) && starboard == (sloop.hasGun(3) ? 1 : 0),
                    "Gun crews do not match installed cannons");
            helper.runAfterDelay(
                10L,
                () -> {
                    RaiderShips.Vessel vessel = (RaiderShips.Vessel)ship;
                    helper.assertTrue((vessel.gunPosition(true) != null) == sloop.hasGun(4)
                            && (vessel.gunPosition(false) != null) == sloop.hasGun(3), "Wrong gun positions");
                    Entity pilotSeat = helm.apply(ship);
                    Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                    MutableComponent name = Component.literal("Northern Star");
                    ItemStack tag = new ItemStack(Items.NAME_TAG, 2);
                    tag.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, name);
                    InteractionHand hand = InteractionHand.MAIN_HAND;
                    player.setItemInHand(hand, tag);
                    helper.assertTrue(
                        ship.interact(player, hand).consumesAction() && name.equals(ship.getCustomName()) && tag.getCount() == 1, "Hull naming failed"
                    );
                    ship.interact(player, hand);
                    CompoundTag saved = ship.saveWithoutId(new CompoundTag());
                    helper.assertTrue(
                        tag.getCount() == 1 && saved.getString("CustomName").contains("Northern Star"), "Name did not persist or consumed duplicate tag"
                    );
                    helper.assertTrue(pilotSeat != null && !player.startRiding(pilotSeat), "Player took over an occupied raider ship");
                    ArrayList<Entity> gunners = new ArrayList<>();

                    for (Entity passenger : ship.getIndirectPassengers()) {
                        if (passenger instanceof Raider gunner) {
                            gunners.add(gunner);
                        }
                    }

                    gunners.forEach(Entity::discard);
                    helper.assertTrue(player.startRiding(pilotSeat, true), "Could not simulate a saved player mount");
                    RaiderShips.maintainCrew(level, ship, vessel);
                    helper.assertTrue(!player.isPassenger(), "Player trapped in a saved raider seat");
                    helper.assertTrue(!player.startRiding(pilotSeat), "Defeating the crew unlocked the helm");
                    helper.succeed();
                }
            );
        }
    }
}
