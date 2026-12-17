package com.yab1oko.yblkships.drakkar;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.script.MotionClip;
import com.ksorgh.yblknpc.script.ScriptRule;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.faction.FactionManager;
import com.ksorgh.yblknpc.faction.Relation;
import com.ksorgh.yblknpc.data.FactionData;
import com.mojang.authlib.GameProfile;
import com.yab1oko.yblkships.physics.HullImpact;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

public final class FactionTrial {
    /** Exercise vanilla collision handling, including the ten-tick damage cooldown. */
    static void arrows(GameTestHelper h) {
        var sea = h.getLevel();
        var pos = h.absolutePos(new BlockPos(4, 170, 4));
        var target = (NpcEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc", "npc")).create(sea);
        target.moveTo(pos.getX(), pos.getY(), pos.getZ());
        sea.addFreshEntity(target);
        class Shot extends net.minecraft.world.entity.projectile.Arrow {
            Shot() {
                super(net.minecraft.world.entity.EntityType.ARROW,sea);
                setPos(target.getX() - 1, target.getY() + 1, target.getZ());
                setDeltaMovement(1, 0, 0);
            }
            void hit() { onHitEntity(new net.minecraft.world.phys.EntityHitResult(target)); }
        }
        float initial = target.getHealth();
        var first = new Shot();
        first.hit();
        float hp = target.getHealth();
        h.assertTrue(hp < initial && first.isRemoved() && target.getArrowCount() == 1, "ordinary arrow not embedded");
        var repeat = new Shot();
        repeat.hit();
        h.assertTrue(target.getHealth() == hp && target.getArrowCount() == 1, "duplicate damage or arrow");
        h.assertTrue(repeat.isRemoved(), "live arrow rebounded on cooldown, velocity " + repeat.getDeltaMovement());
        target.invulnerableTime = 0;
        var through = new Shot();
        var piercing = through.saveWithoutId(new CompoundTag());
        piercing.putByte("PierceLevel",(byte)1);
        through.load(piercing);
        h.assertTrue(through.getPierceLevel()==1, "piercing setup");
        through.hit();
        h.assertTrue(!through.isRemoved() && through.getDeltaMovement().x > 0 && target.getHealth() < hp
                && target.getArrowCount() == 1, "piercing arrow was stopped");
        hp = target.getHealth();
        target.setInvulnerable(true);
        var immune = new Shot();
        immune.hit();
        h.assertTrue(!immune.isRemoved() && target.getHealth() == hp, "explicit immunity lost");
        target.discard();
        h.succeed();
    }

    static void motion(GameTestHelper h) {
        var rule = new ScriptRule();
        var action = Actions.create(Actions.get(MotionClip.ACTION));
        action.putBoolean("Player", true);
        var clip = MotionClip.preset("wave");
        clip.repeats = 2;
        clip.keys.get(1)[9] = 85;
        clip.name = "custom";
        action.put("Motion", clip.write());
        rule.actions.add(action);
        var copy = ScriptRule.load(rule.save()).actions.get(0);
        h.assertTrue(copy.getBoolean("Player") && Actions.get(copy.getString("Type")) != null, "lost animation actor");
        var restored = MotionClip.read(copy.getCompound("Motion"));
        h.assertTrue(restored.keys.get(1)[9] == 85 && restored.repeats == 2, "lost key or loop");
        for (String id : MotionClip.PRESETS) {
            var preset = MotionClip.preset(id);
            h.assertTrue(preset.name.equals(id) && preset.keys.size() <= MotionClip.LIMIT, "missing preset " + id);
            h.assertTrue(preset.write().equals(MotionClip.read(preset.write()).write()), "preset round trip " + id);
        }
        h.assertTrue(restored.sample(0)[7] == 0 && restored.sample(3.5F)[7] == -75
                && restored.sample(13)[9] == 85 && restored.sample(restored.cycle() + 13)[9] == 85
                && restored.sample(2 * restored.cycle())[9] == 0, "interpolation or loop boundary");
        var walk = MotionClip.preset("walk");
        h.assertTrue(walk.repeats == 4 && walk.sample(5)[13] == -32 && walk.sample(15)[13] == 32
                && walk.sample(20)[13] == 0 && walk.sample(19.5F)[13] > 4 && walk.sample(20.5F)[13] < -4,
                "walk must cross neutral without a pause");
        var untrusted = restored.write();
        untrusted.putInt("Repeats", Integer.MAX_VALUE);
        var keys = untrusted.getList("Frames", 11);
        for (int i = 0; i < 25; i++) keys.add(new net.minecraft.nbt.IntArrayTag(new int[19]));
        var bounded = MotionClip.read(untrusted);
        h.assertTrue(bounded.keys.size() == MotionClip.LIMIT && bounded.repeats == 8
                && bounded.keys.get(MotionClip.LIMIT - 1)[0] == 1, "unbounded motion");
        h.succeed();
    }

    static void leaks(GameTestHelper h, ServerPlayer owner, BlockPos pos) {
        var sea=h.getLevel();
        var hand=InteractionHand.MAIN_HAND;
        var test=Brig.create(sea,false);
        test.moveTo(pos.getX(),pos.getY()-1,pos.getZ(),0,0);
        h.assertTrue(BuiltInRegistries.SOUND_EVENT.get(ShotEffects.REPORT_ID)==ShotEffects.REPORT
                && ShotEffects.REPORT.getRange(4F)>=44,"gun report registration/range");
        int water=0;
        for(int i=1;i<=3;i++) {
            var ball=test.createRound(sea);
            ball.setPos(test.position().add(3,1,.1*i));
            var hit=sea.damageSources().explosion(ball,null);
            test.hurt(hit,9);
            test.hurt(hit,9); // Direct hit + explosion must still be a single breach.
            test.tickCount+=20;
            HullLeaks.tick(test);
            water+=2*i;
            h.assertTrue(HullLeaks.open(test)==1 && HullLeaks.inflow(test)==2*i
                && HullLeaks.boardsNeeded(test)==i && HullLeaks.water(test)==water,"wrong leak tier "+i);
        }
        for(int i=0;i<18;i++) {test.tickCount+=20;HullLeaks.tick(test);}
        h.assertTrue(HullLeaks.water(test)==100 && test.isAlive() && !HullLeaks.weathered(test),"neglected leak");
        h.assertTrue(HullLeaks.foundering(test)>0,"no descent at 100%");
        var lost=Brig.create(sea,false);
        lost.load(test.saveWithoutId(new CompoundTag()));
        h.assertTrue(HullLeaks.foundering(lost)==HullLeaks.foundering(test),"sink progress lost");
        var down=HullLeaks.motion(lost,new net.minecraft.world.phys.Vec3(0,.1,0));
        h.assertTrue(down.y<0 && down.y>-.1,"buoyancy not overridden");
        int startSink=HullLeaks.foundering(lost);
        for(int i=startSink;i<HullLeaks.SINK_SECONDS;i++) {lost.tickCount+=20;HullLeaks.tick(lost);}
        h.assertTrue(lost.isAlive() && HullLeaks.motion(lost,down).y<down.y,"early loss or no acceleration");
        lost.tickCount+=20;
        HullLeaks.tick(lost);
        h.assertTrue(lost.isRemoved(),"full unattended hull survived");
        owner.setItemInHand(hand,new ItemStack(Items.OAK_PLANKS,3));
        for(int left=2;left>=0;left--) {
            h.assertTrue(test.interact(owner,hand).consumesAction(),"plank refused");
            var copy=Brig.create(sea,false);
            copy.load(test.saveWithoutId(new CompoundTag()));
            test=copy;
            h.assertTrue(owner.getItemInHand(hand).getCount()==left && HullLeaks.boardsNeeded(test)==left
                && HullLeaks.inflow(test)==2*left && HullLeaks.open(test)==(left==0?0:1),"partial patch reload "+left);
        }
        h.assertTrue(HullLeaks.foundering(test)==0,"patched ship kept sinking");
        test.tickCount=20;
        HullLeaks.tick(test);
        h.assertTrue(HullLeaks.water(test)==92,"no drain");
        HullLeaks.strike(test,test.position().add(3,1,0));
        HullLeaks.strike(test,test.position().add(-3,1,0));
        HullLeaks.strike(test,test.position().add(-3,1,3));
        h.assertTrue(HullLeaks.open(test)==3 && HullLeaks.inflow(test)==6,"patch/rear/opposite side");
        for(int i=0;i<6;i++)HullLeaks.strike(test,test.position().add(-3,1,3));
        h.assertTrue(HullLeaks.open(test)==3 && HullLeaks.boardsNeeded(test)==5,"growth beyond limit");
        var old=test.hullScars().copy();
        old.getCompound("C").remove("Size");
        test.hullScars(old);
        h.assertTrue(HullLeaks.boardsNeeded(test)==3,"legacy size");
        var chest=Brig.create(sea,false);
        chest.moveTo(pos.getX(),pos.getY(),pos.getZ(),0,0);
        owner.setItemInHand(hand,new ItemStack(Items.CHEST));
        chest.weatherDeck().use(4,owner,hand);
        chest.weatherDeck().inheritCargo(new net.minecraft.world.SimpleContainer(new ItemStack(Items.EMERALD,7)));
        var before=new CompoundTag();
        chest.weatherDeck().save(before);
        var contents=before.getCompound("DeckHold4");
        h.assertTrue(!contents.getList("Items",10).isEmpty(),"empty cargo setup");
        h.assertTrue(chest.weatherDeck().fitting(4).is(Items.CHEST),"chest setup");
        var bay=chest.weatherDeck().point(4);
        var deck=chest.position().add(1.95,6,2);
        var cabin=chest.position().add(5,2.4,-7.3);
        var cargo=chest.position().add(bay).add(0,5,0);
        for(var start:new net.minecraft.world.phys.Vec3[]{deck,cabin,cargo}) {
            var end=start==cabin ? start.add(-6,0,0) : start.add(0,-7,0);
            var contact=new HullSight.Patch(chest,start,8).trace(start,end);
            h.assertTrue(contact!=null,"missing structural collision "+start);
            var inside=contact.point().add(end.subtract(start).normalize().scale(start==cabin?1.18:.45));
            h.assertTrue(new HullSight.Patch(chest,start,8).trace(start,inside)!=null,"cannonball passed through intact surface "+contact);
            // Players must be able to open the chest through the intact grating.
            h.assertTrue(HullSight.clear(chest,start,inside,false)==(start==cargo),"incorrect interaction occlusion "+contact);
            HullLeaks.strike(chest,contact.point(),contact.normal());
            var trace=new HullSight.Patch(chest,start,8).trace(start,inside);
            h.assertTrue(trace==null && HullSight.clear(chest,start,inside,false),"solid obstruction remained "+contact+" "+trace);
            h.assertTrue(HullLeaks.inflow(chest)==0 && HullLeaks.scar(chest,0)==null,"dry shot made a waterline breach");
            var after=new CompoundTag();
            chest.weatherDeck().save(after);
            h.assertTrue(chest.weatherDeck().fitting(4).is(Items.CHEST) && contents.equals(after.getCompound("DeckHold4")),
                    "cargo lost on impact");
            System.out.println("HULL CONTACT "+(start==cabin?"cabin":start==deck?"deck":"above chest")+" "+contact.point().subtract(chest.position()));
        }
        h.assertTrue(TimberCuts.of(chest).get(0).layer()==TimberCuts.DECK &&
                TimberCuts.of(chest).get(2).layer()==TimberCuts.GRATE,"mixed up grate and planking");
        h.assertTrue(!TimberCuts.of(chest).get(0).matches(TimberCuts.GRATE,0,1,0) &&
                !TimberCuts.of(chest).get(0).matches(TimberCuts.DECK,1,0,0),"damage spread onto neighboring geometry");
        h.assertTrue(TimberCuts.of(chest).size()==3 && HullLeaks.open(chest)==3,"wrong count of upper openings");
        var restored=Brig.create(sea,false);
        restored.load(chest.saveWithoutId(new CompoundTag()));
        h.assertTrue(TimberCuts.of(chest).equals(TimberCuts.of(restored)),"lost structural damage");
        owner.setItemInHand(hand,new ItemStack(Items.OAK_PLANKS,3));
        for(int j=0;j<3;j++)restored.interact(owner,hand);
        h.assertTrue(TimberCuts.of(restored).isEmpty() && owner.getItemInHand(hand).isEmpty(),"upper repairs");
        h.assertTrue(new HullSight.Patch(restored,deck,8).trace(deck,deck.add(0,-7,0))!=null,"patch failed to close surface");
        System.out.println("SINK gradual, salvage, rescue and CUTS through deck, net, cabin, dry, repair OK");
        System.out.println("FLOOD 2/4/6, 100%, boards, reload, old marks, chest and report OK");
    }

    static void run(GameTestHelper h) {
        var sea=h.getLevel();
        Runnable release = WaterCourse.hold(h);
        var pos=h.absolutePos(new BlockPos(4,170,4));
        for(var block:BlockPos.betweenClosed(pos.offset(-22,-4,-34),pos.offset(22,-1,34)))
            sea.setBlock(block,(block.getY()==pos.getY()-4 || Math.abs(block.getX()-pos.getX())==22
                || Math.abs(block.getZ()-pos.getZ())==34 ? Blocks.STONE : Blocks.WATER).defaultBlockState(),18);
        var mgr=FactionManager.get(sea.getServer());
        String prefix="trial"+UUID.randomUUID().toString().substring(0,8);
        var a=mgr.create(prefix+"blue",0x5599ff);
        var b=mgr.create(prefix+"red",0xff0000);
        Brig first=Brig.create(sea,false);
        Coaster second=(Coaster)BuiltInRegistries.ENTITY_TYPE.get(Coaster.ID).create(sea);
        WoodenShip[] ships={first,second};
        var owner=new ServerPlayer(sea.getServer(),sea,new GameProfile(UUID.randomUUID(),"HullTester"),net.minecraft.server.level.ClientInformation.createDefault());
        owner.connection = new TrialConnection(owner);
        var hand=InteractionHand.MAIN_HAND;
        owner.moveTo(pos.getX(),pos.getY()+3,pos.getZ());
        sea.addNewPlayer(owner);
        leaks(h,owner,pos);
        for(int i=0;i<2;i++){
            var s=ships[i];
            s.moveTo(pos.getX()+(i==0?-11:11),pos.getY(),pos.getZ()-20,0,0);
            sea.addFreshEntity(s);
            for(String item:new String[]{"cannon","cannonball"}) {
                owner.setItemInHand(hand,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships",item))));
                s.hardware().use(i==0?4:0,owner,hand);
            }
            for(int j=0;j<3;j++){
                var n=(NpcEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","npc")).create(sea);
                n.moveTo(s.position());n.setPersistenceRequired();
                var f=new FactionData();f.faction=i==0?a.id():b.id();n.setFactionData(f);
                n.setItemSlot(EquipmentSlot.MAINHAND,new ItemStack(Items.IRON_SWORD));
                sea.addFreshEntity(n);
                h.assertTrue(CaptainApi.restoreSeat(n,s,j==0),"seat "+i+" "+j);
            }
        }
        var copy=Brig.create(sea,false);
        var impact=first.createRound(sea);
        impact.setPos(first.getX()-3,first.getY()+1,first.getZ());
        first.hurt(sea.damageSources().explosion(impact,null),14);
        copy.load(first.saveWithoutId(new CompoundTag()));
        h.assertTrue(HullLeaks.open(copy)==1,"saved leak");
        // Exercise the same once-a-second tick as a loaded vessel. No level
        // time jumps, and this copy never joins the actual encounter.
        copy.restoreHullDamage(copy.maxHull() * .75F);
        for (int i = 0; i < 36; i++) { copy.tickCount += 20; HullLeaks.tick(copy); }
        h.assertTrue(copy.damageFraction() == .75F && HullLeaks.open(copy) == 1, "open leak healed");
        owner.setItemInHand(hand,new ItemStack(Items.BIRCH_PLANKS,2));
        HullLeaks.patch(copy,owner,hand);
        for (int i = 0; i < 20 && HullLeaks.water(copy) > 0; i++) HullLeaks.tick(copy);
        h.assertTrue(HullLeaks.water(copy) == 0 && copy.damageFraction() == .75F, "wet repair");
        for (int i = 0; i < 14; i++) HullLeaks.tick(copy);
        h.assertTrue(HullLeaks.weathered(copy) && Math.abs(copy.damageFraction() - .55F) < .001F, "gradual repair");
        var reload = Brig.create(sea,false);
        reload.load(copy.saveWithoutId(new CompoundTag()));
        h.assertTrue(HullLeaks.weathered(reload), "repair lost on reload");
        reload.hurt(sea.damageSources().generic(), 1);
        h.assertTrue(!HullLeaks.weathered(reload), "damage should interrupt curing");
        HullLeaks.strike(reload, reload.position().add(3, 1, 0));
        for (int i = 0; i < 35; i++) HullLeaks.tick(reload);
        h.assertTrue(HullLeaks.open(reload) == 1 && reload.damageFraction() > .54F, "new hole must stop repair");
        copy.restoreHullDamage(copy.maxHull() * .30F);
        for (int i = 14; i < 20; i++) HullLeaks.tick(copy);
        h.assertTrue(copy.damageFraction() == 0 && HullLeaks.weathered(copy), "rounding cost an extra repair plank");
        for (int i = 20; i < 30; i++) HullLeaks.tick(copy);
        h.assertTrue(copy.damageFraction() == 0 && copy.hullScars().isEmpty(), "repair never finished");
        System.out.println("HULL MENDING verified wet, open, interrupted, reload and complete");
        // An independent neutral crew uses the actual chest and server tick loop.
        var tender=Brig.create(sea,false);
        tender.moveTo(pos.getX(),pos.getY(),pos.getZ()+18,0,0);
        tender.setCaptainRig(false,true);
        sea.addFreshEntity(tender);
        owner.setItemInHand(hand,new ItemStack(Items.CHEST));
        tender.weatherDeck().use(4,owner,hand);
        tender.weatherDeck().inheritCargo(new net.minecraft.world.SimpleContainer(
                new ItemStack(Items.EMERALD,4),new ItemStack(Items.BIRCH_PLANKS,1),new ItemStack(Items.OAK_PLANKS,2)));
        var hands=new java.util.ArrayList<NpcEntity>();
        for(int i=0;i<3;i++) {
            var crew=(NpcEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","npc")).create(sea);
            crew.moveTo(tender.position());crew.setPersistenceRequired();sea.addFreshEntity(crew);
            h.assertTrue(CaptainApi.restoreSeat(crew,tender,i==0),"repair seat");
            crew.setItemInHand(hand,new ItemStack(Items.IRON_SWORD));
            crew.setItemInHand(InteractionHand.OFF_HAND,new ItemStack(Items.SHIELD));
            hands.add(crew);
        }
        h.assertTrue(DamageControl.supplies(tender)==3,"supply count");
        // Start a dry repair, then flood the hull before the first fitting.
        TimberCuts.strike(tender,new net.minecraft.world.phys.Vec3(1.75,1.25,1.44),new net.minecraft.world.phys.Vec3(0,1,0));
        h.runAtTickTime(9,()->h.assertTrue(hands.stream().anyMatch(m-> {
            var task=DamageControl.assignment(tender,m);
            return task!=null && task.getInt("Hole")==-1;
        }),"missing dry order"));
        var yard=Brig.create(sea,false);
        yard.moveTo(pos.getX()-14,pos.getY(),pos.getZ()+16,0,0);
        yard.setCaptainRig(false,true);
        sea.addFreshEntity(yard);
        owner.setItemInHand(hand,new ItemStack(Items.CHEST));
        yard.weatherDeck().use(4,owner,hand);
        owner.setNoGravity(true);
        var hammer=new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships","shipwright_hammer")));
        var off=InteractionHand.OFF_HAND;
        // An intact deck must remain usable with a remote opening, with no
        // openings at all and after fitting an iron bow. Do not spend at 100%.
        var hullTest=Brig.create(sea,false);
        hullTest.moveTo(pos.getX()+14,pos.getY(),pos.getZ()+16,0,0);
        hullTest.setCaptainRig(false,true);
        sea.addFreshEntity(hullTest);
        var builder=new ServerPlayer(sea.getServer(),sea,new GameProfile(UUID.randomUUID(),"Carpenter"),net.minecraft.server.level.ClientInformation.createDefault());
        builder.connection = new TrialConnection(builder);
        builder.setNoGravity(true);
        builder.moveTo(hullTest.position().add(1.84,1.30,-.18));
        sea.addNewPlayer(builder);
        Runnable deckClick=()->{
            builder.moveTo(hullTest.position().add(1.84,1.30,-.18));
            builder.setXRot(45);builder.setYRot(3);
            h.assertTrue(hullTest.interact(builder,hand).consumesAction(),"timber click");
        };
        h.runAtTickTime(30,()->{
            hullTest.restoreHullDamage(hullTest.maxHull()*.55F);
            builder.setItemInHand(hand,hammer.copy());
            builder.setItemInHand(off,new ItemStack(Items.SPRUCE_PLANKS,6));
            deckClick.run();
        });
        h.runAtTickTime(67,()->{
            h.assertTrue(Math.abs(hullTest.damageFraction()-.35F)<.001 && builder.getOffhandItem().getCount()==5,
                    "intact deck repair "+hullTest.damageFraction()+" "+builder.getOffhandItem());
            TimberCuts.strike(hullTest,new net.minecraft.world.phys.Vec3(-2.125,2.875,-7.875),new net.minecraft.world.phys.Vec3(1,0,0));
            deckClick.run();
        });
        h.runAtTickTime(104,()->{
            h.assertTrue(Math.abs(hullTest.damageFraction()-.15F)<.001 && HullLeaks.open(hullTest)==1,
                    "deck click redirected to remote cabin");
            TimberCuts.repair(hullTest,0);
            hullTest.fitBow();
            deckClick.run();
        });
        h.runAtTickTime(141,()->{
            h.assertTrue(hullTest.ironBow() && hullTest.damageFraction()==0 && builder.getOffhandItem().getCount()==3,"reinforced repair");
            deckClick.run();
        });
        h.runAtTickTime(178,()->{
            h.assertTrue(builder.getOffhandItem().getCount()==3,"100% repair charge");
            hullTest.restoreHullDamage(10);
            deckClick.run();
            builder.setYRot(180);builder.setXRot(-20);
        });
        h.runAtTickTime(215,()->{
            h.assertTrue(builder.getOffhandItem().getCount()==3 && Math.abs(hullTest.damageFraction()-.2F)<.001,"turned away during repair");
            sea.removePlayerImmediately(builder,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            hullTest.discard();
            System.out.println("TIMBER intact deck, remote cut, reinforced bow, cap, cancellation OK");
        });
        h.runAtTickTime(2,()->{
            owner.moveTo(yard.position().add(1.75,1.28,0));
            owner.setXRot(49);owner.setYRot(0);
            owner.setItemInHand(hand,hammer);
            owner.setItemInHand(off,new ItemStack(Items.ACACIA_PLANKS,3));
            TimberCuts.strike(yard,new net.minecraft.world.phys.Vec3(1.75,1.25,1.44),new net.minecraft.world.phys.Vec3(0,1,0));
            h.assertTrue(ShipRepair.begin(yard,owner,hand),"hammer did not start");
        });
        h.runAtTickTime(3,()->owner.setItemInHand(hand,ItemStack.EMPTY));
        h.runAtTickTime(5,()->{
            h.assertTrue(HullLeaks.open(yard)==1 && owner.getOffhandItem().getCount()==3,"interrupted repair");
            owner.setItemInHand(hand,hammer);
            owner.moveTo(yard.position().add(1.75,1.28,0));
            owner.setXRot(49);owner.setYRot(0);
            h.assertTrue(yard.interact(owner,hand).consumesAction(),"hammer click");
            yard.interact(owner,hand);
        });
        h.runAtTickTime(30,()->h.assertTrue(HullLeaks.open(yard)==1 && owner.getOffhandItem().getCount()==3,"premature hammer charge"));
        h.runAtTickTime(34,()->{
            h.assertTrue(HullLeaks.open(yard)==0 && owner.getOffhandItem().getCount()==2,"hammer count "+owner.getOffhandItem()+" holes "+HullLeaks.open(yard));
            owner.setItemInHand(hand,new ItemStack(Items.OAK_PLANKS,2));
            owner.setItemInHand(off,ItemStack.EMPTY);
            var worker=(NpcEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","npc")).create(sea);
            worker.moveTo(yard.position());worker.setPersistenceRequired();sea.addFreshEntity(worker);
            h.assertTrue(CaptainApi.restoreSeat(worker,yard,false),"dry seat");
            yard.weatherDeck().inheritCargo(new net.minecraft.world.SimpleContainer(new ItemStack(Items.BIRCH_PLANKS,3)));
            TimberCuts.strike(yard,new net.minecraft.world.phys.Vec3(1.75,1.25,1.44),new net.minecraft.world.phys.Vec3(0,1,0));
            TimberCuts.strike(yard,new net.minecraft.world.phys.Vec3(-2.125,2.875,-7.875),new net.minecraft.world.phys.Vec3(1,0,0));
            h.assertTrue(TimberCuts.of(yard).size()==2,"deck and cabin");
        });
        h.runAtTickTime(315,()->{
            h.assertTrue(HullLeaks.open(yard)==0 && DamageControl.supplies(yard)==1,"dry crew repair "+yard.hullScars());
            for(var rider:java.util.List.copyOf(yard.getPassengers()))rider.discard();
            yard.discard();
            System.out.println("CARPENTRY preemption, hammer, deck and cabin verified");
        });

        h.runAtTickTime(10,()->{
            for(int j=0;j<3;j++)HullLeaks.strike(tender,tender.position().add(-3,1,2.7));
        });
        h.runAtTickTime(20,()->{
            h.assertTrue(hands.stream().filter(m->DamageControl.assignment(tender,m)!=null).count()==1,"duplicate or missing carpenter");
            h.assertTrue(DamageControl.supplies(tender)==3,"materials charged before repair");
        });
        // Three courses of a hole. Inspect the synchronized order at every first
        // contact, before the second contact can consume a single plank.
        int[] swings={0};
        long[] lastImpact={0};
        for(int tick=15;tick<162;tick++)h.runAtTickTime(tick,()->{
            for(var sailor:hands) {
                var job=DamageControl.assignment(tender,sailor);
                if(job==null || !job.contains("Fit") || job.getInt("Hole")<0 || job.getBoolean("Done"))continue;
                if(DamageControl.stroke(tender,job,1)!=ShipRepair.FIRST)continue;
                long stamp=job.getLong("Fit");
                if(swings[0]>0)h.assertTrue(stamp-lastImpact[0]==ShipRepair.END,"hammer cycle");
                lastImpact[0]=stamp;
                h.assertTrue(DamageControl.supplies(tender)==3-swings[0],"charged before impact");
                var target=DamageControl.target(job);
                h.assertTrue(target.x< -1.7 && target.x> -3.6 && Math.abs(target.z-2.7)<.04 &&
                        target.y==HullLeaks.markY(tender,HullLeaks.scar(tender,job.getInt("Hole"))),"hammer target "+target);
                h.assertTrue(job.getString("Plank").equals(swings[0]==0?"minecraft:birch_planks":"minecraft:oak_planks"),
                        "repair board "+job.getString("Plank"));
                swings[0]++;
            }
        });
        h.runAtTickTime(162,()->{
            h.assertTrue(swings[0]==3,"expected 3 pairs of swings, saw "+swings[0]);
            h.assertTrue(hands.stream().allMatch(m->m.getMainHandItem().is(Items.IRON_SWORD) &&
                    m.getOffhandItem().is(Items.SHIELD)),"repair replaced equipment");
            System.out.println("CREW TOOLS verified 3 pairs, target, mixed wood and preserved equipment");
            h.assertTrue(HullLeaks.inflow(tender)==0 && DamageControl.supplies(tender)==0,"crew failed three-board repair");
            h.assertTrue(TimberCuts.of(tender).size()==1,"dry work stole a plank from a leak");
            var cargo=new CompoundTag();
            tender.weatherDeck().save(cargo);
            var contents=cargo.getCompound("DeckHold4").getList("Items",10);
            h.assertTrue(contents.size()==1 && contents.getCompound(0).getString("id").equals("minecraft:emerald"),"cargo consumed");
            h.assertTrue(hands.stream().allMatch(m->m.getVehicle()==tender),"crew left a repaired ship");
            for(var sailor:hands) {
                var job=DamageControl.assignment(tender,sailor);
                if(job!=null) {
                    System.out.println("CARPENTER RETURN "+job+" now "+sea.getGameTime());
                    h.assertTrue(job.getBoolean("Return"),"crew is not returning "+job);
                }
            }
        });
        // The carpenter on the opposite rail has a longer return path after
        // being diverted from the deck. Check the original seat before reflooding.
        h.runAtTickTime(196,()->{
            h.assertTrue(hands.stream().allMatch(m->m.getVehicle()==tender && DamageControl.assignment(tender,m)==null),"seat after repair "+tender.hullScars());
            HullLeaks.strike(tender,tender.position().add(-3,1,2.7));
            var flooded=tender.hullScars().copy();flooded.putInt("Water",98);tender.hullScars(flooded);
        });
        h.runAtTickTime(271,()->{
            h.assertTrue(HullLeaks.foundering(tender)>0 && HullLeaks.foundering(tender)<5,"abandon timing");
            for(var m:hands) {
                h.assertTrue(m.isAlive() && !m.isPassenger() && Math.abs(m.getX()-tender.getX())>3.1,"sailor did not clear the rail "+m.position());
                m.discard();
            }
            System.out.println("DAMAGE CONTROL three planks, cargo protected, all three clear of hull");
            tender.discard();
        });

        owner.setItemInHand(hand,new ItemStack(Items.OAK_PLANKS,2));
        h.runAtTickTime(36,()->{
            var controls = sea.getEntitiesOfClass(CabinEntrance.class, first.getBoundingBox().inflate(14),
                    part -> part.hull() == first && part.isPickable());
            h.assertTrue(!controls.isEmpty() && controls.stream().noneMatch(CabinEntrance::canBeHitByProjectile),
                    "deck controls must accept clicks without intercepting arrows");
            h.assertTrue(!first.inFactionBattle() && first.hardware().loaded(4),"neutral ships fired");
            h.assertTrue(HullLeaks.water(first)>0,"dry breach");
            h.assertTrue(first.interact(owner,hand).consumesAction() && HullLeaks.open(first)==0,"patch");
            h.assertTrue(owner.getItemInHand(hand).getCount()==1,"plank count");
            sea.removePlayerImmediately(owner,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            mgr.setRelation(a.id(),b.id(),Relation.ENEMY);
        });
        boolean[] fired={false,false};
        int[] airborne={0};
        for(int tick=26;tick<=520;tick++)h.runAtTickTime(tick,()->{
            var flight=first.getPassengers().stream().filter(e -> e instanceof NpcEntity n && CaptainApi.deckPose(n,.5F)>.7F).toList();
            airborne[0]=Math.max(airborne[0],flight.size());
            for(int i=0;i<flight.size();i++) for(int j=0;j<i;j++){
                var a1=(NpcEntity)flight.get(i);
                var a2=(NpcEntity)flight.get(j);
                h.assertTrue(CrewPost.ropeSlot(first,a1)!=CrewPost.ropeSlot(first,a2),"two crew share one line");
                h.assertTrue(a1.distanceToSqr(a2)>.5,"crew collided in midair");
            }
            for(var entity:sea.getAllEntities())if(entity instanceof Projectile && entity instanceof HullImpact shot) {
                for(int i=0;i<2;i++)if(shot.launchHull()==ships[i])fired[i]=true;
            }
        });
        h.runAtTickTime(525,()->{
            h.assertTrue(fired[0] && fired[1],"expected a volley from each faction");
            h.assertTrue(airborne[0]==3,"expected three simultaneous swings, got "+airborne[0]);
            System.out.println("BOARDING simultaneous lines="+airborne[0]);
            mgr.delete(a.id());mgr.delete(b.id());
            release.run();
            h.succeed();
        });
    }
}
