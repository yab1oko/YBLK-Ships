package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.common.block.SmallShipKeel;
import com.yab1oko.yblkships.common.block.BoatFrame;
import com.yab1oko.yblkships.common.block.CleatBlock;
import com.yab1oko.yblkships.common.block.FlatBoatFrameBlock;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import com.yab1oko.yblkships.common.block.OarlockBlock;
import com.yab1oko.yblkships.common.block.ProcessedBoatFrame;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.physics.SailForces;
import com.yab1oko.yblkships.physics.SailingOptions;
import com.yab1oko.yblkships.shipyard.LargeShipPlan;
import com.yab1oko.yblkships.shipyard.SailWool;
import com.yab1oko.yblkships.shipyard.SloopBuild;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.HashMap;
import java.util.List;
import java.util.ArrayList;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.DefaultedRegistry;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class ShipyardCheck {
    static void equipBuilder(Player player, ItemStack supplies) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(
            ResourceLocation.fromNamespaceAndPath("yblk_ships", "shipwright_hammer"))));
        player.setItemInHand(InteractionHand.OFF_HAND, supplies);
    }

    static List<Item> referenceStations() {
        // A fixed expectation independent of the fitting code and data packs.
        var stations = new ArrayList<>(List.of(Items.BARREL, Items.CHEST, Items.ENDER_CHEST,
                Items.FURNACE, Items.BLAST_FURNACE, Items.SMOKER, Items.STONECUTTER,
                Items.CARTOGRAPHY_TABLE, Items.SMITHING_TABLE, Items.GRINDSTONE, Items.LOOM,
                Items.BREWING_STAND, Items.NOTE_BLOCK, Items.JUKEBOX, Items.CRAFTING_TABLE, Items.SHULKER_BOX));
        for (DyeColor color : DyeColor.values()) {
            stations.add(net.minecraft.world.level.block.ShulkerBoxBlock.getBlockByColor(color).asItem());
        }
        return stations;
    }

    public static void brigLaunchWaterline(GameTestHelper helper, Player builder) {
        ServerLevel sea = helper.getLevel();
        BlockPos surface = helper.absolutePos(new BlockPos(4, 36, 4));
        BlockState water = Blocks.WATER.defaultBlockState();
        HashMap<BlockPos, BlockState> saved = new HashMap<>();
        Brig brig = Brig.create(sea, false);
        InteractionHand hand = InteractionHand.MAIN_HAND;
        ItemStack held = builder.getItemInHand(hand);
        ItemStack previousOffhand = builder.getOffhandItem();

        try {
            for (BlockPos pos : BlockPos.betweenClosed(surface.offset(-4, -9, -4), surface.offset(4, -1, 4))) {
                saved.put(pos.immutable(), sea.getBlockState(pos));
                sea.setBlock(pos, water, 2);
            }

            brig.moveTo(surface.getX() + 0.5, surface.getY() + 0.8, surface.getZ() + 0.5, 0.0F, 0.0F);
            brig.assembly().begin();
            sea.addFreshEntity(brig);

            while (!brig.assembly().ready()) {
                int prior = brig.assembly().stage();
                ItemStack material = brig.assembly().requirement();
                builder.setItemInHand(hand, new ItemStack((ItemLike)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "shipwright_hammer"))));
                builder.setItemInHand(InteractionHand.OFF_HAND, material);
                brig.tick();
                var point = com.yab1oko.yblkships.shipyard.WorkPoint.offset(brig);
                var sites = sea.getEntitiesOfClass(com.yab1oko.yblkships.drakkar.CabinEntrance.class,
                    brig.getBoundingBox().inflate(12), site -> site.role() == 180 && site.belongsTo(brig));
                helper.assertTrue(sites.size() == 1 && sites.get(0).getBoundingBox().contains(
                    brig.position().add(point.yRot((float)-Math.toRadians(brig.getYRot()))).add(0, 7.0 / 16, 0)),
                    "Construction hitbox misses hammer at stage " + prior);
                int cost = material.getCount();
                for (int left = cost - 1; left >= 0; left--) {
                    sites.get(0).interact(builder, hand);
                    helper.assertTrue(material.getCount() == (builder.getAbilities().instabuild ? cost : left),
                        "Hammer consumed wrong amount at brig stage " + prior);
                    if (left > 0) {
                        helper.assertTrue(brig.assembly().stage() == prior && brig.assembly().requirement().getCount() == left,
                            "Hammer skipped materials at brig stage " + prior);
                    }
                }
                helper.assertTrue(brig.assembly().stage() == prior + 1, "Brig construction stalled");
            }

            for (int tick = 0; tick < 100; tick++) {
                brig.tick();
            }

            // Check the actual moving ladder entity rather than just the model coordinates.
            var oldPos=builder.position();
            float oldYaw=builder.getYRot(),oldPitch=builder.getXRot(),oldBrigYaw=brig.getYRot();
            var oldVelocity=builder.getDeltaMovement();
            boolean oldCrouch=builder.isShiftKeyDown();
            try {
                for (float yaw : new float[]{0,90,217}) {
                    brig.setYRot(yaw);
                    brig.hardware().tick();
                    var foot=new net.minecraft.world.phys.Vec3(-1.53125,brig.deckHeight(-5.6),-5.6).yRot(-yaw * (float)Math.PI/180);
                    builder.setPos(brig.position().add(foot));
                    builder.setYRot(yaw+180);builder.setXRot(0);
                    var ladder=com.yab1oko.yblkships.drakkar.CabinEntrance.ladderAt(builder,brig);
                    helper.assertTrue(ladder!=null && ladder.role()==121,"No helm ladder at yaw "+yaw);
                    builder.setShiftKeyDown(true);
                    helper.assertTrue(!ladder.climb(builder),"Crouching must stop climbing");
                    builder.setShiftKeyDown(false);
                    helper.assertTrue(ladder.climb(builder) && builder.getDeltaMovement().y>0,"Cannot climb toward wheel");
                    builder.setPos(builder.getX(),brig.getY()+4.08,builder.getZ());
                    helper.assertTrue(ladder.climb(builder),"Cannot step onto roof");
                    var local=builder.position().subtract(brig.position()).yRot(yaw * (float)Math.PI/180);
                    helper.assertTrue(brig.onCabinRoof(local) && Math.abs(local.y-4.275)<.001,"Ladder lands outside helm deck "+local);
                    helper.assertTrue(com.yab1oko.yblkships.drakkar.CabinEntrance.ladderAt(builder,brig)==null,"Stuck on top rung");
                }
            } finally {
                builder.setPos(oldPos); builder.setYRot(oldYaw); builder.setXRot(oldPitch);builder.setShiftKeyDown(oldCrouch);
                builder.setDeltaMovement(oldVelocity);brig.setYRot(oldBrigYaw);brig.hardware().tick();
            }
            helper.assertTrue(Math.abs(brig.getY() - surface.getY()) < 1.05, "New brig sank after launch: " + brig.getY());
            brig.setPos(brig.getX(), surface.getY() - 5, brig.getZ());

            for (int tick = 0; tick < 150; tick++) {
                brig.tick();
            }

            helper.assertTrue(Math.abs(brig.getY() - surface.getY()) < 1.05, "Submerged brig did not regain its waterline");
            brig.discard();

            for (String id : List.of("coaster", "fishing_launch", "drakkar")) {
                EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", id));
                Boat ship = (Boat)type.create(sea);

                try {
                    if (ship instanceof Drakkar drakkar) {
                        drakkar.finish();
                    }

                    ship.moveTo(surface.getX() + 0.5, surface.getY() + 0.8, surface.getZ() + 0.5, 0.0F, 0.0F);
                    sea.addFreshEntity(ship);

                    for (int tick = 0; tick < 100; tick++) {
                        ship.tick();
                    }

                    double waterline = ship.getY();
                    ship.setPos(ship.getX(), surface.getY() - 5, ship.getZ());

                    for (int tick = 0; tick < 150; tick++) {
                        ship.tick();
                    }

                    helper.assertTrue(
                        Math.abs(ship.getY() - waterline) < 0.15 && Math.abs(ship.getY() - surface.getY()) < 1.05,
                        id + " did not regain its waterline " + waterline + ": " + ship.position()
                    );
                } finally {
                    ship.discard();
                }
            }
        } finally {
            builder.setItemInHand(hand, held);
            builder.setItemInHand(InteractionHand.OFF_HAND, previousOffhand);
            brig.discard();
            saved.forEach((pos, state) -> sea.setBlock(pos, state, 2));
        }

        helper.succeed();
    }

    public static void fishingLaunch(GameTestHelper helper, Player player) {
        Vec3 zero = Vec3.ZERO;
        SailingOptions options = SailingOptions.current();
        Vec3 speed = zero;
        for (int tick=0; tick<200; tick++)
            speed = SailForces.limit(speed.add(SailForces.thrust(0,0,.8F,speed,0,true,true))).scale(.9);
        helper.assertTrue(speed.z*20 >= 7 && speed.horizontalDistance()*20 <= 9.5, "Downwind speed outside 7-9.5 blocks/s");
        Vec3 starboard = SailForces.thrust(0.0F, 90.0F, 0.5F, zero, options.signedSheet(0.0F, 90.0F, 45.0F), true, true);
        Vec3 port = SailForces.thrust(0.0F, -90.0F, 0.5F, zero, options.signedSheet(0.0F, -90.0F, 45.0F), true, true);
        helper.assertTrue(
            starboard.z > 0.01 && Math.abs(starboard.z - port.z) < 1.0E-5 && Math.abs(starboard.x + port.x) < 1.0E-5,
            "Forward drive must be symmetric across tacks"
        );
        helper.assertTrue(
            SailForces.thrust(0.0F, 180.0F, 0.5F, zero, 45.0F, true, true).z > 0.0
                && SailForces.thrust(0.0F, 90.0F, 0.5F, zero, 45.0F, false, false).lengthSqr() == 0.0,
            "Deployed canvas must provide headway into the wind and furled canvas must provide none"
        );
        EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(FishingLaunch.ID);
        FishingLaunch boat = (FishingLaunch)type.create(helper.getLevel());
        InteractionHand hand = InteractionHand.MAIN_HAND;
        ItemStack original = player.getItemInHand(hand);
        ItemStack originalSupplies = player.getOffhandItem();
        boolean crouching = player.isShiftKeyDown();

        try {
            for (VanillaWood variant : VanillaWood.values()) {
                boat.setWood(variant);
                boat.load(boat.saveWithoutId(new net.minecraft.nbt.CompoundTag()));
                helper.assertTrue(boat.wood() == variant, "Launch wood lost after reload");
            }
            boat.setWood(VanillaWood.OAK);
            LargeShipPlan plan = LargeShipPlan.FISHING_LAUNCH;
            // The 1.21 GameTest structure has a barrier roof. Use clear space above it.
            BlockPos center = helper.absolutePos(new BlockPos(4, 18, 4));

            for (LargeShipPlan.Piece part : plan.pieces) {
                helper.getLevel().setBlock(LargeShipPlan.position(center, Direction.SOUTH, part), plan.state(part, VanillaWood.OAK, Direction.SOUTH), 2);
            }

            equipBuilder(player, new ItemStack(Items.OAK_PLANKS, 32));
            helper.assertTrue(
                LargeShipPlan.finishFrame(helper.getLevel(), LargeShipPlan.position(center, Direction.SOUTH, plan.pieces.get(0)), player).consumesAction(),
                "No launch keel"
            );
            helper.assertTrue(helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                new AABB(center).inflate(4), e -> e.getItem().is(FrameBlocks.get("cleat").asItem())).isEmpty(),
                "Hull conversion duplicated the cleats");
            FishingLaunch launched = (FishingLaunch)helper.getLevel().getEntitiesOfClass(FishingLaunch.class, new AABB(center).inflate(3.0)).get(0);
            DefaultedRegistry<Item> hardware = BuiltInRegistries.ITEM;
            Item[] steps = new Item[]{
                Items.OAK_PLANKS,
                (Item)hardware.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "oarlock")),
                Items.STRIPPED_OAK_LOG,
                Items.YELLOW_WOOL,
                (Item)hardware.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "oar"))
            };

            for (int i = 0; i < steps.length; i++) {
                ItemStack payment = new ItemStack(steps[i], 64);
                player.setItemInHand(hand, payment);
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                int before = launched.assembly().requirement().getCount();
                launched.interact(player, hand);
                helper.assertTrue(payment.getCount() == 64 && launched.assembly().stage() == i
                    && launched.assembly().requirement().getCount() == before, "Built without hammer");
                equipBuilder(player, payment);
                launched.interact(player, InteractionHand.OFF_HAND);
                helper.assertTrue(payment.getCount() == 64 && launched.assembly().stage() == i
                    && launched.assembly().requirement().getCount() == before, "Off-hand click paid twice");
                int cost = launched.assembly().requirement().getCount();
                for (int hit = 1; hit <= cost; hit++) {
                    launched.interact(player, hand);
                    helper.assertTrue(player.getOffhandItem().getCount() == (player.getAbilities().instabuild ? 64 : 64 - hit),
                        "Fishing launch consumed wrong amount at stage " + i);
                    if (hit < cost) {
                        helper.assertTrue(launched.assembly().stage() == i && launched.assembly().requirement().getCount() == cost - hit,
                            "Fishing launch skipped materials at stage " + i);
                    }
                }
                helper.assertTrue(launched.assembly().stage() == i + 1, "Fishing assembly stage " + i);
            }

            var sea = helper.getLevel();
            var brig = (Brig)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "brig")).create(sea);
            FishingLaunch moving = (FishingLaunch)type.create(sea);
            Vec3 open = Vec3.atCenterOf(center).add(0, 40, 0);
            brig.moveTo(open.x, open.y, open.z, 90F, 0);
            sea.addFreshEntity(brig);
            moving.moveTo(open.x-14, open.y, open.z);
            sea.addFreshEntity(moving);
            try {
                for (int step=0; step<24; step++) moving.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(.8, 0, 0));
                helper.assertTrue(moving.getX() < open.x-9, "Fishing launch crossed the brig bow");
                moving.moveTo(open.x, open.y, open.z+15);
                moving.tickCount = 1;
                BlockPos ice = BlockPos.containing(moving.position().add(0, -.15, 2));
                sea.setBlockAndUpdate(ice, Blocks.ICE.defaultBlockState());
                moving.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0, 0, .4));
                helper.assertTrue(sea.getBlockState(ice).is(Blocks.ICE), "Light launch should not plough through ice");
                sea.removeBlock(ice, false);
                BlockPos heavyIce = BlockPos.containing(brig.position().add(-2,-.15,0));
                sea.setBlockAndUpdate(heavyIce, Blocks.ICE.defaultBlockState());
                brig.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(-.4,0,0));
                helper.assertTrue(!sea.getBlockState(heavyIce).is(Blocks.ICE), "Heavy hull should break ice");
                sea.setBlockAndUpdate(ice, Blocks.PACKED_ICE.defaultBlockState());
                moving.move(net.minecraft.world.entity.MoverType.SELF, new Vec3(0, 0, .4));
                helper.assertTrue(sea.getBlockState(ice).is(Blocks.PACKED_ICE), "Packed ice destroyed");
                sea.removeBlock(ice, false);
            } finally {
                moving.discard();
                brig.discard();
            }

            FishingLaunch target = (FishingLaunch)type.create(helper.getLevel());
            target.setPos(center.getX(), center.getY() + 32, center.getZ());
            helper.getLevel().addFreshEntity(target);

            try {
                EntityType<?> projectileType = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannonball"));

                Entity departing = projectileType.create(helper.getLevel());
                departing.setPos(target.getX(), target.getY() + .25, target.getZ());
                ((com.yab1oko.yblkships.physics.HullImpact)departing).launchedFrom(target);
                departing.setDeltaMovement(4, 0, 0);
                helper.getLevel().addFreshEntity(departing);
                departing.tick();
                helper.assertTrue(!departing.isRemoved() && target.saveWithoutId(new CompoundTag()).getFloat("HullDamage") == 0,
                    "Departing projectile collided with its own ship without a seated player");
                departing.discard();

                for (int shot = 1; shot <= 2; shot++) {
                    Entity ball = projectileType.create(helper.getLevel());
                    ball.setPos(target.getX() - 3.0, target.getY() + 0.25, target.getZ());
                    ball.setDeltaMovement(4.0, 0.0, 0.0);
                    helper.getLevel().addFreshEntity(ball);
                    ball.tick();
                    helper.assertTrue(ball.isRemoved(), "Cannonball missed the hull");
                    helper.assertTrue(target.isRemoved() == (shot == 2), "Unexpected sinking on shot " + shot);
                    if (!target.isRemoved()) {
                        helper.assertTrue(target.saveWithoutId(new CompoundTag()).getFloat("HullDamage") == shot * 20, "Incorrect hull damage on shot " + shot);
                    }
                }
            } finally {
                target.discard();
            }

            for (float heading : new float[]{0.0F, 75.0F, 180.0F}) {
                launched.setYRot(heading);
                Vec3 feet = launched.getDismountLocationForPassenger(player);
                Vec3 local = feet.subtract(launched.position()).yRot(heading * (float) (Math.PI / 180.0));
                helper.assertTrue(
                    Math.abs(Math.abs(local.x) - 0.48) < 0.001 && Math.abs(local.z - 0.22) < 0.001 && Math.abs(local.y - launched.getBbHeight() - 0.03) < 0.001,
                    "Launch dismount missed deck at " + heading
                );
            }

            player.setItemInHand(hand,net.minecraft.Util.make(new ItemStack(Items.NAME_TAG), tag -> tag.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Маяк"))));
            boat.interact(player,hand);
            boat.load(boat.saveWithoutId(new CompoundTag()));
            helper.assertTrue(boat.hasCustomName() && "Маяк".equals(boat.getCustomName().getString()), "Launch name");
            player.setPos(boat.position().add(FishingLaunch.BOW_STATION.yRot((float)-Math.toRadians(boat.getYRot()))));
            for (Item item : referenceStations()) {
                player.setShiftKeyDown(false);
                player.setItemInHand(hand, new ItemStack(item));
                boat.interact(player, hand);
                boat.load(boat.saveWithoutId(new CompoundTag()));
                helper.assertTrue(boat.fitting().is(item), "Launch station lost on reload: " + item);
                player.setShiftKeyDown(true);
                player.setItemInHand(hand, new ItemStack(Items.IRON_AXE));
                boat.interact(player, hand);
                helper.assertTrue(boat.fitting().isEmpty(), "Launch station removal: " + item);
            }

            player.setShiftKeyDown(false);
            helper.assertTrue(launched.sail() == DyeColor.YELLOW, "Fishing sail lost wool colour");
            launched.discard();
            player.setItemInHand(hand, new ItemStack(Items.BARREL));
            boat.interact(player, hand);
            helper.assertTrue(boat.fitting().is(Items.BARREL), "Deck slot rejected a barrel");
            player.setItemInHand(hand, new ItemStack(Items.STRING));
            boat.interact(player, hand);
            helper.assertTrue(boat.saveWithoutId(new CompoundTag()).getBoolean("FishingNet"), "Net could not be deployed");
            player.setItemInHand(hand, new ItemStack(Items.CRAFTING_TABLE));
            boat.interact(player, hand);
            helper.assertTrue(boat.fitting().is(Items.BARREL), "Occupied deck slot was overwritten");
            player.stopRiding();
            player.setItemInHand(hand, ItemStack.EMPTY);
            player.setShiftKeyDown(true);
            boat.interact(player, hand);
            helper.assertTrue(!boat.saveWithoutId(new CompoundTag()).getBoolean("MastFolded"), "Mast did not rise");
            boat.interact(player, hand);
            CompoundTag saved = new CompoundTag();
            boat.saveWithoutId(saved);
            helper.assertTrue(saved.getBoolean("MastFolded"), "Mast did not fold");
            ListTag cargo = new ListTag();
            CompoundTag stack = (CompoundTag)new ItemStack(Items.COD, 13).saveOptional(helper.getLevel().registryAccess());
            stack.putByte("Slot", (byte)19);
            cargo.add(stack);
            saved.put("Items", cargo);
            FishingLaunch copy = (FishingLaunch)type.create(helper.getLevel());
            CompoundTag haul = new CompoundTag();
            haul.put("Fish0",new ItemStack(Items.SALMON).saveOptional(helper.getLevel().registryAccess()));
            saved.put("NetBag",haul);
            saved.putInt("NetWear",35);
            copy.load(saved);
            helper.assertTrue(copy.netFish(0).is(Items.SALMON) && copy.netFish(1).isEmpty(), "Pending haul lost on reload");
            CompoundTag loaded = copy.saveWithoutId(new CompoundTag());
            helper.assertTrue(
                copy.fitting().is(Items.BARREL)
                    && loaded.getBoolean("FishingNet")
                    && loaded.getBoolean("MastFolded")
                    && loaded.getList("Items", 10).getCompound(0).getByte("Slot") == 19
                    && ItemStack.parseOptional(helper.getLevel().registryAccess(), loaded.getList("Items", 10).getCompound(0)).getCount() == 13,
                "Fishing cargo or mast changed after reload"
            );
            // Exercise live capture, storage pressure and retry without waiting for random loot.
            BlockPos pool = center.above(18);
            var prior = sea.getBlockState(pool);
            var wild = EntityType.COD.create(sea);
            var pet = EntityType.COD.create(sea);
            try {
                sea.setBlock(pool, Blocks.WATER.defaultBlockState(), 2);
                Vec3 water = Vec3.atCenterOf(pool);
                pet.setFromBucket(true);
                for (var swimmer : List.of(pet, wild)) {
                    swimmer.setPos(water);
                    swimmer.setNoAi(true);
                    sea.addFreshEntity(swimmer);
                    swimmer.tick();
                }
                copy.setYRot(0);
                copy.setPos(water.add(0, .52, 2.92));
                copy.tickCount = 4;
                copy.tick();
                helper.assertTrue(!wild.isRemoved(), "Stationary net caught fish");
                copy.setPos(water.add(0, .52, 3.12));
                copy.tickCount = 8;
                copy.tick();
                helper.assertTrue(wild.isRemoved() && !pet.isRemoved() && copy.netFish(1).is(Items.COD),
                    "Moving net missed wild cod or caught a bucket fish");
                CompoundTag raised = copy.saveWithoutId(new CompoundTag());
                helper.assertTrue(copy.torn() && !copy.netLowered() && raised.getInt("NetWear")==36, "Last catch did not break the net");
                copy.load(raised);
                helper.assertTrue(!copy.netLowered() && copy.netFish(1).is(Items.COD),"Broken net lost final catch on reload");
                player.setItemInHand(hand,new ItemStack(Items.STRING));
                copy.interact(player,hand);
                helper.assertTrue(copy.saveWithoutId(new CompoundTag()).getInt("NetWear")==0 && !copy.torn() && !copy.netLowered(),"Net repair failed");
                raised = copy.saveWithoutId(new CompoundTag());
                ListTag full = new ListTag();
                for (int i=0; i<27; i++) {
                    var pile = (CompoundTag)new ItemStack(Items.STONE,64).saveOptional(helper.getLevel().registryAccess());
                    pile.putByte("Slot",(byte)i);
                    full.add(pile);
                }
                raised.put("Items",full);
                copy.load(raised);
                copy.tickCount = 10;
                copy.tick();
                helper.assertTrue(copy.netFish(0).is(Items.SALMON) && copy.netFish(1).is(Items.COD),
                    "Full barrel lost the catch");
                raised.put("Items", new ListTag());
                copy.load(raised);
                copy.tickCount = 20;
                copy.tick();
                copy.tickCount = 30;
                copy.tick();
                var unloaded = copy.saveWithoutId(new CompoundTag()).getList("Items",10);
                helper.assertTrue(copy.netFish(0).isEmpty() && copy.netFish(1).isEmpty() && unloaded.size()==2
                    && ItemStack.parseOptional(helper.getLevel().registryAccess(), unloaded.getCompound(0)).getCount()==1 && ItemStack.parseOptional(helper.getLevel().registryAccess(), unloaded.getCompound(1)).getCount()==1,
                    "Net did not unload exactly once");
            } finally {
                wild.discard();
                pet.discard();
                sea.setBlock(pool, prior, 2);
                copy.load(loaded);
            }
            copy.hurt(copy.damageSources().generic(), 9.0F);
            copy.hurt(copy.damageSources().generic(), 3.0F);
            CompoundTag damaged = copy.saveWithoutId(new CompoundTag());
            helper.assertTrue(!copy.isRemoved() && damaged.getFloat("HullDamage") == 12.0F, "Launch damage did not accumulate");
            copy.load(damaged);
            player.setItemInHand(hand, new ItemStack(Items.OAK_PLANKS, 2));
            copy.interact(player, hand);
            helper.assertTrue(
                copy.saveWithoutId(new CompoundTag()).getFloat("HullDamage") == 4.0F
                    && player.getItemInHand(hand).getCount() == (player.getAbilities().instabuild ? 2 : 1),
                "Reloaded launch repair"
            );
            player.setItemInHand(hand, ItemStack.EMPTY);
            copy.interact(player, hand);
            helper.assertTrue(!copy.saveWithoutId(new CompoundTag()).getBoolean("MastFolded"), "Mast did not reopen");
            copy.hurt(copy.damageSources().generic(), 40.0F);
            helper.assertTrue(copy.isRemoved(), "Severe hull damage did not destroy the launch");
        } finally {
            player.setItemInHand(hand, original);
            player.setItemInHand(InteractionHand.OFF_HAND, originalSupplies);
            player.setShiftKeyDown(crouching);
        }

        helper.succeed();
    }

    public static void run(GameTestHelper helper, Player builder, boolean sloop, BiConsumer<Entity, Player> buildStep) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(2, 3, 2));
        String[] rows = sloop ? SmallShipKeel.SLOOP.pattern() : SmallShipKeel.ROWBOAT.pattern();
        int sailIndex = 0;

        for (VanillaWood wood : VanillaWood.values()) {
            Rotation rotation = Rotation.values()[wood.ordinal() % 4];
            BlockPos corner = new BlockPos(rows[0].length() - 1, 0, rows.length - 1).rotate(rotation);
            BlockPos origin = base.offset(-Math.min(0, corner.getX()), 0, -Math.min(0, corner.getZ()));
            BiFunction<Integer, Integer, BlockPos> cell = (x, z) -> origin.offset(new BlockPos(x, 0, z).rotate(rotation));

            for (int z = 0; z < rows.length; z++) {
                for (int x = 0; x < rows[z].length(); x++) {
                    BlockPos pos = cell.apply(x, z);
                    level.setBlock(pos.above(), Blocks.AIR.defaultBlockState(), 18);
                    char piece = rows[z].charAt(x);
                    if (piece != ' ') {
                        boolean flat = piece == 'f';
                        BlockState bare = FrameBlocks.get(flat ? "watercraft_frame_flat" : "watercraft_frame_angled").defaultBlockState();
                        level.setBlock(pos, bare, 18);
                        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
                        int cost = com.yab1oko.yblkships.shipyard.BuildCosts.count(level, flat ? 12 : 11);
                        for (int i = 0; i < cost; i++) {
                            builder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(wood.getDeckItem(), 8));
                            builder.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                            level.getBlockState(pos).useItemOn(builder.getMainHandItem(),level,builder, InteractionHand.MAIN_HAND, hit);
                            helper.assertTrue(builder.getMainHandItem().getCount() == (builder.getAbilities().instabuild ? 8 : 7),
                                "First frame step must take one plank");
                            if (i + 1 < cost) helper.assertTrue(level.getBlockState(pos).is(bare.getBlock()), "Frame advanced early");
                        }
                        BlockState state = level.getBlockState(pos);
                        helper.assertTrue(BoatFrame.fromBlockstate(state) == wood, "Frame rejected " + wood);
                        ProcessedBoatFrame frame = (ProcessedBoatFrame)state.getBlock();

                        for (int n = 0; n < frame.getProcessingLimit() * cost; n++) {
                            builder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(wood.getDeckItem(), 8));
                            builder.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                            level.getBlockState(pos).useItemOn(builder.getMainHandItem(),level,builder, InteractionHand.MAIN_HAND, hit);
                            helper.assertTrue(builder.getMainHandItem().getCount() == (builder.getAbilities().instabuild ? 8 : 7),
                                "Planking must take one plank");
                        }

                        helper.assertTrue(ProcessedBoatFrame.isFullyProcessed(level.getBlockState(pos)), "Unfinished " + wood);
                    }
                }
            }

            for (int z = 0; z < rows.length; z++) {
                for (int xx = 0; xx < rows[z].length(); xx++) {
                    char piece = rows[z].charAt(xx);
                    if (piece != ' ' && piece != 'f') {
                        BlockPos pos = cell.apply(xx, z);
                        BlockState state = level.getBlockState(pos);

                        level.setBlock(pos, SmallShipKeel.orient(state, piece, rotation.rotate(Direction.NORTH)), 18);
                    }
                }
            }

            for (int z = 0; z < rows.length; z++) {
                for (int x = 0; x < rows[z].length(); x++) {
                    if (rows[z].charAt(x) == ' ') continue;
                    BlockPos pos = cell.apply(x, z);
                    BlockState placed = level.getBlockState(pos);
                    helper.assertTrue(net.minecraft.world.level.block.Block.updateFromNeighbourShapes(placed, level, pos) == placed,
                        "Unstable frame at " + x + "," + z + " facing " + rotation + " for " + wood);
                }
            }

            BlockState fitting = FrameBlocks.get(sloop ? "cleat" : "oarlock").defaultBlockState();
            DirectionProperty property = sloop ? CleatBlock.FACING : OarlockBlock.FACING;
            BlockPos cornerPos = cell.apply(sloop ? 1 : 0, 0);
            BlockState requiredCorner = level.getBlockState(cornerPos);
            if (wood == VanillaWood.OAK) {
                Item flat = wood.getDeckItem();
                BlockState wrong = FrameBlocks.get("wood/watercraft_frame/flat/" + wood.getSerializedName()).defaultBlockState();
                level.setBlock(cornerPos, wrong, 18);
                BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(cornerPos), Direction.UP, cornerPos, false);
                equipBuilder(builder, new ItemStack(flat, 8));

                for (int n = 0; n < ((ProcessedBoatFrame)wrong.getBlock()).getProcessingLimit(); n++) {
                    level.getBlockState(cornerPos).useItemOn(builder.getMainHandItem(),level,builder, InteractionHand.MAIN_HAND, hit);
                }

                helper.assertTrue(ProcessedBoatFrame.isFullyProcessed(level.getBlockState(cornerPos)), "Invalid fixture");
            }

            for (int z : sloop ? new int[]{2, 5} : new int[]{1}) {
                level.setBlock(cell.apply(0, z).above(), (BlockState)fitting.setValue(property, rotation.rotate(Direction.WEST)), 18);
                level.setBlock(cell.apply(rows[0].length() - 1, z).above(), (BlockState)fitting.setValue(property, rotation.rotate(Direction.EAST)), 18);
            }

            if (wood == VanillaWood.OAK) {
                BlockPos last = cell.apply(rows[0].length() - 1, sloop ? 5 : 1).above();
                helper.assertTrue(
                    level.getBlockState(last).is(fitting.getBlock()) && level.getBlockState(cornerPos).getBlock() instanceof FlatBoatFrameBlock,
                    "A flat piece in place of a corner consumed the build"
                );
                BlockState installed = level.getBlockState(last);
                level.setBlock(last, Blocks.AIR.defaultBlockState(), 18);
                level.setBlock(cornerPos, requiredCorner, 18);
                level.setBlock(last, installed, 18);
            }

            String kind = sloop ? "sloop_construction/" : "rowboat/";
            AABB bounds = new AABB(base).inflate(9.0);
            List<Entity> ships = level.getEntities(
                (Entity)null,
                bounds,
                e -> BuiltInRegistries.ENTITY_TYPE
                    .getKey(e.getType())
                    .toString()
                    .equals(sloop ? "yblk_ships:" + kind + wood.getSerializedName() : "yblk_ships:rowing_dinghy")
            );
            helper.assertTrue(ships.size() == (wood.withstandsLava() ? 0 : 1), "Assembly " + kind + wood + ": " + ships.size());
            if (ships.isEmpty()) {
                for (BlockPos pos : BlockPos.betweenClosed(base, base.offset(Math.abs(corner.getX()), 1, Math.abs(corner.getZ())))) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
                }
            } else {
                Entity ship = ships.get(0);
                if (sloop) {
                    DyeColor main = DyeColor.byId(sailIndex++ % 16);
                    DyeColor jib = DyeColor.byId(sailIndex++ % 16);
                    Item[] stages = new Item[]{
                        wood.getStrippedLog(),
                        wood.getDeckItem(),
                        wood.getStrippedLog(),
                        wood.getStrippedLog(),
                        wood.getStrippedLog(),
                        SailWool.item(main),
                        SailWool.item(jib),
                        wood.getRailing(),
                        wood.getRailing(),
                        (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor")),
                        Items.LEAD
                    };
                    int[] counts = new int[]{8, 20, 6, 12, 8, 16, 8, 8, 8, 1, 8};
                    ship.setOldPosAndRot();

                    for (int i = 0; i < counts.length; i++) {
                        Entity hull = ship;
                        ship.tick();
                        var sites = level.getEntitiesOfClass(com.yab1oko.yblkships.drakkar.CabinEntrance.class,
                            ship.getBoundingBox().inflate(12), site -> site.role() == 180 && site.belongsTo(hull));
                        var point = com.yab1oko.yblkships.shipyard.WorkPoint.offset(ship);
                        helper.assertTrue(sites.size() == 1 && sites.get(0).getBoundingBox().contains(
                            ship.position().add(point.yRot((float)-Math.toRadians(ship.getYRot()))).add(0, 7.0 / 16, 0)),
                            "Sloop hammer target " + wood + " stage " + i);
                        ItemStack supplies = new ItemStack(stages[i], counts[i]);
                        builder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(BuiltInRegistries.ITEM.get(
                            ResourceLocation.fromNamespaceAndPath("yblk_ships", "shipwright_hammer"))));
                        builder.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.APPLE));
                        builder.getInventory().setItem(18, supplies);
                        buildStep.accept(sites.get(0), builder);
                        helper.assertTrue(((SloopBuild)ship).step() == i && ((SloopBuild)ship).requirement().getCount() == counts[i]
                            && supplies.getCount() == counts[i] && builder.getOffhandItem().is(Items.APPLE),
                            "Sloop pulled materials from inventory at stage " + i);
                        builder.getInventory().setItem(18, ItemStack.EMPTY);
                        builder.setItemInHand(InteractionHand.OFF_HAND, supplies);

                        for (int j = 0; j < counts[i]; j++) {
                            buildStep.accept(sites.get(0), builder);
                            helper.assertTrue(supplies.getCount() == (builder.getAbilities().instabuild ? counts[i] : counts[i] - j - 1),
                                "Wrong off-hand payment at sloop stage " + i);
                            if (i == 6 && j == 2) {
                                SloopBuild copy = (SloopBuild)ship.getType().create(level);
                                copy.load(ship.saveWithoutId(new CompoundTag()));
                                helper.assertTrue(
                                    copy.step() == i
                                        && copy.requirement().getCount() == counts[i] - j - 1
                                        && copy.requirement().is(stages[i])
                                        && copy.sailColor(false) == main,
                                    "Reload lost jib construction progress for " + wood
                                );
                            }
                        }
                    }

                    builder.getInventory().setItem(18, ItemStack.EMPTY);
                    builder.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                    Vec3 dock = ship.position();
                    ships = level.getEntities(
                        (Entity)null,
                        bounds,
                        e -> e.position().distanceToSqr(dock) < 4.0
                            && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("yblk_ships:sailing_sloop")
                    );
                    helper.assertTrue(
                        ships.size() == 1, "Finished sloops at " + dock + " for " + wood + ": " + ships.size() + ", construction removed=" + ship.isRemoved()
                    );
                    ship = ships.get(0);
                    CompoundTag data = ship.saveWithoutId(new CompoundTag());
                    boolean fabric = data.contains("mainColor");
                    helper.assertTrue(
                        data.getInt(fabric ? "mainColor" : "mainsailDye") == main.getId() && data.getInt(fabric ? "jibColor" : "jibsailDye") == jib.getId(),
                        "Sail wool on " + wood + ": " + main + "/" + jib
                    );
                }

                for (DyeColor color : DyeColor.values()) {
                    for (int use = 0; use < 4; use++) {
                        builder.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(DyeItem.byColor(color)));
                        ship.interact(builder, InteractionHand.MAIN_HAND);
                        CompoundTag saved = ship.saveWithoutId(new CompoundTag());
                        helper.assertTrue(
                            saved.getInt("paint") == color.getId() && saved.contains("HullLivery") && saved.getInt("HullLivery") == color.getId(),
                            "Paint " + color + ", application " + use + " on " + wood
                        );
                    }
                }

                ship.discard();
            }
        }

        helper.succeed();
    }
}
