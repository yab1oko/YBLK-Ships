package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.shipyard.PlanBook;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.drakkar.WreckChest;
import com.yab1oko.yblkships.drakkar.ShipBay;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.shipyard.BuildCosts;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;

public final class ReleaseCheck {
    private static final InteractionHand HAND = InteractionHand.MAIN_HAND;

    private static Entity craft(GameTestHelper h, String id) {
        Entity ship = BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", id)).create(h.getLevel());
        BlockPos pos = h.absolutePos(new BlockPos(4, 12, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ());
        return ship;
    }

    public static void detachedMenus(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var boat = craft(h, "rowing_dinghy");
        player.setPos(boat.position());
        var bay = new ShipBay(boat);
        bay.install(player, new ItemStack(Items.CHEST));
        var chest = ChestMenu.threeRows(20, player.getInventory(), bay.cargo);
        h.assertTrue(chest.stillValid(player), "Mounted chest inaccessible");
        bay.drop(false);
        h.assertTrue(!chest.stillValid(player), "Detached chest still accepts clicks");
        bay = new ShipBay(boat);
        bay.install(player, new ItemStack(Items.FURNACE));
        var oven = new FurnaceMenu(21, player.getInventory(), bay.furnace, bay.furnace.progress);
        h.assertTrue(oven.stillValid(player), "Mounted furnace inaccessible");
        bay.drop(false);
        h.assertTrue(!oven.stillValid(player), "Detached furnace still accepts clicks");

        var music = new ShipBay(boat);
        h.assertTrue(music.install(player, new ItemStack(Items.JUKEBOX)), "Cannot install jukebox");
        var disc = new ItemStack(Items.MUSIC_DISC_13);
        disc.set(DataComponents.JUKEBOX_PLAYABLE, new ItemStack(Items.MUSIC_DISC_CAT).get(DataComponents.JUKEBOX_PLAYABLE));
        var songs = h.getLevel().registryAccess().registryOrThrow(Registries.JUKEBOX_SONG);
        int cat = songs.getId(songs.getOrThrow(net.minecraft.world.item.JukeboxSongs.CAT));
        h.assertTrue(music.jukeboxSongId(disc) == cat, "Playback ignored the disc song component");
        h.assertTrue(music.openStation(player, disc) && disc.isEmpty()
                && music.jukeboxSongId(music.cargo.getItem(0)) == cat, "Ship jukebox rejected disc");
        h.assertTrue(music.openStation(player, ItemStack.EMPTY) && music.cargo.isEmpty()
                && player.getInventory().countItem(Items.MUSIC_DISC_13) == 1, "Jukebox lost or duplicated disc");
        h.succeed();
    }

    public static void buildPermissions(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.getAbilities().mayBuild = false;
        for (String id : new String[]{"coaster", "brig", "fishing_launch"}) {
            Entity ship = craft(h, id);
            var assembly = ((ShipAssembly.Hull)ship).assembly();
            assembly.begin();
            int before = assembly.requirement().getCount();
            player.setItemInHand(HAND, assembly.requirement().copyWithCount(4));
            ship.interact(player, HAND);
            h.assertTrue(assembly.stage() == 0 && assembly.requirement().getCount() == before
                && player.getMainHandItem().getCount() == 4, "Restricted builder advanced " + id);
        }
        FishingLaunch launch = (FishingLaunch)craft(h, "fishing_launch");
        player.setPos(launch.position());
        player.setItemInHand(HAND, new ItemStack(Items.CHEST));
        launch.interact(player, HAND);
        h.assertTrue(launch.fitting().isEmpty() && player.getMainHandItem().is(Items.CHEST), "Restricted installation");
        player.getAbilities().mayBuild = true;
        launch.interact(player, HAND);
        h.assertTrue(launch.fitting().is(Items.CHEST) && player.getMainHandItem().isEmpty(), "Survival installation");
        h.succeed();
    }

    public static void plansAndSalvage(GameTestHelper h) {
        var sea=h.getLevel();
        var boat=craft(h,"rowing_dinghy");
        var center=boat.blockPosition();
        var builder=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        builder.setPos(boat.position());
        builder.setItemInHand(HAND,new ItemStack(BuiltInRegistries.ITEM.get(
            net.minecraft.resources.ResourceLocation.tryParse("yblk_ships:shipwright_book"))));
        var origin=new net.minecraft.world.phys.BlockHitResult(boat.position(),net.minecraft.core.Direction.UP,center.below(),false);
        builder.getItemInHand(HAND).getItem().useOn(new net.minecraft.world.item.context.UseOnContext(builder,HAND,origin));
        h.assertTrue(PlanBook.pin(builder,16,center.east(12))==1,"Cannot pin from shore");
        var pinned=PlanBook.guide(builder);
        h.assertTrue(PlanBook.pin(builder,16,center.east(25))==0
            && PlanBook.pin(builder,24,center)==0 && PlanBook.guide(builder)==pinned,"Invalid move changed plan");
        h.assertTrue(PlanBook.select(builder,-1)==1 && PlanBook.guide(builder)==null,"Clear failed");
        for(int page=0;page<24;page++) {
            h.assertTrue(com.yab1oko.yblkships.shipyard.PlanBook.select(builder,page)==1,"Could not pin page");
            var guide=com.yab1oko.yblkships.shipyard.PlanBook.layout(center,page);
            var plan=com.yab1oko.yblkships.shipyard.ShipyardPlan.GUIDES.get(page/4);
            h.assertTrue(guide.cells().size()==plan.pieces().size(),"Lost plan cells "+page);
            for(var entry:guide.cells().entrySet()) {
                var state=entry.getValue();
                if (entry.getKey().getY()!=center.getY()) continue;
                boolean side=state.hasProperty(com.yab1oko.yblkships.common.block.AngledBoatFrameBlock.FACING);
                var frame=com.yab1oko.yblkships.common.block.FrameBlocks.get("watercraft_frame_"+(side?"angled":"flat")).defaultBlockState();
                var pos=entry.getKey();
                var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(pos),
                    net.minecraft.core.Direction.UP,pos,false);
                var ctx=new net.minecraft.world.item.context.BlockPlaceContext(builder,HAND,new ItemStack(frame.getBlock()),hit);
                frame=frame.getBlock().getStateForPlacement(ctx);
                h.assertTrue(frame!=null,"Rejected valid frame");
                sea.setBlockAndUpdate(entry.getKey(),frame);
            }
            for(var entry:guide.cells().entrySet()) if(entry.getKey().getY()==center.getY()
                    && entry.getValue().hasProperty(com.yab1oko.yblkships.common.block.AngledBoatFrameBlock.FACING))
                h.assertTrue(com.yab1oko.yblkships.common.block.FrameTimber.joins(sea.getBlockState(entry.getKey()),entry.getValue()),
                    "Corner moved on page "+page+" at "+entry.getKey().subtract(center));
            for(var pos:guide.cells().keySet()) sea.setBlockAndUpdate(pos,net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
        }
        // The hull is on a block boundary, with a solid wall in the adjacent column.
        for(int i=1;i<=7;i++) sea.setBlockAndUpdate(center.west().below(i),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        for (String name : new String[]{"brig","drakkar","launch","dinghy","coaster","sloop"}) {
            var template=sea.getStructureManager().get(net.minecraft.resources.ResourceLocation.tryParse("yblk_ships:wreck/"+name));
            h.assertTrue(template.isPresent() && template.get().getSize().getZ()>=3,"Missing wreck "+name);
            var nbt=template.orElseThrow().save(new net.minecraft.nbt.CompoundTag());
            var marker=nbt.getList("entities",10).getCompound(0).getCompound("nbt");
            int type=java.util.List.of("dinghy","sloop","drakkar","coaster","brig","launch").indexOf(name)+1;
            h.assertTrue(marker.getBoolean("Natural") && marker.getInt("SunkenHull")==type
                && "yblk_ships:wreck_chest".equals(marker.getString("id")),"Wrong sunken model "+name);
            h.assertTrue(!nbt.getList("blocks",10).getCompound(0).getCompound("nbt").getString("LootTable").isEmpty(),
                "Missing salvage chest "+name);
        }
        var registry=sea.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE);
        h.assertTrue(registry.containsKey(net.minecraft.resources.ResourceLocation.tryParse("yblk_ships:sunken_fleet")),"Missing worldgen");
        sea.setBlockAndUpdate(center.below(8),net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
        for(int i=1;i<=7;i++) sea.setBlockAndUpdate(center.below(i),net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
        var cargo=new net.minecraft.world.SimpleContainer(27);
        cargo.setItem(0,new ItemStack(Items.DIAMOND,7));
        WreckChest.scatter(boat);
        WreckChest.scatter(boat);
        h.assertTrue(sea.getEntitiesOfClass(WreckChest.class,boat.getBoundingBox().inflate(10),WreckChest::debris).size()==1,
            "Repeated ship removal spawned a duplicate debris field");
        h.assertTrue(WreckChest.salvage(boat,new ItemStack(Items.CHEST),cargo),"Salvage rejected");
        var area=boat.getBoundingBox().inflate(10);
        for(var e:sea.getEntitiesOfClass(WreckChest.class,area,WreckChest::debris)) e.tick();
        int total=0,under=0;
        for(var e:sea.getEntitiesOfClass(WreckChest.class,area)) {
            var tag=e.saveWithoutId(new CompoundTag());
            e.load(tag);
            var items=tag.getCompound("Cargo").getList("Items",10);
            if(items.isEmpty()) continue;
            int count=ItemStack.parseOptional(sea.registryAccess(),items.getCompound(0)).getCount();
            total+=count;
            if(e.hull()>0) {
                under+=count;
                var stale=tag.copy();
                stale.putLong("Expires",sea.getGameTime());
                e.load(stale); e.tick();
                var secured=e.saveWithoutId(new CompoundTag());
                h.assertTrue(e.hull()==0 && secured.getBoolean("Secured") && e.isPickable()
                    && items.equals(secured.getCompound("Cargo").getList("Items",10)), "Expired hull lost its cargo");
                e.load(tag);
                for(int i=0;i<100;i++) e.tick();
                h.assertTrue(e.getY()<center.getY()-5 && e.getY()>center.getY()-8,"Seabed missed "+e.getY()+" center "+center.getY()+" target "+tag.getDouble("Seabed"));
            }
        }
        h.assertTrue(total==7 && under==4,"Loot split "+under+"/"+total);
        // The hull stays while the loot chest exists, then retires without changing the seabed.
        var marker=(WreckChest)BuiltInRegistries.ENTITY_TYPE.get(WreckChest.ID).create(sea);
        var natural=marker.saveWithoutId(new CompoundTag());
        natural.putBoolean("Natural",true);natural.putInt("SunkenHull",1);
        marker.load(natural);
        marker.moveTo(center.getX()+.5,center.getY(),center.getZ()+.5);
        sea.setBlockAndUpdate(center,net.minecraft.world.level.block.Blocks.CHEST.defaultBlockState());
        marker.tick();
        h.assertTrue(!marker.isPickable()&&!marker.retiring(),"Generated chest blocked or retired early");
        sea.removeBlock(center,false);
        for(int i=0;i<20;i++){marker.tickCount++;marker.tick();}
        h.assertTrue(marker.retiring(),"Orphaned natural wreck");
        marker.discard();
        // The built-in hold and net bag previously bypassed the station recovery path.
        for(String id:new String[]{"brig","fishing_launch"}){
            for(var chest:sea.getEntitiesOfClass(WreckChest.class,area))chest.discard();
            var ship=craft(h,id);
            ship.setPos(center.getX()+.5,center.getY()-1,center.getZ()+.5);
            var state=ship.saveWithoutId(new CompoundTag());
            CompoundTag sample=(CompoundTag)new ItemStack(Items.EMERALD,9).save(sea.registryAccess());
            var storage=new CompoundTag();
            if(id.equals("brig")){
                var equipment=new net.minecraft.world.item.Item[]{Items.CHEST,Items.FURNACE,Items.BARREL,Items.CHEST,Items.BREWING_STAND};
                for(int i=0;i<equipment.length;i++) {
                    state.put("DeckFitting"+i,new ItemStack(equipment[i]).save(sea.registryAccess()));
                    if(i==1||i==4)continue;
                    var bin=new CompoundTag();
                    var stack=(CompoundTag)new ItemStack(Items.DIAMOND,i+2).save(sea.registryAccess());
                    stack.putByte("Slot",(byte)0);
                    var list=new net.minecraft.nbt.ListTag();list.add(stack);bin.put("Items",list);
                    state.put("DeckHold"+i,bin);
                }
                var slots=new net.minecraft.nbt.ListTag();
                sample.putByte("Slot",(byte)4);
                slots.add(sample);storage.put("Items",slots);state.put("BrigCargo",storage);
            }else{
                storage.put("Fish0",sample);state.put("NetBag",storage);
            }
            ship.load(state);
            sea.addFreshEntity(ship);
            ship.hurt(sea.damageSources().generic(), 100000F);
            h.assertTrue(ship.isRemoved(), id+" survived lethal damage");
            h.assertTrue(sea.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area,
                e -> e.getItem().getItem() instanceof net.minecraft.world.item.BoatItem).isEmpty(),
                id+" dropped a vanilla boat");
            int diamonds=0,stations=0;
            int retained=0;
            for(var chest:sea.getEntitiesOfClass(WreckChest.class,area,e -> e.isAlive()&&!e.debris())) {
                stations++;
                var entries=chest.saveWithoutId(new CompoundTag()).getCompound("Cargo").getList("Items",10);
                for(int slot=0;slot<entries.size();slot++){
                    var stack=ItemStack.parseOptional(sea.registryAccess(),entries.getCompound(slot));
                    if(stack.is(Items.DIAMOND))diamonds+=stack.getCount();
                    if(stack.is(Items.EMERALD))retained+=stack.getCount();
                }
            }
            if(id.equals("brig"))h.assertTrue(diamonds==11 && stations==6,"Cargo changed: "+diamonds+" in "+stations+" bays");
            h.assertTrue(retained==9 && sea.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,area,
                e -> e.getItem().is(Items.EMERALD)).isEmpty(),id+" spilled or duplicated its cargo: "+retained);
        }
        h.succeed();
    }

    public static void drops(GameTestHelper h) {
        var sea = h.getLevel();
        var rule = sea.getGameRules().getRule(GameRules.RULE_DOENTITYDROPS);
        boolean saved = rule.get();
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        try {
            for (boolean enabled : new boolean[]{false, true}) {
                rule.set(enabled, sea.getServer());
                for (String id : new String[]{"rowing_dinghy", "sailing_sloop", "fishing_launch"}) {
                    var ship = craft(h, id);
                    sea.addFreshEntity(ship);
                    player.setPos(ship.position());
                    player.setItemInHand(HAND, new ItemStack(Items.CHEST));
                    if (ship instanceof YblkRowboat row) row.useSlot(1, player, HAND);
                    else ship.interact(player, HAND);
                    h.assertTrue(player.getMainHandItem().isEmpty(), "Chest not installed on " + id);
                    AABB area = ship.getBoundingBox().inflate(4);
                    var before = sea.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(Items.CHEST)).size();
                    ship.discard();
                    var after = sea.getEntitiesOfClass(ItemEntity.class, area, e -> e.getItem().is(Items.CHEST)).size();
                    h.assertTrue(after - before == (enabled ? 1 : 0), "Unexpected chest drops for " + id + " rule=" + enabled);
                }
            }
            var boat = craft(h, "rowing_dinghy");
            BlockPos water = boat.blockPosition();
            sea.setBlockAndUpdate(water, net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
            var cargo = new net.minecraft.world.SimpleContainer(27);
            cargo.setItem(26, new ItemStack(Items.DIAMOND, 7));
            h.assertTrue(WreckChest.salvage(boat, new ItemStack(Items.CHEST), cargo) && cargo.isEmpty(), "Transfer failed");
            var chests = sea.getEntitiesOfClass(WreckChest.class, boat.getBoundingBox().inflate(3));
            h.assertTrue(chests.size() == 1, "Missing or duplicate chest");
            var chest = chests.get(0);
            var savedChest = chest.saveWithoutId(new CompoundTag());
            long ttl = savedChest.getLong("Expires") - sea.getGameTime();
            h.assertTrue(ttl >= 2400 && ttl <= 4800, "Incorrect salvage lifetime");
            chest.load(savedChest);
            var items = chest.saveWithoutId(new CompoundTag()).getCompound("Cargo").getList("Items", 10);
            h.assertTrue(items.size() == 1 && items.getCompound(0).getByte("Slot") == 26
                && ItemStack.parseOptional(h.getLevel().registryAccess(), items.getCompound(0)).getCount() == 7, "Lost cargo after reload");
            // 1.20.1 stored Count as a byte and custom item data in tag.
            var legacy = savedChest.copy();
            var legacyItem = legacy.getCompound("Cargo").getList("Items",10).getCompound(0);
            legacyItem.remove("count");
            legacyItem.putByte("Count", (byte)13);
            var custom = new CompoundTag();
            custom.putString("cargo_label", "captain");
            legacyItem.put("tag", custom);
            chest.load(legacy);
            var updated = chest.saveWithoutId(new CompoundTag()).getCompound("Cargo").getList("Items",10).getCompound(0);
            var stack = ItemStack.parseOptional(sea.registryAccess(), updated);
            h.assertTrue(updated.getByte("Slot")==26 && stack.is(Items.DIAMOND) && stack.getCount()==13
                    && stack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                            net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getString("cargo_label").equals("captain"),
                    "1.20.1 cargo migration");

            var oldBay = new CompoundTag();
            oldBay.putBoolean("chest", true);
            var packed = new net.minecraft.nbt.ListTag();
            var packedItem = legacyItem.copy();
            packedItem.remove("Slot");
            packed.add(packedItem);
            oldBay.put("cargo", packed);
            var restoredBay = new ShipBay(boat);
            restoredBay.cargo.setItem(5, new ItemStack(Items.STICK));
            restoredBay.load(oldBay);
            h.assertTrue(restoredBay.fitting.is(Items.CHEST) && restoredBay.cargo.getItem(5).isEmpty()
                    && restoredBay.cargo.getItem(0).getCount() == 13
                    && ItemStack.isSameItemSameComponents(stack, restoredBay.cargo.getItem(0)),
                    "Legacy compact cargo lost count or components");

            var oldBox = new ItemStack(Items.BLUE_SHULKER_BOX);
            var contents = new net.minecraft.nbt.ListTag();
            contents.add(legacyItem.copy());
            var boxData = new CompoundTag();
            boxData.put("Items", contents);
            net.minecraft.world.item.BlockItem.setBlockEntityData(oldBox,
                    net.minecraft.world.level.block.entity.BlockEntityType.SHULKER_BOX, boxData);
            var boxBay = new ShipBay(boat);
            h.assertTrue(boxBay.install(player, oldBox) && oldBox.isEmpty(), "Legacy shulker did not install");
            var reloaded = new ShipBay(boat);
            reloaded.load(boxBay.save());
            h.assertTrue(reloaded.cargo.getItem(26).getCount() == 13 && reloaded.cargo.countItem(Items.DIAMOND) == 13
                    && ItemStack.isSameItemSameComponents(stack, reloaded.cargo.getItem(26)),
                    "Legacy shulker lost or duplicated cargo");
            chest.load(savedChest);
            savedChest.putLong("Expires", sea.getGameTime());
            chest.load(savedChest);
            chest.tick();
            chest.load(chest.saveWithoutId(new CompoundTag()));
            for(int t=0;t<220;t++)chest.tick();
            var safe=chest.saveWithoutId(new CompoundTag());
            h.assertTrue(!chest.retiring() && chest.isPickable() && safe.getBoolean("Secured")
                && safe.getCompound("Cargo").getList("Items",10).equals(items), "Expired cargo changed on reload");
            h.assertTrue(sea.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,chest.getBoundingBox().inflate(3),
                e -> e.getItem().is(Items.DIAMOND)).isEmpty(),"Timed out cargo spilled");
            safe.remove("Cargo");
            safe.putBoolean("Searched",true);
            chest.load(safe);
            for (int t=0;t<199;t++) chest.tick();
            h.assertTrue(!chest.retiring(),"Grace period skipped");
            chest.tick();
            h.assertTrue(chest.retiring()&&!chest.isPickable(),"Empty chest did not retire");
            var retirement=chest.saveWithoutId(new CompoundTag());
            retirement.putInt("BurialTicks",100);
            chest.load(retirement);
            chest.tick();
            h.assertTrue(chest.isRemoved(),"Salvage never expired");
            sea.addFreshEntity(boat);
            player.setPos(boat.position());
            player.setItemInHand(HAND, new ItemStack(Items.CHEST));
            ((YblkRowboat)boat).useSlot(1, player, HAND);
            boat.discard();
            var afloat = sea.getEntitiesOfClass(WreckChest.class, boat.getBoundingBox().inflate(3), e -> e.isAlive() && !e.debris());
            h.assertTrue(afloat.size() == 1, "Wreck did not release a single floating chest");
            h.assertTrue(afloat.get(0).interact(player, HAND).consumesAction(), "Cannot loot floating chest");
            afloat.get(0).discard();
            var debris = sea.getEntitiesOfClass(WreckChest.class, boat.getBoundingBox().inflate(3), WreckChest::debris);
            h.assertTrue(debris.size() == 1 && !debris.get(0).isPickable(), "Wrong debris count or interaction");
            var field = debris.get(0);
            h.assertTrue(field.saveWithoutId(new CompoundTag()).getLong("Expires") - field.debrisStart() == 3600, "Debris duration");
            h.assertTrue(field.fragments() == 42, "Unexpected dinghy wreck size");
            var savedField = field.saveWithoutId(new CompoundTag());
            field.load(savedField);
            h.assertTrue(field.fragments() == 42, "Wreck size lost on reload");
            savedField.remove("Fragments");
            field.load(savedField);
            h.assertTrue(field.fragments() == 96, "Legacy wreck size changed");
            field.discard();
            for (var item : new net.minecraft.world.item.Item[]{Items.FURNACE, Items.SMOKER, Items.BLAST_FURNACE, Items.BARREL,
                    Items.SHULKER_BOX, Items.BREWING_STAND, Items.JUKEBOX}) {
                ShipBay bay = new ShipBay(boat);
                bay.fitting = new ItemStack(item);
                var source = com.yab1oko.yblkships.drakkar.ShipFurnace.supported(bay.fitting) ? bay.furnace : bay.cargo;
                h.assertTrue(WreckChest.salvage(boat, bay.fitting, source), "Missing empty station " + item);
                var empty = sea.getEntitiesOfClass(WreckChest.class, boat.getBoundingBox().inflate(3),
                    e -> e.isAlive() && !e.debris() && e.display().is(item));
                h.assertTrue(empty.size() == 1, "Duplicate empty station");
                empty.get(0).discard();
                source.setItem(1, new ItemStack(Items.COAL, 11));
                bay.wreck(false);
                var found = sea.getEntitiesOfClass(WreckChest.class, boat.getBoundingBox().inflate(3),
                    e -> e.isAlive() && !e.debris() && e.display().is(item));
                h.assertTrue(found.size() == 1 && source.isEmpty(), "Failed transfer for " + item);
                var stored = found.get(0).saveWithoutId(new CompoundTag()).getCompound("Cargo").getList("Items", 10);
                h.assertTrue(stored.size() == 1 && ItemStack.parseOptional(h.getLevel().registryAccess(), stored.getCompound(0)).getCount() == 11, "Lost fuel");
                found.get(0).discard();
            }
            sea.removeBlock(water, false);
        } finally {
            rule.set(saved, sea.getServer());
        }
        h.succeed();
    }

    private static void survivalWoods(GameTestHelper h) {
        var builder=h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        for(String type:java.util.List.of("brig","coaster","fishing_launch")) {
            for(var wood:com.yab1oko.yblkships.util.VanillaWood.values()){
                Entity e=craft(h,type);
                var state=e.saveWithoutId(new CompoundTag());
                state.putString("HullWood",wood.getSerializedName());
                e.load(state);
                var hull=(ShipAssembly.Hull)e;
                h.assertTrue(hull.wood()==wood,"Initial wood "+type+" "+wood);
                var assembly=hull.assembly();
                assembly.begin();
                int stages=assembly.stages();
                for(int stage=0;stage<stages;stage++){
                    var cost=assembly.requirement();
                    h.assertTrue(cost.getCount()>0 && !cost.isEmpty(),"Empty stage "+type);
                    builder.setItemInHand(HAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships","shipwright_hammer"))));
                    builder.setItemInHand(InteractionHand.OFF_HAND,cost.copy());
                    for(int n=cost.getCount();n>0;n--){
                        assembly.build(builder,HAND);
                        h.assertTrue(builder.getOffhandItem().getCount()==n-1,"Wrong payment "+type+" "+wood);
                    }
                    e.load(e.saveWithoutId(new CompoundTag()));
                    h.assertTrue(assembly.stage()==stage+1 && hull.wood()==wood,"Lost stage or wood "+type+" "+wood);
                }
                h.assertTrue(assembly.ready(),"Unfinished "+type+" "+wood);
                e.discard();
            }
        }
    }

    public static void shipyardCosts(GameTestHelper h) {
        survivalWoods(h);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        int price = BuildCosts.count(h.getLevel(), 36);
        h.assertTrue(!Boolean.getBoolean("yblkships.testCustomCosts") || price == 3, "Custom helm recipe absent");
        var access = h.getLevel().registryAccess();
        for (var registry : java.util.List.of(
                access.registryOrThrow(Registries.STRUCTURE),
                access.registryOrThrow(Registries.STRUCTURE_SET),
                access.registryOrThrow(Registries.TEMPLATE_POOL))) {
            var paths = registry.keySet().stream().filter(key -> key.getNamespace().equals("yblk_ships"))
                    .map(ResourceLocation::getPath).toList();
            h.assertTrue(paths.contains("sunken_fleet"), "Missing shipwrecks in " + registry.key());
            h.assertTrue(paths.stream().noneMatch(path -> path.startsWith("unfinished_")),
                    "Abandoned shipyard still generated in " + registry.key());
        }
        for (var key : BuiltInRegistries.ENTITY_TYPE.keySet()) {
            if (key.getNamespace().equals("yblk_ships")) {
                h.assertTrue(!key.getPath().matches("(rowboat/|sloop/|compartment_|vehicle_).*"),
                        "Retired ship component registered " + key);
            }
        }

        for (String id : new String[]{"coaster", "brig"}) {
            var ship = craft(h, id);
            var assembly = ((ShipAssembly.Hull)ship).assembly();
            var tag = new CompoundTag();
            tag.putInt("ShipyardFormat", 2);
            tag.putInt("ShipyardStage", 7);
            assembly.load(tag);
            for (int remaining = price; remaining > 0; --remaining) {
                h.assertTrue(assembly.requirement().getCount() == remaining, "Wrong helm cost " + id);
                player.setItemInHand(HAND, assembly.requirement().copyWithCount(1));
                ship.interact(player, HAND);
                h.assertTrue(player.getMainHandItem().isEmpty(), "Unpaid helm");
                assembly.save(tag);
                assembly.load(tag);
            }
            h.assertTrue(assembly.ready(), "Hull unfinished " + id);
        }
        h.succeed();
    }
}
