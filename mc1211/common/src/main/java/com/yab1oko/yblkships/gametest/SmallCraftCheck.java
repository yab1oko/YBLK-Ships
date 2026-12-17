package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat.Type;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.yab1oko.yblkships.physics.HullCollision;
import net.minecraft.world.phys.Vec3;

public final class SmallCraftCheck {
    public static void run(GameTestHelper h, Player player) {
        ServerLevel sea = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(4, 12, 4));

        for (ResourceLocation id : new ResourceLocation[]{YblkRowboat.ID, YblkRowboat.SLOOP}) {
            EntityType<?> type = (EntityType<?>)BuiltInRegistries.ENTITY_TYPE.get(id);
            YblkRowboat boat = (YblkRowboat)type.create(sea);

            for (Type wood : Type.values()) {
                boat.finishRig(wood.getName(), 0, 0);
                YblkRowboat restored = (YblkRowboat)type.create(sea);
                restored.load(boat.saveWithoutId(new CompoundTag()));
                h.assertTrue(restored.getVariant() == wood && restored.getDropItem() == wood.getPlanks().asItem(), "Wood after reload " + wood);
                String prefix = wood == Type.OAK ? "" : wood.getName() + "_";
                h.assertTrue(!BuiltInRegistries.ITEM.containsKey(id.withPath(prefix + id.getPath())), "Craft item still registered");
            }

            InteractionHand hand = InteractionHand.MAIN_HAND;
            player.setItemInHand(hand,net.minecraft.Util.make(new ItemStack(Items.NAME_TAG), tag -> tag.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Северный ветер"))));
            boat.interact(player,hand);
            CompoundTag state = boat.saveWithoutId(new CompoundTag());
            state.putInt("HullGrowth", 0xFFF);
            state.putBoolean("SailSet", true);
            state.putBoolean("JibSet", true);
            boat.load(state);
            h.assertTrue(boat.hasCustomName() && "Северный ветер".equals(boat.getCustomName().getString()),"Name on " + id);
            boat.moveTo(pos.getX(), pos.getY(), pos.getZ());
            for (int tick = 0; tick < 12; tick++) boat.tick();
            if (boat.sloop()) {
                h.assertTrue(!boat.sailSet() && !boat.jibSet(), "Empty sloop kept sails open");
            }
            h.assertTrue(boat.hurt(sea.damageSources().generic(), 4) && boat.damageFraction() > 0
                && boat.damageFraction() < 1 && boat.isAlive(), "Hull wear " + id);
            YblkRowboat wornCopy = (YblkRowboat)type.create(sea);
            for (var wood : com.yab1oko.yblkships.util.VanillaWood.values()) {
                wornCopy.setWood(wood);
                YblkRowboat restoredWood=(YblkRowboat)type.create(sea);
                restoredWood.load(wornCopy.saveWithoutId(new CompoundTag()));
                h.assertTrue(restoredWood.wood()==wood,"Spawn wood reload "+id+" "+wood);
            }
            wornCopy.load(boat.saveWithoutId(new CompoundTag()));
            h.assertTrue(wornCopy.damageFraction() == boat.damageFraction()
                && wornCopy.saveWithoutId(new CompoundTag()).getInt("HullGrowth") == 0xFFF, "Hull wear/growth reload " + id);
            boat.moveTo(pos.getX(), pos.getY(), pos.getZ());
            wornCopy.fitBow();
            h.assertTrue(Math.abs(wornCopy.damageFraction()*1.25F-boat.damageFraction())<.0001F,"Armoured wear "+id);
            if (boat.sloop()) {
                var origin = boat.position();
                boat.setPos(origin.add(0,12,0));
                var neighbor = (YblkRowboat)type.create(sea);
                neighbor.setPos(boat.position().add(2.6,0,0));
                sea.addFreshEntity(neighbor);
                var hull=boat.hull();
                h.assertTrue(!HullCollision.fitsAtCurrentPose(boat,hull),"Reject overlapping spawn");
                h.assertTrue(HullCollision.safeFraction(boat,hull,new Vec3(0,0,.2),0)==1,"Slide alongside");
                h.assertTrue(HullCollision.safeFraction(boat,hull,new Vec3(-.2,0,0),0)==1,"Escape overlap");
                h.assertTrue(HullCollision.safeFraction(boat,hull,new Vec3(.2,0,0),0)==0,"No deeper overlap");
                neighbor.setPos(boat.position().add(2.65,0,7.8));
                h.assertTrue(HullCollision.safeFraction(boat,hull,new Vec3(0,0,.12),1.5F)==1,"Turn past tapered end");
                neighbor.discard();
                boat.setPos(origin);
            }
            sea.addFreshEntity(boat);
            boat.tick();
            if (boat.sloop()) {
                var start = player.position();
                var origin = boat.position();
                boolean flying = player.getAbilities().flying;
                player.getAbilities().flying = false;
                try {
                    double deck = origin.y + com.yab1oko.yblkships.physics.DeckWalking.floorOffset(boat);
                    var offset = new net.minecraft.world.phys.Vec3(0.65, 0, -0.75);
                    player.setPos(origin.x + offset.x, deck, origin.z + offset.z);
                    var contact = new com.yab1oko.yblkships.physics.DeckWalking.Contact(offset);
                    for (int tick = 0; tick < 18; tick++) {
                        boat.setPos(origin.add(0.12 * tick, 0, 0));
                        boat.setYRot(3F * tick);
                        var expected = boat.position().add(offset.yRot((float)-Math.toRadians(boat.getYRot())));
                        contact.keys = tick == 1 ? 16 : 0;
                        h.assertTrue(com.yab1oko.yblkships.physics.DeckWalking.step(player, boat, contact)
                            && player.getY() >= deck && player.position().subtract(expected).horizontalDistance() < 0.001, "Jump lost moving deck " + tick);
                        if (tick == 5) h.assertTrue(player.getY() > deck + 1, "No jump above deck");
                    }
                    h.assertTrue(player.onGround() && Math.abs(player.getY() - deck) < 0.001, "Landing missed deck");
                } finally {
                    player.getAbilities().flying = flying;
                    player.setPos(start);
                    boat.setYRot(0);
                    boat.setPos(origin);
                }
            }
            int n = boat.seatCount();
            h.assertTrue(n == (id.equals(YblkRowboat.ID) ? 3 : 9), "Seat count " + id);
            List<CabinEntrance> targets = sea.getEntitiesOfClass(
                CabinEntrance.class, boat.getBoundingBox().inflate(6.0), t -> t.belongsTo(boat) && t.role() >= 200
            );
            h.assertTrue(targets.size() == n + (boat.sloop() ? 5 : 0), "Pickable stations " + id);

            for (int i = 1; i < n; i++) {
                int role = 200 + i;
                player.setItemInHand(hand, new ItemStack(Items.FURNACE));
                var site = targets.stream().filter(t -> t.role() == role).findFirst().orElseThrow();
                player.setPos(site.position().add(0,.1,0));
                site.interact(player, hand);
                h.assertTrue(boat.fitting(i).is(Items.FURNACE), "Install " + i);
            }

            player.setItemInHand(hand, ItemStack.EMPTY);
            Player helmsman = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
            helmsman.moveTo(boat.position());
            h.assertTrue(helmsman.startRiding(boat) && boat.getControllingPassenger() == helmsman, "Helm " + id + " underwater=" + boat.isUnderWater());
            float facing = net.minecraft.util.Mth.wrapDegrees(helmsman.getYRot()-boat.getYRot());
            h.assertTrue(Math.abs(Math.abs(facing)-(boat.sloop() ? 0F : 180F)) < .01F, "Helmsman facing");
            if (boat.sloop()) {
                player.setItemInHand(hand, new ItemStack(Items.SHIELD));
                var main = targets.stream().filter(t -> t.role()==202+n).findFirst().orElseThrow();
                player.setPos(main.position());
                main.interact(player, hand);
                player.setItemInHand(hand, new ItemStack(Items.CHEST));
                h.assertTrue(boat.fitting(n).isEmpty() && boat.fitting(n+1).isEmpty(),"Sloop must start empty");
                boat.useSlot(n,player,hand);
                player.setItemInHand(hand,new ItemStack(Items.BLUE_BANNER));
                main.interact(player,hand);
                h.assertTrue(boat.flag().is(Items.BLUE_BANNER) && boat.sailSet(),"Flag changed sail");
                player.setItemInHand(hand,new ItemStack(Items.CHEST));
                var hold = targets.stream().filter(t -> t.role()==201+n).findFirst().orElseThrow();
                player.setPos(hold.position().add(0,.93,0));
                h.assertTrue(hold.showsSlot(player) && hold.visibleTo(player), "Unreachable second hold bay");
                hold.interact(player,hand);
                player.setPos(main.position());
                h.assertTrue(boat.fitting(n).is(Items.CHEST) && boat.fitting(n+1).is(Items.CHEST), "Visible hold bays");
                h.assertTrue(boat.sailSet() && !boat.jibSet(), "Main sail control failed with an occupied hand");
                var winch = targets.stream().filter(t -> t.role()==204+n).findFirst().orElseThrow();
                player.setPos(winch.position().add(0,.1,0));
                var bed = net.minecraft.core.BlockPos.containing(boat.anchorOrigin()).below(3);
                var original = sea.getBlockState(bed);
                sea.setBlock(bed,net.minecraft.world.level.block.Blocks.STONE.defaultBlockState(),2);
                try {
                    winch.interact(player,hand);
                    h.assertTrue(boat.anchored() && !boat.anchorHolding() && boat.sailSet(),"Anchor command or sail");
                    for (int k=0;k<120;k++) boat.advanceAnchor();
                    h.assertTrue(boat.anchorHolding() && boat.anchorTravel(1)>0,"Sloop did not reach bottom");
                    var restored = (YblkRowboat)type.create(sea);
                    restored.load(boat.saveWithoutId(new CompoundTag()));
                    restored.advanceAnchor();
                    var startAt = restored.position();
                    restored.move(net.minecraft.world.entity.MoverType.SELF,new net.minecraft.world.phys.Vec3(.3,0,.2));
                    h.assertTrue(restored.anchorHolding() && startAt.equals(restored.position()) && restored.sailSet(),"Sloop drift after reload");
                    winch.interact(player,hand);
                    for (int k=0;k<150;k++) boat.advanceAnchor();
                    h.assertTrue(!boat.anchored() && boat.anchorTravel(1)==0,"Sloop retrieval");
                } finally { sea.setBlock(bed,original,2); }
                player.setPos(main.position());
                main.interact(player, hand);
                h.assertTrue(!boat.sailSet(), "Lowering the main sail failed");
                var middle = main.getBoundingBox().getCenter();
                for (int side : new int[]{-1,1}) {
                    var eye = middle.add(new net.minecraft.world.phys.Vec3(side*1.6,.2,0).yRot(-boat.getYRot()*net.minecraft.util.Mth.DEG_TO_RAD));
                    var contact = main.pickPart(eye,middle).orElseThrow();
                    h.assertTrue(com.yab1oko.yblkships.drakkar.HullSight.clear(boat,eye,contact,false), "Sail control hidden by mast");
                }
            }
            Player passenger = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
            h.assertTrue(!passenger.startRiding(boat), "Installed block must occupy a seat");
            player.setItemInHand(hand, new ItemStack(Items.STICK));
            boat.useSlot(1, player, hand);
            CompoundTag saved = boat.saveWithoutId(new CompoundTag());
            YblkRowboat loaded = (YblkRowboat)type.create(sea);
            loaded.load(saved);
            h.assertTrue(loaded.fitting(1).is(Items.FURNACE) && loaded.facing(1) == boat.facing(1), "Reload fitting and facing " + id);
            if (boat.sloop()) {
                h.assertTrue(loaded.flag().is(Items.BLUE_BANNER),"Lost flag");
                h.assertTrue(saved.getCompound("Bay" + n).getCompound("fitting").getString("id").equals("minecraft:chest"), "Independent hold");
            }

            if (boat.sloop()) {
                var target = com.yab1oko.yblkships.drakkar.CabinEntrance.smallCraft(sea,boat,null,n);
                var before = player.position();
                player.setPos(target.getBoundingBox().getCenter().add(0,-player.getEyeHeight(),0));
                player.setItemInHand(hand,ItemStack.EMPTY);
                player.setShiftKeyDown(true);
                target.hurt(sea.damageSources().playerAttack(player),1);
                player.setShiftKeyDown(false);
                player.setPos(before);
                target.discard();
                h.assertTrue(boat.fitting(n).isEmpty() && boat.fitting(n+1).is(Items.CHEST), "Remove only first cargo chest");
                loaded.load(boat.saveWithoutId(new CompoundTag()));
                h.assertTrue(loaded.fitting(n).isEmpty(), "Removed chest returned after reload");
                player.setItemInHand(hand,new ItemStack(Items.BARREL));
                boat.useSlot(n,player,hand);
                loaded.load(boat.saveWithoutId(new CompoundTag()));
                h.assertTrue(loaded.fitting(n).is(Items.BARREL), "First cargo bay must accept a replacement");
            }
            player.setItemInHand(hand,new ItemStack(Items.NETHERITE_SWORD));
            float hit = com.yab1oko.yblkships.physics.HullImpact.melee(player.damageSources().playerAttack(player),10);
            h.assertTrue(hit > 0 && hit*5 <= 4.01F,"Five boarding hits should cost at most 10% of a large hull");
            for (int i = 1; i < n; i++) {
                player.setItemInHand(hand, new ItemStack(Items.SHEARS));
                boat.useSlot(i, player, hand);
                h.assertTrue(boat.fitting(i).isEmpty(), "Remove " + i);
                Player crew = h.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
                crew.moveTo(boat.position());
                h.assertTrue(boat.useSlot(i, crew, hand).consumesAction() && crew.getVehicle() == boat, "Board " + i);
            }

            h.assertTrue(boat.getPassengers().size() == n && !passenger.startRiding(boat), "Capacity " + id);
            boat.discard();
        }

        h.succeed();
    }
}
