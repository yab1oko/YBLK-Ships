package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.drakkar.WreckChest;
import com.yab1oko.yblkships.drakkar.ShipBay;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.shipyard.BuildCosts;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import net.minecraft.core.BlockPos;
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
        Entity ship = BuiltInRegistries.ENTITY_TYPE.get(new ResourceLocation("yblk_ships", id)).create(h.getLevel());
        BlockPos pos = h.absolutePos(new BlockPos(4, 12, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ());
        return ship;
    }

    public static void detachedMenus(GameTestHelper h) {
        var player = h.makeMockSurvivalPlayer();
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
        h.succeed();
    }

    public static void buildPermissions(GameTestHelper h) {
        var player = h.makeMockSurvivalPlayer();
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
        player.setItemInHand(HAND, new ItemStack(Items.CHEST));
        launch.interact(player, HAND);
        h.assertTrue(launch.fitting().isEmpty() && player.getMainHandItem().is(Items.CHEST), "Restricted installation");
        player.getAbilities().mayBuild = true;
        launch.interact(player, HAND);
        h.assertTrue(launch.fitting().is(Items.CHEST) && player.getMainHandItem().isEmpty(), "Survival installation");
        h.succeed();
    }

    public static void drops(GameTestHelper h) {
        var sea = h.getLevel();
        var rule = sea.getGameRules().getRule(GameRules.RULE_DOENTITYDROPS);
        boolean saved = rule.get();
        var player = h.makeMockSurvivalPlayer();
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
                && ItemStack.of(items.getCompound(0)).getCount() == 7, "Lost cargo after reload");
            savedChest.putLong("Expires", sea.getGameTime());
            chest.load(savedChest);
            chest.tick();
            h.assertTrue(chest.isRemoved(), "Salvage never expired");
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
                h.assertTrue(stored.size() == 1 && ItemStack.of(stored.getCompound(0)).getCount() == 11, "Lost fuel");
                found.get(0).discard();
            }
            sea.removeBlock(water, false);
        } finally {
            rule.set(saved, sea.getServer());
        }
        h.succeed();
    }

    private static void survivalWoods(GameTestHelper h) {
        var builder=h.makeMockSurvivalPlayer();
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
                    builder.setItemInHand(HAND,new ItemStack(BuiltInRegistries.ITEM.get(new ResourceLocation("yblk_ships","shipwright_hammer"))));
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
        var player = h.makeMockSurvivalPlayer();
        int price = BuildCosts.count(h.getLevel(), 36);
        if (!Boolean.getBoolean("yblkships.testLegacyHulls")) {
            h.assertTrue(!Boolean.getBoolean("yblkships.testCustomCosts") || price == 3, "Custom helm recipe absent");
            for (String type : new String[]{"rowboat/oak", "sloop/oak"}) {
                h.assertTrue(!BuiltInRegistries.ENTITY_TYPE.containsKey(new ResourceLocation("yblk_ships", type)), "Legacy registration " + type);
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
