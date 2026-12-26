package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.commands.CrewManifest;
import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.common.block.AngledBoatFrameBlock;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import com.yab1oko.yblkships.common.block.OarlockBlock;
import com.yab1oko.yblkships.common.block.ProcessedBoatFrame;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.ChartCourse;
import com.yab1oko.yblkships.drakkar.Rigging;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.drakkar.ShipFurnace;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import com.yab1oko.yblkships.drakkar.WeatherDeck;
import com.yab1oko.yblkships.physics.CabinWalls;
import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.shipyard.LargeShipPlan;
import com.yab1oko.yblkships.shipyard.ShipyardPlan;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class DrakkarCheck {
    private static void verifyFrameJoints(GameTestHelper h, ShipyardPlan guide) {
        var world = h.getLevel();
        BlockPos base = h.absolutePos(new BlockPos(4,32,4));
        var pieces = new java.util.ArrayList<>(guide.pieces().stream().filter(p -> p.y()==0).toList());
        for (var rotation : net.minecraft.world.level.block.Rotation.values()) {
            java.util.Collections.reverse(pieces);
            var expected = new java.util.LinkedHashMap<BlockPos,BlockState>();
            var before = new java.util.HashMap<BlockPos,BlockState>();
            try {
                for (var piece : pieces) {
                    var pos = base.offset(new BlockPos(piece.x(),0,piece.z()).rotate(rotation));
                    before.put(pos,world.getBlockState(pos));
                    var state = piece.state().rotate(rotation);
                    expected.put(pos,state);
                    if (state.getBlock() instanceof AngledBoatFrameBlock) {
                        state = state.setValue(AngledBoatFrameBlock.SHAPE,net.minecraft.world.level.block.state.properties.StairsShape.STRAIGHT);
                    }
                    world.setBlock(pos,net.minecraft.world.level.block.Block.updateFromNeighbourShapes(state,world,pos),3);
                }
                expected.forEach((pos,frame) -> {
                    if (frame.getBlock() instanceof AngledBoatFrameBlock) {
                        h.assertTrue(com.yab1oko.yblkships.common.block.FrameTimber.joins(world.getBlockState(pos),frame),
                            "Disconnected frame " + guide + " " + rotation + " at " + pos + " got " + world.getBlockState(pos) + " expected " + frame);
                    }
                });
            } finally { before.forEach((pos,state) -> world.setBlock(pos,state,18)); }
        }
    }

    private static void verifyShipyardGuides(GameTestHelper h) {
        for (ShipyardPlan guide : ShipyardPlan.GUIDES) {
            verifyFrameJoints(h,guide);
            var cells = new java.util.HashMap<BlockPos, BlockState>();
            int fittings = 0;
            for (var piece : guide.pieces()) {
                int row = guide.row(piece.z()), col = guide.column(piece.x());
                h.assertTrue(row >= 0 && row < guide.length() && col >= 0 && col < guide.width(), "Guide cell outside plan");
                var cell = new BlockPos(col, piece.y(), row);
                h.assertTrue(cells.put(cell, piece.state()) == null, "Duplicate guide cell");
                if (piece.y() == 1) {
                    fittings++;
                    boolean cleat = guide.sloop() || guide.large() != null;
                    h.assertTrue(piece.state().is(FrameBlocks.get(cleat ? "cleat" : "oarlock")), "Wrong guide fitting");
                    h.assertTrue(cells.containsKey(cell.below()), "Guide fitting without a frame");
                    boolean west = guide.large() == null ? col == 0 : piece.x() < 0;
                    h.assertTrue(piece.state().getValue(OarlockBlock.FACING) == (west ? Direction.WEST : Direction.EAST),
                        "Guide fitting faces inboard");
                }
            }
            int expected = guide.large() != null ? guide.large().count(LargeShipPlan.Part.CLEAT)
                : guide.drakkar() ? 8 : guide.sloop() ? 4 : 2;
            h.assertTrue(fittings == expected, "Guide fitting count");
        }
    }

    public static void run(GameTestHelper h, Player builder) {
        verifyShipyardGuides(h);
        ServerLevel level = h.getLevel();
        // The 1.21 GameTest structure has a barrier roof. Use clear space above it.
        BlockPos center = h.absolutePos(new BlockPos(4, 18, 4));
        BlockState empty = FrameBlocks.get("watercraft_frame_flat").defaultBlockState();
        InteractionHand hand = InteractionHand.MAIN_HAND;
        BlockPos last = center.offset(2, 1, 1);

        for (int z = 0; z < Drakkar.KEEL.size(); z++) {
            for (int x = 0; x < 3; x++) {
                char kind = Drakkar.KEEL.get(z).charAt(x);
                if (kind != ' ') {
                    BlockPos pos = center.offset(z - Drakkar.KEEL.size() / 2, 0, x - 1);
                    Direction side = z == 0 ? Direction.WEST : (z == Drakkar.KEEL.size() - 1 ? Direction.EAST : (x == 0 ? Direction.NORTH : Direction.SOUTH));
                    BlockState state = kind == 'f'
                        ? empty
                        : (BlockState)FrameBlocks.get("watercraft_frame_angled").defaultBlockState().setValue(AngledBoatFrameBlock.FACING, side);
                    if ((z == 0 || z == Drakkar.KEEL.size()-1) && x != 1)
                        state = state.setValue(AngledBoatFrameBlock.FACING,x == 0 ? Direction.NORTH : Direction.SOUTH);
                    level.setBlock(pos, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(state,level,pos), 3);

                    for (int step = 0; step < 4; step++) {
                        ShipyardCheck.equipBuilder(builder, new ItemStack(Items.BIRCH_PLANKS, 4));
                        level.getBlockState(pos).useItemOn(builder.getItemInHand(hand),level, builder, hand, new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
                    }

                    if (Drakkar.needsOarlock(z, x) && !pos.above().equals(last)) {
                        level.setBlock(pos.above(), (BlockState)FrameBlocks.get("oarlock").defaultBlockState().setValue(OarlockBlock.FACING, side), 18);
                    }
                }
            }
        }

        h.assertTrue(level.getEntitiesOfClass(Drakkar.class, new AABB(center).inflate(3.0)).isEmpty(), "Premature launch");
        BlockState lock = (BlockState)FrameBlocks.get("oarlock").defaultBlockState().setValue(OarlockBlock.FACING, Direction.SOUTH);
        level.setBlock(last, lock, 18);
        lock.getBlock().setPlacedBy(level, last, lock, builder, new ItemStack(lock.getBlock()));
        List<Drakkar> ships = level.getEntitiesOfClass(Drakkar.class, new AABB(center).inflate(3.0));
        h.assertTrue(ships.size() == 1 && level.isEmptyBlock(center), "Drakkar keel");
        Drakkar ship = ships.get(0);
        Vec3 keelPosition = ship.position();

        for (int tick = 0; tick < 5; tick++) {
            ship.tick();
        }

        h.assertTrue(keelPosition.distanceToSqr(ship.position()) < 1.0E-8, "Unfinished drakkar moved off its shipyard");
        Item oar = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "oar"));
        h.assertTrue(ship.wood().getDeckItem() == Items.BIRCH_PLANKS && ship.cloth() == DyeColor.WHITE, "Birch hull and white default sail");
        Item[] items = new Item[]{
            Items.BIRCH_PLANKS,
            oar,
            Items.STRIPPED_BIRCH_LOG,
            Items.RED_WOOL,
            Items.LEAD,
            (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor"))
        };
        int[] costs = new int[]{24, 8, 3, 12, 2, 1};

        for (int i = 0; i < items.length; i++) {
            h.assertTrue(ship.stage() == (i == 5 ? 6 : i), "Drakkar stage " + i);
            h.assertTrue(ship.buildStep() == i + 1 && ship.buildSteps() == items.length, "Drakkar HUD step " + i);

            for (int n = 0; n < costs[i]; n++) {
                ShipyardCheck.equipBuilder(builder, new ItemStack(items[i]));
                ship.interact(builder, hand);
                if (i == 3 && n == 0) {
                    CompoundTag saved = ship.saveWithoutId(new CompoundTag());
                    ship.load(saved);
                    ShipyardCheck.equipBuilder(builder, new ItemStack(Items.BLUE_WOOL));
                    ship.interact(builder, hand);
                    h.assertTrue(builder.getOffhandItem().getCount() == 1 && ship.cloth() == DyeColor.RED, "Mixed wool was consumed");
                }
            }
        }

        h.assertTrue(ship.ready() && ship.cloth() == DyeColor.RED, "Completed red drakkar");
        builder.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        builder.setItemInHand(hand,new ItemStack(Items.IRON_BLOCK));
        h.assertTrue(ship.interact(builder,hand).consumesAction() && ship.ironBow(),"Fit iron bow");
        h.assertTrue(ship.maxHull()==50F,"Armoured hull strength");
        h.assertTrue(ship.saveWithoutId(new CompoundTag()).getBoolean("IronBow"),"Iron bow missing in save");
        Vec3 original = ship.position();
        BlockPos pool = center.above(8);
        BlockState old = level.getBlockState(pool);
        int age = ship.tickCount;
        CompoundTag state = ship.saveWithoutId(new CompoundTag());
        state.putInt("HullWetSeconds", 1199);
        ship.load(state);
        ship.setPos(pool.getX() + 0.5, pool.getY() + 0.25, pool.getZ() + 0.5);
        ship.tickCount = 20 - Math.floorMod(ship.getId(), 20);
        ship.growth().tick();
        h.assertTrue(ship.growth().moss() == 0, "Dry hull grew moss");
        h.assertTrue(ship.ironBow(),"Lost iron bow on load");
        level.setBlock(pool,Blocks.BLUE_ICE.defaultBlockState(),2);
        com.yab1oko.yblkships.physics.HullCollision.moveFraction(ship,ship.hull(),new Vec3(0,0,.03),0);
        h.assertTrue(level.getBlockState(pool).isAir(),"Plated hull stopped on blue ice");
        level.setBlock(pool, Blocks.WATER.defaultBlockState(), 2);
        ship.growth().tick();
        h.assertTrue(Integer.bitCount(ship.growth().moss()) == 1, "First wet growth interval");
        int patch = ship.growth().moss();
        state = ship.saveWithoutId(new CompoundTag());
        h.assertTrue(ship.growth().shells() == 0, "Shells appeared on fresh moss");
        for (int interval = 0; interval < 64 && ship.growth().shells() != 63; interval++) {
            int before = ship.growth().moss();
            int previous = ship.growth().shells();
            for (int second = 0; second < 1200; second++) {
                ship.tickCount += 20;
                ship.growth().tick();
            }
            int after = ship.growth().shells();
            h.assertTrue((after & ~before) == 0 && Integer.bitCount(after ^ previous) <= 1, "Invalid colony transition");
            h.assertTrue(Integer.bitCount(ship.growth().moss()) == Math.min(6, Integer.bitCount(before)+1), "Wet interval missed moss");
        }
        h.assertTrue(ship.growth().shells() == 63, "No natural colonies on wet hull");
        state.putInt("HullGrowth", patch | patch << 6);
        ship.load(state);
        h.assertTrue(ship.growth().shells() == patch, "Shells lost on reload");
        builder.setItemInHand(hand, new ItemStack(Items.SHEARS));
        h.assertTrue(ship.interact(builder, hand).consumesAction() && ship.growth().moss() == 0 && ship.growth().shells() == 0, "Could not clean hull");
        ship.tickCount = age;
        ship.setPos(original);
        level.setBlock(pool, old, 2);
        verifyHardware(h, builder, ship, ship.hardware(), 10, Items.SHIELD);
        builder.setItemInHand(hand, new ItemStack(Items.BLUE_DYE));
        ship.interact(builder, hand);
        builder.setShiftKeyDown(true);
        builder.setItemInHand(hand, new ItemStack(Items.WHITE_DYE));
        ship.interact(builder, hand);
        builder.setShiftKeyDown(false);
        Vec3 frontStation = Drakkar.stationPoint(0).add(0,.3,0).yRot(-ship.getYRot() * (float) (Math.PI / 180.0));

        for (Item item : ShipyardCheck.referenceStations()) {
            builder.setItemInHand(hand, new ItemStack(item));
            builder.setPos(ship.position().add(frontStation));
            ship.interactAt(builder, frontStation, hand);
            ship.load(ship.saveWithoutId(new CompoundTag()));
            h.assertTrue(ship.fitting(0).is(item), "Drakkar station lost on reload: " + item);
            builder.setShiftKeyDown(true);
            builder.setItemInHand(hand, new ItemStack(Items.IRON_AXE));
            builder.setPos(ship.position().add(frontStation));
            ship.interactAt(builder, frontStation, hand);
            builder.setShiftKeyDown(false);
            h.assertTrue(ship.fitting(0).isEmpty(), "Drakkar station removal: " + item);
        }

        for (int i = 0; i < 4; i++) {
            builder.setItemInHand(hand, new ItemStack(Items.CRAFTING_TABLE));
            Vec3 at = Drakkar.stationPoint(i).add(0,.3,0).yRot((float)-Math.toRadians(ship.getYRot()));
            builder.setPos(ship.position().add(at));
            ship.interactAt(builder, at, hand);
        }

        ship.load(ship.saveWithoutId(new CompoundTag()));

        for (int i = 0; i < 4; i++) {
            h.assertTrue(ship.fitting(i).is(Items.CRAFTING_TABLE), "Saved deck slot " + i);
        }

        h.assertTrue(ship.paint() == DyeColor.BLUE.getId() && ship.cloth() == DyeColor.WHITE, "Independent paint channels");
        builder.setItemInHand(hand, new ItemStack(Items.WATER_BUCKET));
        ship.interact(builder, hand);
        ship.load(ship.saveWithoutId(new CompoundTag()));
        h.assertTrue(ship.paint() == -1 && ship.livery() == -1 && ship.cloth() == DyeColor.WHITE, "Hull wash left a tint");
        builder.setItemInHand(hand, new ItemStack(Items.LEAD));
        ship.interact(builder, hand);
        ship.load(ship.saveWithoutId(new CompoundTag()));
        Vec3 point = Drakkar.stationPoint(1).add(0,.3,0).yRot((float)-Math.toRadians(ship.getYRot()));
        builder.setPos(ship.position().add(point));
        builder.setItemInHand(hand, new ItemStack(Items.CRAFTING_TABLE));
        ship.interactAt(builder, point, hand);
        ship.load(ship.saveWithoutId(new CompoundTag()));
        h.assertTrue(ship.fitting(1).is(Items.CRAFTING_TABLE), "Deck station after reload");
        builder.setItemInHand(hand, new ItemStack(Items.LEAD));
        builder.setShiftKeyDown(true);
        builder.setItemInHand(hand, ItemStack.EMPTY);
        ship.interact(builder, hand);
        h.assertTrue(ship.raised(), "Raise sail after launch");
        ship.interact(builder, hand);
        h.assertTrue(!ship.raised(), "Lower sail");
        ship.load(ship.saveWithoutId(new CompoundTag()));
        h.assertTrue(!ship.raised(), "Furled sail after reload");
        ship.interact(builder, hand);
        h.assertTrue(ship.raised(), "Hoist sail");
        builder.setShiftKeyDown(false);
        builder.setItemInHand(hand, new ItemStack(Items.LEAD));
        Vec3 before = ship.position();
        ship.move(MoverType.SELF, new Vec3(1.0, 0.0, 0.0));
        h.assertTrue(ship.anchored() && !ship.anchorHolding() && !ship.position().equals(before), "Anchor after reload");
        ship.interact(builder, hand);
        h.assertTrue(!ship.anchored(), "Raising anchor");
        builder.setItemInHand(hand, ItemStack.EMPTY);
        Player pilot = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        pilot.moveTo(ship.position());
        ship.tick();
        List<CabinEntrance> seats = h.getLevel()
            .getEntitiesOfClass(CabinEntrance.class, ship.getBoundingBox().inflate(6.0), target -> target.role() >= 90 && target.role() < 95);
        var stations = level.getEntitiesOfClass(CabinEntrance.class, ship.getBoundingBox().inflate(5), target -> target.belongsTo(ship));
        var loom = stations.stream().filter(t->t.role()==ChartCourse.ROLE).findFirst().orElseThrow();
        h.assertTrue(ChartCourse.accessible(pilot,loom),"Drakkar loom unreachable");
        var animal=net.minecraft.world.entity.EntityType.COW.create(level);
        animal.setPos(ship.position().add(Vec3.directionFromRotation(0,ship.getYRot()).scale(ship.hull().halfLength())));
        float health=animal.getHealth();
        level.addFreshEntity(animal);
        com.yab1oko.yblkships.drakkar.HullEquipment.strike(ship,ship.hull(),Vec3.directionFromRotation(0,ship.getYRot()).scale(.2));
        h.assertTrue(animal.getHealth()<health,"Iron bow missed a mob");
        animal.setPos(ship.position());
        pilot.getAbilities().mayBuild=true;
        animal.setLeashedTo(pilot,true);
        h.assertTrue(ship.interact(pilot,hand).consumesAction() && animal.getVehicle()==ship
            && !animal.isLeashed() && ship.getControllingPassenger()==null,"Leashed animal boarding failed");
        animal.stopRiding();
        h.assertTrue(com.yab1oko.yblkships.physics.DeckWalking.putOnDeck(ship,animal,ship.position()),"Cannot put cow on deck");
        animal.setDeltaMovement(.02,-.08,0);
        animal.setPos(animal.position().add(0,-.10,0));
        ship.deck.advance();
        h.assertTrue(animal.onGround() && Math.abs(animal.getY()-ship.getY()-ship.getBbHeight())<.01
            && animal.getDeltaMovement().x>.01,"Walking cow fell through deck or lost movement");
        animal.discard();
        var mast = stations.stream().filter(target -> target.role()==95).findFirst().orElseThrow();
        h.assertTrue(stations.stream().filter(target -> target.role()>=150 && target.role()<154).count()==4, "Missing drakkar stations");
        for (var target : stations) {
            if (target.role()>=150 && target.role()<154)
                h.assertTrue(!target.getBoundingBox().inflate(.10).intersects(mast.getBoundingBox()), "Mast covers the chest slot");
        }
        CabinEntrance helm = seats.stream().filter(target -> target.role() == 90).findFirst().orElseThrow();
        h.assertTrue(!ship.interact(pilot, hand).consumesAction() && !pilot.isPassenger(), "Bare hull claimed the helm");

        for (int i = 1; i <= 4; i++) {
            int role = 90 + i;
            CabinEntrance target = seats.stream().filter(part -> part.role() == role).findFirst().orElseThrow();
            Player passenger = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
            passenger.moveTo(target.position());
            target.interact(passenger, hand);
            h.assertTrue(passenger.getVehicle() == ship && ship.getControllingPassenger() == null, "Bench claimed helm: " + i);
        }

        pilot.moveTo(helm.position());
        helm.interact(pilot, hand);
        h.assertTrue(pilot.getVehicle() == ship && ship.getControllingPassenger() == pilot, "Targeted helm");
        Player extra = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        helm.interact(extra, hand);
        h.assertTrue(extra.getVehicle() != ship && ship.getControllingPassenger() == pilot, "Full crew or helm changed");
        ship.ejectPassengers();
        ship.discard();
        Coaster coaster = (Coaster)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(Coaster.ID)).create(h.getLevel());
        h.assertTrue(coaster != null, "Coaster registered");

        for (VanillaWood wood : VanillaWood.values()) {
            coaster.setWood(wood);
            coaster.load(coaster.saveWithoutId(new CompoundTag()));
            h.assertTrue(coaster.wood() == wood, "Saved coaster wood " + wood);
        }

        builder.setItemInHand(hand, new ItemStack(Items.LEAD));
        coaster.interact(builder, hand);
        coaster.load(coaster.saveWithoutId(new CompoundTag()));
        Vec3 atAnchor = coaster.position();
        coaster.move(MoverType.SELF, new Vec3(1.0, 0.0, 0.0));
        h.assertTrue(coaster.anchored() && !coaster.anchorHolding() && !atAnchor.equals(coaster.position()), "Anchor must descend before holding");
        BlockPos bed = BlockPos.containing(coaster.anchorOrigin()).below(3);
        var oldBed = h.getLevel().getBlockState(bed);
        try {
            h.getLevel().setBlock(bed, Blocks.STONE.defaultBlockState(), 2);
            for (int i = 0; i < 140; i++) coaster.advanceAnchor();
            h.assertTrue(coaster.anchorHolding(), "Anchor did not catch the solid bottom");
            var rope = new com.yab1oko.yblkships.physics.AnchorLine();
            Vec3 eye = new Vec3(0, -5, 0);
            for (int t = 0; t < 200; t++) {
                Vec3[] line = rope.sample(t, .5F, Vec3.ZERO, eye, new Vec3(.08, 0, 0));
                h.assertTrue(line[0].equals(Vec3.ZERO) && line[line.length-1].equals(eye), "Rope endpoint drift");
                for (int i = 1; i < line.length; i++)
                    h.assertTrue(line[i].distanceTo(line[i-1]) < .45, "Stretched anchor line");
                if (t == 199) h.assertTrue(line[line.length/2].x > .01, "Rope did not respond to flow");
            }
            var net = new com.yab1oko.yblkships.physics.NetCloth();
            for (int i = 0; i < 80; i++) net.advance(1, 1, .5F);
            h.assertTrue(net.displacement(0, 0, 1) == 0 && net.displacement(0, 1, 1) > 1
                && net.displacement(8, 1, 1) > net.displacement(-8, 1, 1), "Net tension and side drift");
            for (int i = 0; i < 120; i++) net.advance(0, 0, 0);
            h.assertTrue(Math.abs(net.displacement(0, 1, 1)) < .01, "Net must settle when stowed");
            Vec3 held = coaster.position();
            coaster.move(MoverType.SELF, new Vec3(.25, 0, 0));
            h.assertTrue(held.equals(coaster.position()), "Grounded anchor slipped");
        } finally {
            h.getLevel().setBlock(bed, oldBed, 2);
        }
        coaster.interact(builder, hand);
        h.assertTrue(!coaster.anchored(), "Coaster raises anchor");
        Player walker = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);

        for (float yaw : new float[]{0.0F, 62.0F, 175.0F}) {
            coaster.setYRot(yaw);
            float rotation = -yaw * (float) (Math.PI / 180.0);
            Vec3 intoCabin = new Vec3(0.0, 0.0, -0.85).yRot(rotation);

            for (double xx : new double[]{-0.7, 0.87}) {
                walker.setPos(coaster.position().add(new Vec3(xx, 2.85, -2.35).yRot(rotation)));
                CabinWalls walls = CabinWalls.COASTER;
                h.assertTrue(walls.clip(walker, coaster, intoCabin, false).length() < 0.4, "Airborne walker must hit the closed cabin at yaw " + yaw);
                if (xx < 0.0) {
                    h.assertTrue(walls.clip(walker, coaster, intoCabin, true).length() < 0.4, "Opening door must preserve adjacent wall");
                }
            }

            walker.setPos(coaster.position().add(new Vec3(0.87, coaster.floorHeight(-3.0), -2.35).yRot(rotation)));
            h.assertTrue(CabinWalls.COASTER.clip(walker, coaster, intoCabin, true).distanceTo(intoCabin) < 0.001, "Open doorway must admit standing walker");
        }

        coaster.discard();
        checkLargeShips(h, builder);
        h.succeed();
    }

    private static void verifyYardWalk(GameTestHelper h, Entity ship, boolean brig) {
        Player walker = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        float yaw = (float)-Math.toRadians(ship.getYRot());
        CabinWalls walls = brig ? CabinWalls.BRIG : CabinWalls.COASTER;
        double offset = brig ? 0 : -0.65;
        for (int sign : new int[]{-1, 1}) {
            double y = (brig ? 1.25 : ((Coaster)ship).floorHeight(0)) + offset;
            walker.setPos(ship.position().add(new Vec3(0.8, y, 0).yRot(yaw)));
            for (int i = 0; i < (brig ? 32 : 20); i++) {
                walker.setOnGround(true);
                Vec3 request = new Vec3(0, -0.08, sign * 0.18).yRot(yaw);
                Vec3 move = walls.clipConstruction(walker, ship, request, 1, offset);
                h.assertTrue(move.horizontalDistance() > 0.175, "Blocked on bare deck at " + i + ", direction " + sign);
                walker.setPos(walker.position().add(move));
            }
        }
    }

    private static void verifySideSeat(GameTestHelper h, Entity ship, int role) {
        ship.tick();
        var seats = h.getLevel().getEntitiesOfClass(com.yab1oko.yblkships.drakkar.CabinEntrance.class,
            ship.getBoundingBox().inflate(12), site -> site.role() == role && site.belongsTo(ship));
        h.assertTrue(seats.size() == 1, "Expected one side seat " + role);
        Player guest = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        var seat = seats.get(0);
        guest.setPos(seat.position());
        seat.interact(guest, InteractionHand.MAIN_HAND);
        try {
            h.assertTrue(guest.getVehicle() == ship && ship.getControllingPassenger() != guest, "Guest took the helm or failed to board");
            ship.positionRider(guest);
            h.assertTrue(guest.distanceTo(seat) < 0.8, "Guest moved away from seat");
            float yaw = ship.getYRot() + 170;
            guest.setYRot(yaw);
            ship.onPassengerTurned(guest);
            h.assertTrue(Math.abs(guest.getYRot() - yaw) < 0.01, "Passenger view clamped");
        } finally {
            guest.stopRiding();
        }
        h.assertTrue(!guest.isPassenger(), "Side seat did not release guest");
    }

    private static void verifyHardware(GameTestHelper h, Player player, Entity ship, ShipHardware hardware, int count, Item fitting) {
        InteractionHand hand = InteractionHand.MAIN_HAND;
        if (count > 0) {
            float capacity = ship instanceof Drakkar d ? d.maxHull() : 0;
            h.assertTrue(!hardware.installed(0), "New hull supplied free equipment");
            if (fitting != Items.SHIELD) verifySideSeat(h, ship, 130 + count - 1);
            player.setItemInHand(hand, new ItemStack(fitting));
            hardware.use(count - 1, player, hand);
            ship.load(ship.saveWithoutId(new CompoundTag()));
            if (ship instanceof Drakkar d) h.assertTrue(d.maxHull()==capacity+2,"Shield strength after reload");
            h.assertTrue(hardware.installed(count - 1) && (count == 1 || !hardware.installed(0)), "Optional mount persisted in wrong position");
            if (fitting != Items.SHIELD) {
                h.assertTrue(h.getLevel().getEntitiesOfClass(CabinEntrance.class, ship.getBoundingBox().inflate(12),
                    s -> s.belongsTo(ship) && s.role() >= 170 && s.role() < 174).isEmpty(), "Duplicate side seat");
                int slot = count - 1;
                player.setItemInHand(hand, ItemStack.EMPTY);
                player.setShiftKeyDown(false);
                float rest = ship.getYRot() + (hardware.point(slot).x < 0.0 ? 90.0F : -90.0F);
                Player gunner = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
                gunner.getAbilities().mayBuild = true;
                gunner.setPos(hardware.worldPoint(slot));
                hardware.use(slot, gunner, hand);
                hardware.gunCommand(gunner,slot,ShipHardware.GUN_AIM,4,6,0);
                h.assertTrue(hardware.elevation(slot)==4 && hardware.traverse(slot)==6,"Initial aim rejected");
                gunner.stopRiding();
                gunner.setYRot(rest - 12);
                gunner.setXRot(17);
                hardware.use(slot,gunner,hand);
                h.assertTrue(hardware.elevation(slot)==4 && hardware.traverse(slot)==6,"Boarding changed saved bearing");
                gunner.stopRiding();
                player.setItemInHand(hand, new ItemStack((ItemLike)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannonball"))));
                hardware.use(slot, player, hand);
                ship.load(ship.saveWithoutId(new CompoundTag()));
                h.assertTrue(
                    hardware.loaded(slot) && hardware.elevation(slot) == 4 && hardware.traverse(slot) == 6,
                    "Aimed and loaded gun must persist"
                );
                player.setItemInHand(hand, new ItemStack(Items.FLINT_AND_STEEL));
                h.assertTrue(hardware.use(slot, player, hand).consumesAction() && hardware.loaded(slot), "Ignition must light the loaded gun");
                for (int burn = 0; burn < ShipHardware.FUSE_TICKS; burn++) {
                    hardware.tick();
                }

                h.assertTrue(!hardware.loaded(slot), "Lit gun must fire after the fuse");
                h.assertTrue(hardware.cooldown(slot) == ShipHardware.COOLDOWN_TICKS, "Missing reload delay");
                h.assertTrue(hardware.elevation(slot) == 4 && hardware.traverse(slot) == 6, "Firing changed saved aim");
            }

            player.setItemInHand(hand, new ItemStack(Items.IRON_AXE));
            player.setShiftKeyDown(true);
            hardware.use(count - 1, player, hand);
            player.setShiftKeyDown(false);
            h.assertTrue(!hardware.installed(count - 1), "Could not remove fitting");
            if (ship instanceof Drakkar d) h.assertTrue(d.maxHull()==capacity,"Removing shield restores strength");
            if (fitting != Items.SHIELD) {
                player.setItemInHand(hand,new ItemStack(fitting));
                hardware.use(count-1,player,hand);
                ship.tick();
                var part = h.getLevel().getEntitiesOfClass(CabinEntrance.class,ship.getBoundingBox().inflate(12),
                    s -> s.belongsTo(ship) && s.role()==130+count-1).get(0);
                player.setPos(part.position());
                float wear = ((com.yab1oko.yblkships.drakkar.WoodenShip)ship).damageFraction();
                part.hurt(ship.damageSources().playerAttack(player), 100F);
                h.assertTrue(!hardware.installed(count-1) && ship.isAlive()
                    && ((com.yab1oko.yblkships.drakkar.WoodenShip)ship).damageFraction()==wear, "Mount attack damaged ship");
            }
        }

        if (ship instanceof Drakkar) {
            Vec3 previous = player.position();
            float yaw = player.getYRot(), pitch = player.getXRot();
            Vec3 foot = hardware.cleats().get(0);
            for (var item : List.of(Items.LANTERN, Items.SOUL_LANTERN, Items.BELL)) {
                Vec3 local = item == Items.BELL ? Rigging.bell(ship, hardware)
                    : Rigging.point(foot,Rigging.head(ship,foot,1),.375,.16,0);
                Vec3 at = ship.position().add(local.yRot(-ship.getYRot() * (float)Math.PI/180));
                player.setPos(at.add(0,-player.getEyeHeight(),-1));
                player.setYRot(0);
                player.setXRot(0);
                player.setItemInHand(hand, new ItemStack(item));
                int id = Rigging.target(player,ship);
                h.assertTrue(id>=0 && Rigging.use(player,ship,id), "Install " + item);
                String key = item==Items.BELL ? "Bell" : "Lamp"+id;
                ship.load(ship.saveWithoutId(new CompoundTag()));
                h.assertTrue(Rigging.item(hardware.equipment().getInt(key))==item && hardware.equipment().contains(key), "Restore " + item);
                player.setItemInHand(hand, ItemStack.EMPTY);
                if (item==Items.BELL) h.assertTrue(Rigging.use(player,ship,id), "Ring bell");
                player.setShiftKeyDown(true);
                player.setPos(player.position().add(0,item==Items.BELL ? 0 : -.23,0));
                h.assertTrue(Rigging.use(player,ship,id) && !Rigging.use(player,ship,id), "Remove exactly once " + item);
                player.setShiftKeyDown(false);
            }
            player.setPos(previous);
            player.setYRot(yaw);
            player.setXRot(pitch);
        }
        ItemStack sign = new ItemStack(Items.NAME_TAG);
        sign.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Северный ветер 123456"));
        player.setItemInHand(hand, sign);
        ship.interact(player, hand);
        h.assertTrue(ship.hasCustomName() && "Северный ветер 1".equals(ship.getCustomName().getString()), "Name length limit");
        BlockPos pos = BlockPos.containing(ship.position().add(3.0, 1.0, 0.0));
        ship.level().setBlockAndUpdate(pos, Blocks.OAK_FENCE.defaultBlockState());
        int expected = ship instanceof Brig ? 8 : 4;
        h.assertTrue(hardware.cleats().size() == expected, "Cleat count");
        if (ship instanceof Drakkar) {
            CompoundTag current = ship.saveWithoutId(new CompoundTag());
            CompoundTag legacy = current.copy();
            CompoundTag fittings = legacy.getCompound("ShipHardware");
            fittings.remove("Equipment");
            fittings.putInt("Cleat", 3);
            fittings.putLong("Post", pos.asLong());
            fittings.putDouble("Length", 5.5);
            ship.load(legacy);
            h.assertTrue(hardware.lines().size() == 1, "Legacy mooring count");
            var line = hardware.lines().get(0);
            h.assertTrue(line.index() == 3 && pos.equals(line.dock()) && line.length() == 5.5,
                "Legacy stern mooring moved to a different cleat or lost its length");
            ship.load(current);
        }

        for (int i = 0; i < expected; i++) {
            player.setItemInHand(hand, new ItemStack(Items.LEAD));
            hardware.use(count + i, player, hand);
            h.assertTrue(ShipHardware.tie(player, hand, pos).consumesAction(), "Line attachment");
            ship.load(ship.saveWithoutId(new CompoundTag()));
            h.assertTrue(hardware.post().filter(pos::equals).isPresent(), "Mooring lost on reload");
            player.setItemInHand(hand, ItemStack.EMPTY);
            h.assertTrue(hardware.cleat().equals(hardware.cleats().get(i)), "Incorrect mooring position after reload");
            if (i == 0) {
                player.setItemInHand(hand, new ItemStack(Items.LEAD));
                hardware.use(count + 1, player, hand);
                h.assertTrue(ShipHardware.tie(player, hand, pos).consumesAction(), "Second line");
                ship.load(ship.saveWithoutId(new CompoundTag()));
                h.assertTrue(hardware.lines().size() == 2, "Two lines persisted");
                var first = hardware.lines().get(0);
                var other = hardware.lines().get(1);
                player.setItemInHand(hand,new ItemStack(Items.STRING));
                hardware.use(count,player,hand);
                double paidOut = Math.min(12,first.length()+.5);
                h.assertTrue(Math.abs(hardware.lines().get(0).length()-paidOut)<1e-6 && hardware.lines().get(1).equals(other),"Adjust one mooring");
                player.setShiftKeyDown(true);
                hardware.use(count,player,hand);
                player.setShiftKeyDown(false);
                ship.load(ship.saveWithoutId(new CompoundTag()));
                h.assertTrue(Math.abs(hardware.lines().get(0).length()-Math.max(1,paidOut-.5))<1e-6
                    && hardware.lines().get(0).paid()==first.paid() && player.getItemInHand(hand).getCount()==1,"Reef and persist without spending string");
                player.setItemInHand(hand, ItemStack.EMPTY);
                hardware.use(count + 1, player, hand);
                h.assertTrue(hardware.lines().size() == 1 && hardware.lines().get(0).index() == 0, "Independent release");
            }
            hardware.use(count + i, player, hand);
            h.assertTrue(hardware.post().isEmpty(), "Mooring release");

        }

        hardware.tick();
        Player swimmer = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);

        for (int i = 0; i < hardware.ladders().size(); i++) {
            Vec3 foot = ship.position().add(hardware.ladders().get(i).yRot(-ship.getYRot() * (float) (Math.PI / 180.0)));
            swimmer.setPos(foot);
            swimmer.setDeltaMovement(Vec3.ZERO);
            hardware.use(count + expected + i, swimmer, hand);
            Vec3 posOnDeck = swimmer.position().subtract(ship.position()).yRot(ship.getYRot() * (float) (Math.PI / 180.0));
            if (hardware.ladders().get(i).y > 1.0) {
                if (ship instanceof Brig brig) {
                    h.assertTrue(brig.onCabinRoof(posOnDeck) && Math.abs(posOnDeck.y-Brig.ROOF_HEIGHT-.025)<.001,
                        "Ladder must land on the brig helm deck");
                    hardware.use(count + expected + i,swimmer,hand);
                    Vec3 back=swimmer.position().subtract(ship.position()).yRot(ship.getYRot() * (float)(Math.PI / 180.0));
                    h.assertTrue(brig.onDeck(back) && back.z > -5.9 && Math.abs(back.y-brig.deckHeight(back.z)-.035)<.001,
                        "Descending must land clear of the cabin wall");
                } else {
                    h.assertTrue(posOnDeck.y >= Coaster.ROOF_HEIGHT && posOnDeck.z < -2.9, "Ladder must land on cabin roof");
                }
            } else {
                h.assertTrue(swimmer.position().distanceToSqr(foot) < 1e-8 && swimmer.getDeltaMovement().y > 0,
                    "Boarding starts on the bottom rung");
                Vec3 local = hardware.ladders().get(i);
                double floor = ship instanceof Brig b ? b.deckHeight(local.z) : ((Coaster)ship).floorHeight(local.z);
                for (int tick = 0; tick < 30; tick++) {
                    Vec3 delta = swimmer.getDeltaMovement().subtract(ship.getDeltaMovement());
                    h.assertTrue(delta.length() <= .26, "No teleport over the railing");
                    swimmer.setPos(swimmer.position().add(delta));
                    swimmer.setDeltaMovement(Vec3.ZERO);
                    hardware.use(count + expected + i, swimmer, hand);
                    if (swimmer.getDeltaMovement().lengthSqr() < 1e-9) break;
                }
                Vec3 end = swimmer.position().subtract(ship.position()).yRot(ship.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD);
                h.assertTrue(Math.abs(end.y - floor) < .06 && Math.signum(end.x) == Math.signum(local.x)
                    && (ship instanceof Brig b ? b.onDeck(end) : ((Coaster)ship).onWalkableDeck(end)),
                    "Continuous climb must finish inboard on the same side");
                swimmer.setPos(foot);
                swimmer.setShiftKeyDown(true);
                hardware.use(count + expected + i, swimmer, hand);
                h.assertTrue(swimmer.getDeltaMovement().lengthSqr() < 1e-9, "Sneaking cancels boarding");
                swimmer.setShiftKeyDown(false);
            }
        }

        if (ship instanceof Coaster coaster) {
            for (Vec3 foot : hardware.ladders()) {
                if (!(foot.y > 1.0)) {
                    double side = Math.signum(foot.x);
                    Vec3 local = new Vec3(side * 2.03, 0.0, foot.z);
                    DeckWalking.Contact contact = new DeckWalking.Contact(local);
                    Vec3 feet = local.add(0.0, coaster.floorHeight(foot.z), 0.0);
                    swimmer.setPos(ship.position().add(feet.yRot(-ship.getYRot() * (float) (Math.PI / 180.0))));
                    swimmer.setYRot(ship.getYRot() - (float)(side * 90.0));
                    contact.keys = 1;
                    boolean retained = DeckWalking.step(swimmer, ship, contact);
                    Vec3 rung = swimmer.position().subtract(ship.position()).yRot(ship.getYRot() * (float) (Math.PI / 180.0));
                    h.assertTrue(
                        !retained && Math.abs(rung.x - foot.x) < 0.01 && Math.abs(rung.z - foot.z) < 0.01 && swimmer.getDeltaMovement().y < 0.0,
                        "Step from the deck onto the matching side ladder"
                    );
                }
            }
        }

        ship.level().removeBlock(pos, false);
    }

    private static void checkLargeShips(GameTestHelper h, Player player) {
        ServerLevel level = h.getLevel();
        InteractionHand hand = InteractionHand.MAIN_HAND;
        BlockPos center = h.absolutePos(new BlockPos(4, 38, 4));
        VanillaWood wood = VanillaWood.BAMBOO;

        for (LargeShipPlan plan : LargeShipPlan.values()) {
            if (plan != LargeShipPlan.FISHING_LAUNCH) {
                for (Direction forward : new Direction[]{Direction.SOUTH, Direction.EAST}) {
                    for (LargeShipPlan.Piece piece : plan.pieces) {
                        level.setBlock(LargeShipPlan.position(center, forward, piece), plan.state(piece, wood, forward), 2);
                    }

                    for (var piece : plan.pieces) {
                        if (piece.part()!=LargeShipPlan.Part.SIDE) continue;
                        BlockPos at = LargeShipPlan.position(center,forward,piece);
                        BlockState frame = level.getBlockState(at);
                        h.assertTrue(net.minecraft.world.level.block.Block.updateFromNeighbourShapes(frame,level,at) == frame,
                            "Unstable bend " + plan + " " + piece + " " + forward);
                    }
                    Item anchor = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor"));
                    ShipyardCheck.equipBuilder(player, new ItemStack(anchor, 2));
                    BlockPos end = LargeShipPlan.position(center, forward, plan.pieces.get(plan.pieces.size() - plan.count(LargeShipPlan.Part.CLEAT) - 1));
                    BlockState missing = level.getBlockState(end);
                    level.setBlock(end, Blocks.AIR.defaultBlockState(), 2);
                    BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(center), Direction.UP, center, false);
                    InteractionResult failure = level.getBlockState(center).useItemOn(player.getItemInHand(hand),level, player, hand, hit).result();
                    h.assertTrue(
                        failure == InteractionResult.FAIL && !level.isEmptyBlock(center) && player.getOffhandItem().getCount() == 2,
                        "Incomplete large frame consumed"
                    );
                    IntegerProperty processing = ((ProcessedBoatFrame)missing.getBlock()).getProcessingProperty();
                    level.setBlock(end, (BlockState)missing.setValue(processing, (Integer)missing.getValue(processing) - 1), 2);
                    ShipyardCheck.equipBuilder(player, new ItemStack(wood.getDeckItem(), 64));
                    BlockHitResult finishHit = new BlockHitResult(Vec3.atCenterOf(end), Direction.UP, end, false);
                    InteractionResult finished = level.getBlockState(end).useItemOn(player.getItemInHand(hand),level, player, hand, finishHit).result();
                    h.assertTrue(
                        finished.consumesAction() && level.isEmptyBlock(center),
                        "Last plank did not start "
                            + plan
                            + " facing "
                            + forward
                            + " at "
                            + center
                            + " result "
                            + finished
                            + " neighbors "
                            + level.getEntities((Entity)null, new AABB(center).inflate(9.0))
                    );
                    AABB area = new AABB(center).inflate(3.0);
                    List<Entity> ships = level.getEntities((Entity)null, area, e -> e instanceof WeatherDeck.Owner);
                    h.assertTrue(ships.size() == 1, "Expected one large hull " + plan);
                    Entity hull = ships.get(0);
                    h.assertTrue(hull.getDirection() == forward, "Shipyard bow points the wrong way for " + plan + " facing " + forward);
                    ShipAssembly assembly = ((ShipAssembly.Hull)hull).assembly();
                    h.assertTrue(assembly.stage() == 0, "Keel started fully equipped");
                    verifyYardWalk(h, hull, hull instanceof Brig);
                    Item[] steps = new Item[]{
                        wood.getDeckItem(),
                        BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "watercraft_frame_full")),
                        wood.getStrippedLog(),
                        wood.getStrippedLog(),
                        Items.BLUE_WOOL,
                        Items.LEAD,
                        (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor")),
                        (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "ship_wheel"))
                    };

                    for (int step = 0; step < steps.length; step++) {
                        hull.load(hull.saveWithoutId(new CompoundTag()));
                        ShipyardCheck.equipBuilder(player, new ItemStack(steps[step], 64));
                        int cost = assembly.requirement().getCount();
                        for (int strike = 1; strike <= cost; strike++) {
                            hull.interact(player, hand);
                            h.assertTrue(player.getOffhandItem().getCount() == (player.getAbilities().instabuild ? 64 : 64 - strike),
                                "Wrong consumption on " + plan + " stage " + step);
                            if (strike < cost) {
                                if (strike == 1) {
                                    hull.load(hull.saveWithoutId(new CompoundTag()));
                                }
                                h.assertTrue(assembly.stage() == step && assembly.requirement().getCount() == cost - strike,
                                    "Wrong remaining cost on " + plan + " stage " + step);
                            }
                        }
                        h.assertTrue(assembly.stage() == step + 1, "Assembly did not advance " + step);
                    }

                    if (hull instanceof Brig b) {
                        h.assertTrue(b.wood() == wood && b.sail() == DyeColor.BLUE, "Brig materials");
                        Vec3 saved = player.position();

                        for (double z : new double[]{-1.6, 0.0, 1.8}) {
                            player.setPos(b.position().add(new Vec3(0.75, b.deckHeight(z) + 0.65, z).yRot(-b.getYRot() * (float) (Math.PI / 180.0))));
                            Vec3 landing = CabinWalls.BRIG.clip(player, b, new Vec3(0.0, -2.0, 0.0), b.doorOpen());
                            h.assertTrue(Math.abs(landing.y + 0.65) < 0.001, "Player fell through brig net at " + z);
                        }

                        player.setPos(saved);
                    } else if (hull instanceof Coaster c) {
                        h.assertTrue(c.wood() == wood && c.sail() == DyeColor.BLUE, "Coaster materials");
                    }

                    ShipHardware hardware = ((ShipHardware.Owner)hull).hardware();
                    h.assertTrue(hardware.cleats().size() == plan.count(LargeShipPlan.Part.CLEAT),
                        "JEI plan must match mooring points on " + plan);
                    boolean brig = hull instanceof Brig;
                    float toWorld = (float)-Math.toRadians(hull.getYRot());
                    double zCabin = brig ? -7.5 : -4.35;
                    double yCabin = brig ? 2.8 : 3.4;
                    Vec3 inside = hull.position().add(new Vec3(.25,yCabin,zCabin).yRot(toWorld));
                    Vec3 outside = hull.position().add(new Vec3(4,yCabin,zCabin).yRot(toWorld));
                    h.assertTrue(!com.yab1oko.yblkships.drakkar.HullSight.clear(hull, outside, inside, false),
                        "Cabin wall did not block a fitting on " + plan);
                    h.assertTrue(com.yab1oko.yblkships.drakkar.HullSight.clear(hull, inside,
                        hull.position().add(new Vec3(1,yCabin,zCabin).yRot(toWorld)), false), "Clear cabin ray blocked");
                    double roof = brig ? Brig.ROOF_HEIGHT : Coaster.ROOF_HEIGHT;
                    Player pilot = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
                    pilot.setPos(hull.position().add(new Vec3(0, roof, brig ? -7.5 : -4.5)
                        .yRot((float)-Math.toRadians(hull.getYRot()))));
                    Vec3 exit = hull.getDismountLocationForPassenger(pilot);
                    h.assertTrue(Math.abs(exit.y - hull.getY() - roof) < .06 && exit.distanceToSqr(pilot.position()) < 1,
                        "Leaving the helm must keep the pilot on the cabin roof");
                    verifyHardware(h, player, hull, hardware, brig ? 6 : 2, (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannon")));
                    WeatherDeck deck = ((WeatherDeck.Owner)hull).weatherDeck();
                    if (!brig) {
                        CompoundTag legacy = hull.saveWithoutId(new CompoundTag());
                        legacy.remove("DeckFitting4");
                        SimpleContainer bin = new SimpleContainer(27);
                        bin.setItem(17, new ItemStack(Items.GOLD_INGOT, 7));
                        NonNullList<ItemStack> contents = NonNullList.withSize(27, ItemStack.EMPTY);
                        contents.set(17, bin.getItem(17));
                        legacy.put("CoasterHold", ContainerHelper.saveAllItems(new CompoundTag(), contents, h.getLevel().registryAccess()));
                        hull.load(legacy);
                        h.assertTrue(deck.size() == 12 && deck.fitting(4).is(Items.CHEST), "Legacy cargo needs an under-net chest");
                        player.setItemInHand(hand, new ItemStack(Items.FURNACE));
                        deck.use(11, player, hand);
                        CompoundTag savedNet = hull.saveWithoutId(new CompoundTag());
                        hull.load(savedNet);
                        CompoundTag gold = savedNet.getCompound("DeckHold4").getList("Items", 10).getCompound(0);
                        h.assertTrue(
                            deck.fitting(11).is(Items.FURNACE)
                                && gold.getByte("Slot") == 17
                                && ItemStack.parseOptional(h.getLevel().registryAccess(), gold).getCount() == 7
                                && !savedNet.contains("CoasterHold"),
                            "Under-net storage or station lost on reload"
                        );
                    }

                    if (brig) {
                        player.setItemInHand(hand, new ItemStack(Items.BLUE_BED));
                        deck.use(19, player, hand);
                        hull.load(hull.saveWithoutId(new CompoundTag()));
                        h.assertTrue(deck.fitting(19).is(Items.BLUE_BED), "Brig cabin berth survives reload");
                        player.setItemInHand(hand, ItemStack.EMPTY);
                        player.setShiftKeyDown(true);
                        deck.use(19, player, hand);
                        player.setShiftKeyDown(false);
                        h.assertTrue(deck.fitting(19).isEmpty(), "Sneaking could not remove the berth");
                    }

                    int workingSlot = brig ? 4 : 6;
                    if (!brig) {
                        player.setItemInHand(hand, new ItemStack(Items.CHEST));

                        for (int i = 0; i < 4; i++) {
                            h.assertTrue(deck.use(i, player, hand) == InteractionResult.PASS && deck.fitting(i).isEmpty(), "Passenger place accepted a chest");
                        }
                    }

                    for (Item item : ShipyardCheck.referenceStations()) {
                        player.setItemInHand(hand, new ItemStack(item));
                        deck.use(workingSlot, player, hand);
                        hull.load(hull.saveWithoutId(new CompoundTag()));
                        h.assertTrue(deck.fitting(workingSlot).is(item), "Lost installed station " + item);
                        if (item == Items.JUKEBOX) {
                            player.setItemInHand(hand, new ItemStack(Items.MUSIC_DISC_CAT));
                            deck.use(workingSlot, player, hand);
                            CompoundTag state = hull.saveWithoutId(new CompoundTag())
                                .getCompound("SpecialistStations")
                                .getCompound(Integer.toString(workingSlot));
                            h.assertTrue(!state.getList("Items", 10).isEmpty(), "Jukebox must retain inserted record");
                        }

                        player.setShiftKeyDown(true);
                        player.setItemInHand(hand, new ItemStack(Items.IRON_AXE));
                        deck.use(workingSlot, player, hand);
                        player.setShiftKeyDown(false);
                    }

                    player.setItemInHand(hand, new ItemStack(Items.FURNACE));
                    deck.use(workingSlot, player, hand);
                    CompoundTag withOven = hull.saveWithoutId(new CompoundTag());
                    CompoundTag oven = withOven.getCompound("DeckFurnaces").getCompound(Integer.toString(workingSlot));
                    NonNullList<ItemStack> items = NonNullList.withSize(3, ItemStack.EMPTY);
                    items.set(0, new ItemStack(Items.RAW_IRON));
                    items.set(1, new ItemStack(Items.COAL));
                    ContainerHelper.saveAllItems(oven, items, h.getLevel().registryAccess());
                    oven.putInt("progress2", 199);
                    hull.load(withOven);
                    hull.tick();
                    var desks = level.getEntitiesOfClass(CabinEntrance.class, hull.getBoundingBox().inflate(12),
                        target -> target.belongsTo(hull) && target.role() == ChartCourse.ROLE);
                    h.assertTrue(desks.size() == 1 && desks.get(0).hintIcon(player) == 31, "Missing chart table on " + plan);
                    Vec3 visitor = player.position();
                    player.setPos(desks.get(0).position());
                    h.assertTrue(desks.get(0).interact(player, hand).consumesAction(), "Chart table interaction");
                    var vessel = (com.yab1oko.yblkships.drakkar.WoodenShip)hull;
                    int deskId = desks.get(0).getId();
                    BlockPos port = new BlockPos(-275, 0, 124);
                    h.assertTrue(new ChartCourse(deskId, port).apply(player), "Plot course");
                    hull.load(hull.saveWithoutId(new CompoundTag()));
                    h.assertTrue(port.equals(vessel.destination()), "Course after reload");
                    h.assertTrue(!new ChartCourse(deskId, new BlockPos(31000000,0,0)).apply(player), "Invalid coordinates");
                    h.assertTrue(ChartCourse.bearing(0,-1)==0 && ChartCourse.bearing(1,0)==90
                        && ChartCourse.bearing(0,1)==180 && ChartCourse.bearing(-1,0)==270, "Compass bearings");
                    player.setPos(desks.get(0).position().add(10,0,0));
                    h.assertTrue(!new ChartCourse(deskId, null).apply(player), "Remote edit denied");
                    player.setPos(desks.get(0).position());
                    h.assertTrue(new ChartCourse(deskId, null).apply(player) && vessel.destination()==null, "Clear course");
                    int rev = vessel.route().getInt("Revision");
                    var savePoint = new ChartCourse(deskId, port, ChartCourse.Action.SAVE, 0, "Pier", rev);
                    h.assertTrue(savePoint.apply(player) && !savePoint.apply(player), "Reject stale route edit");
                    h.assertTrue(new ChartCourse(deskId, BlockPos.ZERO, ChartCourse.Action.SAVE, 1, "Home", rev+1).apply(player), "Append waypoint");
                    hull.load(hull.saveWithoutId(new CompoundTag()));
                    h.assertTrue(ChartCourse.active(vessel)==1 && ChartCourse.points(vessel).size()==2, "Restore route");
                    h.assertTrue(new ChartCourse(deskId,null,ChartCourse.Action.SELECT,0,"",rev+2).apply(player)
                        && port.equals(vessel.destination()), "Select waypoint");
                    h.assertTrue(new ChartCourse(deskId,null,ChartCourse.Action.DELETE,0,"",rev+3).apply(player)
                        && vessel.destination()==null, "Delete active waypoint");
                    for (int bit : new int[]{0,2}) {
                        boolean open=com.yab1oko.yblkships.drakkar.SailOrder.icon(vessel,bit==2)==16;
                        int target=bit+(open?0:1);
                        var command=new ChartCourse(deskId,null,ChartCourse.Action.SET_SAIL,target,"",rev+4);
                        h.assertTrue(command.apply(player) && !command.apply(player), "Table sail order must be idempotent");
                        h.assertTrue(new ChartCourse(deskId,null,ChartCourse.Action.SET_SAIL,target^1,"",rev+4).apply(player), "Restore sail position");
                    }
                    var style = new com.yab1oko.yblkships.drakkar.SailDesign(0,14,3);
                    boolean creative = player.getAbilities().instabuild;
                    player.getAbilities().instabuild = false;
                    var inventory = player.getInventory();
                    var paint = new ChartCourse(deskId,null,ChartCourse.Action.PAINT,style.code(),"",rev+4);
                    h.assertTrue(!new ChartCourse(deskId,null,ChartCourse.Action.PAINT,65536,"",rev+4).apply(player), "Invalid pattern");
                    var previousMenu=player.containerMenu;
                    var dyeMenu=new com.yab1oko.yblkships.drakkar.SailMenu(9,inventory,desks.get(0));
                    player.containerMenu=dyeMenu;
                    h.assertTrue(!dyeMenu.getSlot(0).mayPlace(new ItemStack(Items.STICK)), "Only dyes fit the desk");
                    inventory.add(new ItemStack(Items.WHITE_DYE,3));
                    int whites = inventory.countItem(Items.WHITE_DYE);
                    h.assertTrue(!paint.apply(player) && inventory.countItem(Items.WHITE_DYE)==whites, "Missing ink must not consume canvas dye");
                    inventory.add(new ItemStack(Items.RED_DYE,3));
                    int reds=inventory.countItem(Items.RED_DYE);
                    h.assertTrue(!paint.apply(player),"Inventory dyes alone must not paint");
                    for(var item:java.util.List.of(Items.WHITE_DYE,Items.RED_DYE)) {
                        int slot=inventory.findSlotMatchingItem(new ItemStack(item));
                        dyeMenu.quickMoveStack(player,2+(slot+27)%36);
                    }
                    h.assertTrue(dyeMenu.color(0)==0 && dyeMenu.color(1)==14,"Shift-click fills fabric then ink");
                    h.assertTrue(!new ChartCourse(deskId,null,ChartCourse.Action.PAINT,style.code()+1,"",rev+4).apply(player),"Reject forged colour");
                    h.assertTrue(paint.apply(player) && !paint.apply(player), "Apply sail design once");
                    h.assertTrue(inventory.countItem(Items.WHITE_DYE)+dyeMenu.getSlot(0).getItem().getCount()==whites-1
                        && inventory.countItem(Items.RED_DYE)+dyeMenu.getSlot(1).getItem().getCount()==reds-1, "One dye per colour");
                    player.getAbilities().instabuild = true;
                    for (int group=1;group<=3;group++) {
                        int code = new com.yab1oko.yblkships.drakkar.SailDesign(0,14,group+15).command(group);
                        h.assertTrue(new ChartCourse(deskId,null,ChartCourse.Action.PAINT,code,"",rev+4+group).apply(player), "Paint group "+group);
                    }
                    hull.load(hull.saveWithoutId(new CompoundTag()));
                    for(int group=1;group<=3;group++)
                        h.assertTrue(com.yab1oko.yblkships.drakkar.SailDesign.read(vessel,group).motif()==group+15,"Independent group "+group);
                    var banner=new com.yab1oko.yblkships.drakkar.SailDesign(0,14,32,"minecraft:cross");
                    int all=banner.command(0);
                    h.assertTrue(!new ChartCourse(deskId,null,ChartCourse.Action.PAINT,all,"unknown:unregistered",rev+8).apply(player),"Reject unknown pattern");
                    h.assertTrue(new ChartCourse(deskId,null,ChartCourse.Action.PAINT,all,banner.banner(),rev+8).apply(player),"Registry pattern");
                    hull.load(hull.saveWithoutId(new CompoundTag()));
                    h.assertTrue(banner.applied(vessel,0),"Registry key restored for all groups");
                    h.assertTrue(new ChartCourse(deskId,null,ChartCourse.Action.PAINT,style.code(),"",rev+9).apply(player), "Reunite sails");
                    h.assertTrue(dyeMenu.ready(style),"Creative dye slots retained");
                    player.getAbilities().instabuild = creative;
                    dyeMenu.removed(player);
                    player.containerMenu=previousMenu;
                    h.assertTrue(inventory.countItem(Items.WHITE_DYE)==whites-1 && inventory.countItem(Items.RED_DYE)==reds-1,
                        "Return unused dyes after closing");
                    h.assertTrue(dyeMenu.color(0)<0 && dyeMenu.color(1)<0,"No orphan dyes after closing");
                    hull.load(hull.saveWithoutId(new CompoundTag()));
                    h.assertTrue(style.equals(com.yab1oko.yblkships.drakkar.SailDesign.read(vessel))
                        && ChartCourse.points(vessel).size()==1, "Restore sail design without changing route");
                    player.setPos(visitor);
                    h.assertTrue(deck.ship().stationLit(workingSlot), "Burning deck oven must show fire");
                    CompoundTag cooked = hull.saveWithoutId(new CompoundTag()).getCompound("DeckFurnaces").getCompound(Integer.toString(workingSlot));
                    items.clear();
                    ContainerHelper.loadAllItems(cooked, items, h.getLevel().registryAccess());
                    h.assertTrue(((ItemStack)items.get(2)).is(Items.IRON_INGOT), "Deck furnace must cook iron after reload with menu closed");
                    ShipFurnace testOven = new ShipFurnace(hull);
                    h.assertTrue(cooked.getFloat("xp") > 0.0F, "Smelting must accumulate experience");

                    for (ClickType click : List.of(ClickType.PICKUP, ClickType.QUICK_MOVE)) {
                        testOven.load(cooked);
                        FurnaceMenu menu = new FurnaceMenu(1, new Inventory(player), testOven, testOven.progress);
                        menu.clicked(2, 0, click, player);
                        h.assertTrue(
                            testOven.getItem(2).isEmpty() && testOven.save().getFloat("xp") == 0.0F,
                            "Collecting the output must also release experience: " + click
                        );
                    }

                    player.setShiftKeyDown(true);
                    player.setItemInHand(hand, new ItemStack(Items.IRON_AXE));
                    deck.use(workingSlot, player, hand);
                    player.setShiftKeyDown(false);
                    hull.tick();
                    h.assertTrue(!deck.ship().stationLit(workingSlot), "Removed oven still lit");
                    h.assertTrue(
                        !hull.saveWithoutId(new CompoundTag()).getCompound("DeckFurnaces").contains(Integer.toString(workingSlot)),
                        "Removed furnace must release its inventory"
                    );

                    for (int slot = workingSlot; slot < (brig ? 22 : 10); slot++) {
                        if (brig && slot == 19) continue;
                        player.setItemInHand(hand, new ItemStack(Items.BARREL));
                        if (brig) {
                            int role = slot < 6 ? 16 + slot : 40 + slot;
                            var part = level.getEntitiesOfClass(CabinEntrance.class, hull.getBoundingBox().inflate(12),
                                e -> e.belongsTo(hull) && e.role() == role).get(0);
                            player.setPos(part.position().add(0,slot >= 20 ? 0 : 1.05,0));
                            h.assertTrue(part.showsSlot(player), "No fitting hint " + slot);
                            part.interact(player,hand);
                        } else deck.use(slot, player, hand);
                    }

                    int original = deck.ship().stationFacing(workingSlot);
                    player.setItemInHand(hand, new ItemStack(Items.STICK));
                    deck.use(workingSlot, player, hand);
                    int facing = deck.ship().stationFacing(workingSlot);
                    h.assertTrue(facing == (original + 1 & 3), "Station rotation did not advance");
                    CompoundTag saved = hull.saveWithoutId(new CompoundTag());
                    hull.load(saved);
                    h.assertTrue(deck.ship().stationFacing(workingSlot) == facing, "Station facing changed on reload");

                    for (int slot = workingSlot; slot < (brig ? 22 : 10); slot++) {
                        if (brig && slot == 19) continue;
                        h.assertTrue(deck.fitting(slot).is(Items.BARREL), "Deck slot " + slot);
                    }

                    hull.discard();
                }
            }
        }

        Brig raider = Brig.create(level, true);
        raider.moveTo(Vec3.atCenterOf(center));
        if (level.getDifficulty() != Difficulty.PEACEFUL) {
            h.assertTrue(RaiderShips.launch(level, raider) && raider.getPassengers().size() == 6, "Brig crew");
            h.assertTrue(
                raider.getPassengers().stream().anyMatch(m -> m instanceof Vindicator guard && guard.getMainHandItem().is(Items.DIAMOND_AXE)), "Cabin officer"
            );
            CompoundTag cargo = raider.saveWithoutId(new CompoundTag());

            for (int slot : new int[]{0, 1, 4, 5, 6, 19}) {
                h.assertTrue(
                    !raider.weatherDeck().fitting(slot).isEmpty() && !cargo.getCompound("DeckHold" + slot).getList("Items", 10).isEmpty(),
                    "Raider loot " + slot
                );
            }

            for (Entity mob : List.copyOf(raider.getPassengers())) {
                mob.stopRiding();
                h.assertTrue(!CrewManifest.lost(level, raider), "Living crew member ashore");
                CrewManifest.died(mob);
                mob.discard();
            }

            h.assertTrue(CrewManifest.lost(level, raider), "Crew defeated");
        }

        raider.discard();
    }
}
