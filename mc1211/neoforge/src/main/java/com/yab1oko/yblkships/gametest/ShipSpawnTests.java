package com.yab1oko.yblkships.gametest;

import com.mojang.authlib.GameProfile;
import com.yab1oko.yblkships.YblkShips;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.WindField;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("yblk_ships")
@PrefixGameTestTemplate(false)
public final class ShipSpawnTests {
    @GameTest(
        template = "water_test",
        batch = "raiderOcean"
    )
    public static void raiderOcean(GameTestHelper helper) {
        RaiderCheck.ocean(helper, l -> YblkShipsEntities.RAIDER_SLOOP.get().create(l), ship -> ship);
    }

    @GameTest(
        template = "water_test"
    )
    public static void spawnRowboat(GameTestHelper helper) {
        checkCommand(helper, "rowboat", YblkRowboat.class);
    }

    @GameTest(
        template = "water_test"
    )
    public static void spawnSloop(GameTestHelper helper) {
        checkCommand(helper, "sloop", YblkRowboat.class);
    }

    @GameTest(
        template = "water_test"
    )
    public static void sailForces(GameTestHelper helper) {
        for (float yaw : new float[]{180, -90, 0}) {
            for (boolean main : new boolean[]{true, false}) {
                Vec3 thrust = com.yab1oko.yblkships.physics.SailForces.thrust(0, yaw, .8F, Vec3.ZERO, 0, main, !main);
                helper.assertTrue(thrust.z > 0, "No forward thrust for wind " + yaw + " main " + main);
            }
        }
        helper.succeed();
    }

    @GameTest(
        template = "harbour"
    )
    public static void hullBeforeBowHitsWall(GameTestHelper helper) {
        BlockPos origin = helper.absolutePos(new BlockPos(10, 2, 10));
        ServerLevel level = helper.getLevel();
        YblkRowboat ship = YblkShipsEntities.SAILING_SLOOP.get().create(level);
        ship.moveTo(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5, 0.0F, 0.0F);
        level.setBlockAndUpdate(origin.offset(0, 0, 5), Blocks.STONE.defaultBlockState());
        Vec3 forward = new Vec3(0.0, 0.0, 1.5);
        double bow = HullCollision.safeFraction(ship, ship.hull(), forward, 0.0F);
        helper.assertTrue(bow < 1.0, "Bow passed through wall");
        ship.setYRot(90.0F);
        double beam = HullCollision.safeFraction(ship, ship.hull(), forward, 0.0F);
        if (beam != 1.0) {
            describeSite(level, origin);
        }

        helper.assertTrue(beam == 1.0, "Rotated hull hit distant wall");
        ship.setYRot(0.0F);
        YblkRowboat second = YblkShipsEntities.SAILING_SLOOP.get().create(level);
        second.moveTo(ship.getX() + 3.2, ship.getY(), ship.getZ(), 0.0F, 0.0F);
        level.addFreshEntity(second);
        Vec3 across = new Vec3(1.0, 0.0, 0.0);
        helper.assertTrue(HullCollision.safeFraction(ship, ship.hull(), across, 0.0F) < 1.0, "Hull passed through a neighbouring sloop");
        second.setPos(ship.getX() + 2.8, ship.getY(), ship.getZ());
        helper.assertTrue(HullCollision.safeFraction(ship, ship.hull(), across.scale(-1.0), 0.0F) == 1.0, "Hull could not move out of an initial overlap");
        second.discard();
        helper.succeed();
    }

    @GameTest(
        template = "water_test"
    )
    public static void windAcrossSunset(GameTestHelper helper) {
        WindField daylight = WindField.at(4711L, 11999L, 0.0F, 0.0F);
        WindField evening = WindField.at(4711L, 12000L, 0.0F, 0.0F);
        WindField storm = WindField.at(4711L, 12000L, 1.0F, 1.0F);
        helper.assertTrue(Math.abs(Mth.wrapDegrees(daylight.yaw() - evening.yaw())) < 1.0F, "Sunset changed wind abruptly");
        helper.assertTrue(storm.speed() > evening.speed(), "Thunderstorm did not raise wind strength");
        helper.succeed();
    }

    private static void checkCommand(GameTestHelper helper, String kind, Class<? extends Entity> type) {
        ServerLevel level = helper.getLevel();
        // The 1.21 GameTest structure has a barrier roof. Use clear space above it.
        BlockPos water = helper.absolutePos(new BlockPos(4, 18, 4));
        level.setBlockAndUpdate(water, Blocks.WATER.defaultBlockState());
        FakePlayer operator = FakePlayerFactory.get(level, new GameProfile(UUID.nameUUIDFromBytes(kind.getBytes(StandardCharsets.UTF_8)), "Test" + kind));
        operator.moveTo(water.getX() + 0.5, water.getY() + 5, water.getZ() + 0.5, 0.0F, 90.0F);
        Commands commands = level.getServer().getCommands();
        CommandSourceStack source = operator.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        var status=new java.util.concurrent.atomic.AtomicInteger();
        commands.performPrefixedCommand(source.withCallback((success,value)->status.set(success?value:0)), "yblkships spawn " + kind);
        int result=status.get();
        if (result != 1) {
            describeSite(level, water);
        }

        helper.assertTrue(result == 1, "Command failed for " + kind);
        AABB search = new AABB(water).inflate(2.0);
        helper.succeedWhen(
            () -> {
                List<? extends Entity> ships = level.getEntitiesOfClass(
                    type, search, e -> !(e instanceof YblkRowboat boat && boat.sloop() != kind.equals("sloop"))
                );
                helper.assertTrue(ships.size() == 1, "Expected one " + kind + " at " + water + ", got " + ships.size());
                ships.get(0).discard();
            }
        );
    }

    private static void describeSite(ServerLevel level, BlockPos pos) {
        AABB box = new AABB(pos).inflate(6.0, 2.0, 6.0);
        List<String> blocks = BlockPos.betweenClosedStream(box)
            .filter(p -> !level.getBlockState(p).getCollisionShape(level, p).isEmpty())
            .map(p -> p.toShortString() + "=" + level.getBlockState(p).getBlock())
            .limit(25L)
            .toList();
        YblkShips.LOGGER
            .warn(
                "Ship test at {}: blocks={}, vessels={}",
                new Object[]{
                    pos,
                    blocks,
                    level.getEntities((Entity)null, box.inflate(5.0), e -> e instanceof HullCollision.Vessel)
                        .stream()
                        .map(e -> e.getType() + " at " + e.position())
                        .toList()
                }
            );
    }
}
