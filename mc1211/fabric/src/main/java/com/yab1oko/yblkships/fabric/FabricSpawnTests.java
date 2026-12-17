package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.drakkar.ShipBay;
import com.yab1oko.yblkships.gametest.RaiderCheck;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.shipyard.SloopBuild;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.List;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class FabricSpawnTests implements FabricGameTest {
    @GameTest(
        template = "yblk_ships:water_test",
        batch = "raiderOcean"
    )
    public void raiderOcean(GameTestHelper helper) {
        RaiderCheck.ocean(helper, l -> FabricShips.TYPES.get("sloop/oak").create(l), ship -> ship);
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

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void sailsOnlyAtRigging(GameTestHelper helper) {
        SailingShip ship = (SailingShip)FabricShips.TYPES.get("sloop/oak").create(helper.getLevel());
        Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        Vec3 center = Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2)));
        ship.setPos(center);
        ship.setYRot(90.0F);
        player.setPos(center);
        Vec3 main = new Vec3(-1.8, 2.9, 0.0);
        Vec3 jib = new Vec3(-3.1, 1.3, 0.0);
        ship.interactAt(player, main, hand);
        helper.assertTrue(
            (Boolean)ship.getEntityData().get(SailingShip.SAIL) && !(Boolean)ship.getEntityData().get(SailingShip.JIB), "Main control selected the wrong sail"
        );
        ship.interactAt(player, jib, hand);
        ship.interactAt(player, main, hand);
        player.setShiftKeyDown(true);
        ship.interactAt(player, new Vec3(0.1, 0.2, -1.0), hand);
        ship.interact(player, hand);
        helper.assertTrue(
            !(Boolean)ship.getEntityData().get(SailingShip.SAIL) && (Boolean)ship.getEntityData().get(SailingShip.JIB), "Bare hull changed a sail"
        );
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void boardOnlyAtSelectedSeat(GameTestHelper helper) {
        InteractionHand hand = InteractionHand.MAIN_HAND;

        for (String hull : List.of("rowboat/oak", "sloop/oak")) {
            SailingShip ship = (SailingShip)FabricShips.TYPES.get(hull).create(helper.getLevel());
            Player guest = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            Player driver = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
            Vec3 point = Vec3.atCenterOf(helper.absolutePos(new BlockPos(2, 2, 2)));
            ship.setPos(point);
            guest.setPos(point);
            driver.setPos(point);
            ship.interactAt(guest, new Vec3(0.0, 0.0, 1.9), hand);
            ship.interact(guest, hand);
            helper.assertTrue(!guest.isPassenger(), "Bare hull granted control");
            boolean small = hull.startsWith("rowboat");
            Vec3 bench = small ? new Vec3(0.0, 0.8, -0.95) : new Vec3(-0.6, 1.2, -2.3);
            Vec3 helm = small ? new Vec3(0.0, 0.8, 0.65) : new Vec3(0.6, 1.2, -2.3);
            if (!small) {
                bench = new Vec3(-0.92, 1.2, -2.3).yRot((float)Math.toRadians(1.3));
            }

            ship.interactAt(guest, bench, hand);
            helper.assertTrue(guest.getVehicle() == ship && ship.pilot() == null, "Bench hit must board the passenger without granting control");
            ship.interactAt(driver, bench, hand);
            helper.assertTrue(!driver.isPassenger(), "Occupied seat accepted a second rider");
            ship.interactAt(driver, helm, hand);
            helper.assertTrue(ship.pilot() == driver, "Helm could not be used after passenger boarded");
            driver.stopRiding();
            helper.assertTrue(ship.pilot() == null, "Passenger inherited control on dismount");
            guest.stopRiding();
        }

        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void creativeCrewHullDamage(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player pilot = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        Player outsider = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        pilot.getAbilities().instabuild = true;
        outsider.getAbilities().instabuild = true;

        for (String hull : List.of("rowboat/oak", "sloop/oak")) {
            SailingShip ship = (SailingShip)FabricShips.TYPES.get(hull).create(level);
            helper.assertTrue(pilot.startRiding(ship, true), "Could not board " + hull);
            DamageSource attack = level.damageSources().playerAttack(pilot);
            helper.assertTrue(!ship.hurt(attack, 20.0F) && ship.isAlive() && pilot.getVehicle() == ship, "Crew attack destroyed " + hull);
            pilot.setShiftKeyDown(true);
            helper.assertTrue(ship.hurt(attack, 1.0F) && ship.isRemoved(), "Deliberate creative removal failed");
            pilot.setShiftKeyDown(false);
            SailingShip next = (SailingShip)FabricShips.TYPES.get(hull).create(level);
            helper.assertTrue(pilot.startRiding(next, true), "Could not board second " + hull);
            next.setPos(50.0, 63.0, 50.0);
            outsider.setPos(50.0, next.getBoundingBox().maxY + 0.9, 50.0);
            helper.assertTrue(
                !next.hurt(level.damageSources().playerAttack(outsider), 1.0F) && pilot.getVehicle() == next,
                "Unregistered jumping deckhand ejected pilot on " + hull
            );
            outsider.setPos(55.0, 64.0, 50.0);
            helper.assertTrue(next.hurt(level.damageSources().playerAttack(outsider), 1.0F) && next.isRemoved(), "Creative attack from outside failed");
        }

        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void helmTracksStern(GameTestHelper helper) {
        SailingShip ship = (SailingShip)FabricShips.TYPES.get("sloop/oak").create(helper.getLevel());
        Player pilot = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        BlockPos dock = helper.absolutePos(new BlockPos(4, 2, 4));
        ship.setPos(dock.getX(), dock.getY(), dock.getZ());
        helper.assertTrue(pilot.startRiding(ship, true), "Could not board sloop");

        try {
            for (int yaw : new int[]{0, 90, 180, 270}) {
                ship.setYRot(yaw);
                ship.positionRider(pilot);
                Vec3 stern = new Vec3(0.0, 0.0, -2.9671375).yRot((float)(-Math.toRadians(yaw)));
                Vec3 offset = pilot.position().subtract(ship.position());
                helper.assertTrue(Math.hypot(offset.x - stern.x, offset.z - stern.z) < 1.0, "Pilot outside reach of tiller at yaw " + yaw);
            }
        } finally {
            pilot.stopRiding();
        }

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
    public void brewAfterReload(GameTestHelper helper) {
        SailingShip ship = (SailingShip)FabricShips.TYPES.get("sloop/oak").create(helper.getLevel());
        ShipBay bay = new ShipBay(ship);
        bay.fitting = new ItemStack(Items.BREWING_STAND);
        ItemStack bottle = new ItemStack(Items.POTION);
        bottle.set(DataComponents.POTION_CONTENTS,new PotionContents(Potions.WATER));
        bay.cargo.setItem(0, bottle);
        bay.cargo.setItem(3, new ItemStack(Items.NETHER_WART));
        bay.cargo.setItem(4, new ItemStack(Items.BLAZE_POWDER));

        for (int tick = 0; tick < 160; tick++) {
            bay.tickBrewing();
        }

        ShipBay restored = new ShipBay(ship);
        restored.load(bay.save());
        helper.assertTrue(restored.brewing.get(0) == 241, "Brewing time was lost");

        for (int tick = 0; tick < 241; tick++) {
            restored.tickBrewing();
        }

        helper.assertTrue(
            restored.cargo.getItem(0).getOrDefault(DataComponents.POTION_CONTENTS,PotionContents.EMPTY).is(Potions.AWKWARD) && restored.cargo.getItem(3).isEmpty() && restored.brewing.get(1) == 19,
            "Brewing did not resume correctly"
        );
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void paintAndStorageReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EntityType<SailingShip> type = FabricShips.TYPES.get("rowboat/birch");
        SailingShip ship = (SailingShip)type.create(level);
        FakePlayer player = FakePlayer.get(level);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CHEST));
        ship.interact(player, InteractionHand.MAIN_HAND);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.RED_DYE));
        ship.interact(player, InteractionHand.MAIN_HAND);
        CompoundTag saved = ship.saveWithoutId(new CompoundTag());
        SailingShip restored = (SailingShip)type.create(level);
        restored.load(saved);
        helper.assertTrue(restored.bays.get(0).fitting.is(Items.CHEST), "Chest was lost");
        helper.assertTrue((Integer)restored.getEntityData().get(SailingShip.PAINT) == DyeColor.RED.getId(), "Paint was lost");
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void mountAndFire(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayer.get(level);
        SailingShip sloop = (SailingShip)FabricShips.TYPES.get("sloop/oak").create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
        sloop.moveTo(pos.getX(), pos.getY(), pos.getZ());
        player.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0.0F, -30.0F);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(FabricShips.CANNON));
        sloop.interact(player, hand);
        player.setItemInHand(hand, new ItemStack(FabricShips.CANNONBALL, 2));
        sloop.interact(player, hand);
        sloop.interact(player, hand);
        List<Cannonball> shots = level.getEntitiesOfClass(Cannonball.class, new AABB(pos).inflate(8.0), shot -> shot.getOwner() == player);
        helper.assertTrue(shots.size() == 1 && player.getItemInHand(hand).getCount() == 1, "Firing or reload delay failed");
        shots.forEach(Entity::discard);
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void independentBroadsideReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        FakePlayer player = FakePlayer.get(level);
        SailingShip ship = (SailingShip)FabricShips.TYPES.get("sloop/oak").create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0.0F, 0.0F);
        player.moveTo(pos.getX(), pos.getY(), pos.getZ(), 0.0F, 0.0F);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, new ItemStack(FabricShips.CANNON, 2));

        for (int slot : new int[]{7, 10}) {
            helper.assertTrue(ship.interactAt(player, ship.fittingPositions[slot], hand).consumesAction(), "Cannon installation failed");
        }

        player.setItemInHand(hand, new ItemStack(FabricShips.CANNONBALL, 4));

        for (int slot : new int[]{7, 10}) {
            ship.interactAt(player, ship.fittingPositions[slot], hand);
            ship.interactAt(player, ship.fittingPositions[slot], hand);
        }

        List<Cannonball> shots = level.getEntitiesOfClass(Cannonball.class, new AABB(pos).inflate(8.0), shot -> shot.getOwner() == player);
        helper.assertTrue(shots.size() == 2 && player.getItemInHand(hand).getCount() == 2, "Reload must apply to each cannon separately");
        helper.assertTrue(shots.get(0).getDeltaMovement().x * shots.get(1).getDeltaMovement().x < 0.0, "Shots must leave opposite sides");
        shots.forEach(Entity::discard);
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void loadedShulkerDropsOnce(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SailingShip ship = (SailingShip)FabricShips.TYPES.get("rowboat/oak").create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ());
        level.addFreshEntity(ship);
        NonNullList<ItemStack> contents = NonNullList.withSize(27, ItemStack.EMPTY);
        contents.set(8, new ItemStack(Items.DIAMOND, 3));
        ItemStack box = new ItemStack(Blocks.BLUE_SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(contents));
        box.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Tools"));
        FakePlayer player = FakePlayer.get(level);
        player.setItemInHand(InteractionHand.MAIN_HAND, box);
        ship.interact(player, InteractionHand.MAIN_HAND);
        helper.assertTrue(box.isEmpty(), "Installed box remained in hand");
        CompoundTag saved = ship.saveWithoutId(new CompoundTag());
        ship.discard();
        SailingShip restored = (SailingShip)FabricShips.TYPES.get("rowboat/oak").create(level);
        restored.load(saved);
        level.addFreshEntity(restored);
        restored.hurt(level.damageSources().generic(), 20.0F);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(2.0));
        helper.assertTrue(drops.size() == 1 && drops.get(0).getItem().is(Blocks.BLUE_SHULKER_BOX.asItem()), "Expected exactly one filled shulker drop");
        var dropped = drops.get(0).getItem();
        helper.assertTrue(dropped.getHoverName().getString().equals("Tools"), "Shulker name changed");
        contents.clear();
        dropped.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(contents);
        helper.assertTrue(
            ((ItemStack)contents.get(8)).is(Items.DIAMOND) && ((ItemStack)contents.get(8)).getCount() == 3, "Shulker lost contents or changed slot"
        );
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void furnaceCooksAcrossReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EntityType<SailingShip> type = FabricShips.TYPES.get("sloop/oak");
        SailingShip original = (SailingShip)type.create(level);
        ItemStack fitting = new ItemStack(Blocks.FURNACE);
        FakePlayer player = FakePlayer.get(level);
        player.setItemInHand(InteractionHand.MAIN_HAND, fitting.copy());
        original.interact(player, InteractionHand.MAIN_HAND);
        original.bays.get(0).furnace.setItem(0, new ItemStack(Items.RAW_IRON));
        original.bays.get(0).furnace.setItem(1, new ItemStack(Items.COAL));

        for (int i = 0; i < 95; i++) {
            original.bays.get(0).furnace.tick(level, fitting);
        }

        SailingShip ship = (SailingShip)type.create(level);
        ship.load(original.saveWithoutId(new CompoundTag()));

        for (int i = 95; i < 200; i++) {
            ship.bays.get(0).furnace.tick(level, fitting);
        }

        helper.assertTrue(
            ship.bays.get(0).furnace.getItem(0).isEmpty() && ship.bays.get(0).furnace.getItem(1).isEmpty(), "Expected input and fuel to be consumed"
        );
        helper.assertTrue(ship.bays.get(0).furnace.getItem(2).is(Items.IRON_INGOT), "Missing smelted result after reload");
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

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void mooringSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EntityType<SailingShip> type = FabricShips.TYPES.get("rowboat/oak");
        SailingShip original = (SailingShip)type.create(level);
        BlockPos post = helper.absolutePos(new BlockPos(4, 1, 4));
        original.moveTo(post.getX() + 3.5, post.getY(), post.getZ() + 0.5);
        original.tieLine(post);
        SailingShip restored = (SailingShip)type.create(level);
        restored.load(original.saveWithoutId(new CompoundTag()));
        helper.assertTrue(restored.linePost().filter(post::equals).isPresent(), "Mooring post was lost on reload");
        Vec3 outward = new Vec3(0.35, 0.0, 0.0);
        Vec3 position = Vec3.atCenterOf(post).add(3.5, 0.0, 0.0);
        helper.assertTrue(DockLines.restrain(position, outward, post, 3.5).horizontalDistance() < 0.001, "Taut line allowed outward drift");
        helper.assertTrue(DockLines.restrain(position, outward.scale(-1.0), post, 3.5).equals(outward.scale(-1.0)), "Line blocked approach to dock");
        restored.releaseLine(false);
        helper.assertTrue(restored.linePost().isEmpty(), "Could not release mooring");
        helper.succeed();
    }

    @GameTest(
        template = "yblk_ships:water_test"
    )
    public void independentSloopFittings(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        EntityType<SailingShip> type = FabricShips.TYPES.get("sloop/oak");
        SailingShip ship = (SailingShip)type.create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 3, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ(), 90.0F, 0.0F);
        FakePlayer player = FakePlayer.get(level);
        player.moveTo(ship.getX(), ship.getY() + 1.0, ship.getZ());
        InteractionHand hand = InteractionHand.MAIN_HAND;

        for (int i = 0; i < ship.fittingPositions.length; i++) {
            Item item = i % 2 == 0 ? Items.BARREL : Items.CHEST;
            player.setItemInHand(hand, new ItemStack(item));
            Vec3 relative = ship.fittingPositions[i].yRot((float) (-Math.PI / 2));
            ship.interactAt(player, relative, hand);
            helper.assertTrue(ship.bays.containsKey(i) && ship.bays.get(i).fitting.is(item), "Missing fitting at slot " + i);
            ship.bays.get(i).cargo.setItem(9, new ItemStack(Items.IRON_NUGGET, i + 1));
        }

        SailingShip restored = (SailingShip)type.create(level);
        restored.load(ship.saveWithoutId(new CompoundTag()));
        helper.assertTrue(restored.bays.size() == 13 && restored.getPassengers().isEmpty(), "Wrong number of fittings or helpers");

        for (int i = 0; i < 13; i++) {
            helper.assertTrue(restored.bays.get(i).cargo.getItem(9).getCount() == i + 1, "Mixed cargo at slot " + i);
        }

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
