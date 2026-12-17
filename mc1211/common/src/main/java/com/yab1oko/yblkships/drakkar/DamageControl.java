package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.DeckWalking;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

/** Ship-local orders. A sailor keeps their seat while walking to the rail.
 * Only the server consumes supplies, on the very tick a plank is fitted. */
public final class DamageControl {
    private DamageControl() {}
    private static final String WORK="RepairCrew", LEAVE="Abandon";
    /** One read of the hold picks both the visible board and the slot to debit.
     * Never put a temporary tool or a cargo stack in a mob's inventory. */
    static final class Stock {
        private SimpleContainer bin;
        private int slot, count;
        void scan(SimpleContainer cargo,ItemStack fitting) {
            if(!fitting.is(Items.CHEST) && !fitting.is(Items.BARREL) && !fitting.is(Items.TRAPPED_CHEST))return;
            for(int i=0;i<cargo.getContainerSize();i++) {
                ItemStack stack=cargo.getItem(i);
                if(!stack.is(ItemTags.PLANKS))continue;
                if(bin==null){bin=cargo;slot=i;}
                count+=stack.getCount();
            }
        }
        String material() {
            return bin==null?"":BuiltInRegistries.ITEM.getKey(bin.getItem(slot).getItem()).toString();
        }
        boolean take() {
            return bin!=null && bin.getItem(slot).is(ItemTags.PLANKS) && !bin.removeItem(slot,1).isEmpty();
        }
    }

    private static Stock cargo(WoodenShip s) {
        Stock stock=new Stock();
        if(s instanceof Brig b)b.weatherDeck().repairPlanks(stock);
        else if(s instanceof Coaster c)c.weatherDeck().repairPlanks(stock);
        else if(s instanceof Drakkar d)d.repairPlanks(stock);
        return stock;
    }

    public static int supplies(WoodenShip ship) { return cargo(ship).count; }
    public static boolean leaving(WoodenShip s) { return s.hullScars().contains(LEAVE); }

    private static void publish(WoodenShip s,String name,CompoundTag order) {
        var state=s.hullScars().copy();
        if(order==null)state.remove(name);else state.put(name,order);
        s.hullScars(state);
    }

    private static Vec3 local(WoodenShip ship,Entity mob) {
        return mob.position().subtract(ship.position()).yRot(ship.getYRot()*Mth.DEG_TO_RAD);
    }
    private static Vec3 at(CompoundTag tag,String key) {
        return new Vec3(tag.getDouble(key+"X"),tag.getDouble(key+"Y"),tag.getDouble(key+"Z"));
    }
    private static void put(CompoundTag tag,String key,Vec3 p) {
        tag.putDouble(key+"X",p.x);tag.putDouble(key+"Y",p.y);tag.putDouble(key+"Z",p.z);
    }
    private static CompoundTag route(Mob hand,Vec3 from,Vec3 to,long now,int ticks) {
        var tag=new CompoundTag();
        tag.putUUID("Crew",hand.getUUID());
        put(tag,"From",from);put(tag,"To",to);
        tag.putLong("Start",now);tag.putInt("Walk",ticks);
        return tag;
    }

    public static CompoundTag assignment(WoodenShip s,Entity m) {
        var state=s.hullScars();
        if(state.contains(LEAVE)) {
            var all=state.getCompound(LEAVE);
            return all.contains(m.getStringUUID()) ? all.getCompound(m.getStringUUID()) : null;
        }
        if(!state.contains(WORK))return null;
        var job=state.getCompound(WORK);
        return job.hasUUID("Crew") && job.getUUID("Crew").equals(m.getUUID()) ? job:null;
    }

    public static float elapsed(WoodenShip s,CompoundTag job,float partial) {
        return s.level().getGameTime()-job.getLong("Start")-1+partial;
    }
    public static Vec3 target(CompoundTag job) { return at(job,"Target"); }

    public static float stroke(WoodenShip ship,CompoundTag job,float partial) {
        return ship.level().getGameTime()-job.getLong("Fit")+ShipRepair.SECOND-1+partial;
    }

    public static float heading(WoodenShip s,CompoundTag job) {
        var dest=at(job,"To");
        double t=Mth.clamp(elapsed(s,job,1)/Math.max(1,job.getInt("Walk")),0,1);
        Vec3 delta=along(job,Math.min(1,t+.08)).subtract(along(job,t));
        // Start turning into the work during the last few steps.
        if(job.contains("TargetX") && elapsed(s,job,1)>=job.getInt("Walk")-7)delta=target(job).subtract(dest);
        if(delta.horizontalDistanceSqr()<.000001)return s.getYRot()+(dest.x<0 ? 90 : -90);
        return s.getYRot()-(float)Math.toDegrees(Math.atan2(delta.x,delta.z));
    }

    static Vec3 position(WoodenShip s,Entity rider) {
        var job=assignment(s,rider);
        if(job==null)return null;
        double t=Mth.clamp(elapsed(s,job,1)/Math.max(1,job.getInt("Walk")),0,1);
        Vec3 foot=along(job,t);
        if(s instanceof Brig brig && foot.z> -5.8 && foot.y>brig.deckHeight(foot.z)+.3 && !leaving(s))
            foot=new Vec3(foot.x,brig.deckHeight(foot.z)+.02,foot.z);
        return s.position().add(foot.yRot(-s.getYRot()*Mth.DEG_TO_RAD));
    }

    private static Vec3 post(WoodenShip s,int side,Vec3 target) {
        double z=target.z;
        double reach=Math.max(.35,Math.abs(target.x)-.68);
        z=Mth.clamp(z,-s.hull().halfLength()*.72,s.hull().halfLength()*.72);
        if(s instanceof Brig b) {
            z=Mth.clamp(z,-8.8,6.95);
            return new Vec3(side*Math.min(reach,z< -6.15?1.62:2.66-Math.max(0,z-3.5)*.49),b.deckHeight(z)+.02,z);
        }
        if(s instanceof Coaster c) {
            z=Mth.clamp(z,-5.15,5.25);
            return new Vec3(side*Math.min(reach,z< -2.7?1.36:1.75-Math.max(0,z-2.7)*.46),c.floorHeight(z),z);
        }
        return new Vec3(side*Math.min(reach,s.hull().halfWidth()*.61),DeckWalking.floorOffset(s),z);
    }

    private static boolean sailor(Entity e) {
        return e instanceof Mob m && m.isAlive() && CrewPost.standing(m);
    }

    private static Vec3 dryPost(WoodenShip s,TimberCuts.Opening cut) {
        Vec3 p=cut.centre();
        double x=p.x+(p.x<0?.77:-.77),z=p.z;
        if(cut.axis()==2) { x=p.x; z+=.85; }
        if(s instanceof Brig b) {
            z=Mth.clamp(z,-8.92,6.45);
            boolean roof=cut.axis()==1 && p.y>3.7;
            double width=z< -6 ? 1.65:Math.min(2.42,Math.max(.7,4.6-.61*z));
            return new Vec3(Mth.clamp(x,-width,width),roof?Brig.ROOF_HEIGHT:b.deckHeight(z)+.02,z);
        }
        if(s instanceof Coaster c) {
            z=Mth.clamp(z,-5.15,5.25);
            boolean roof=cut.axis()==1 && p.y>4.1;
            return new Vec3(Mth.clamp(x,-1.36,1.36),roof?Coaster.ROOF_HEIGHT:c.floorHeight(z),z);
        }
        return new Vec3(x,DeckWalking.floorOffset(s),z);
    }

    // Route through the doorway in both directions. Store the waypoints in
    // local space so a turn of the ship never changes a sailor's destination.
    private static CompoundTag walk(WoodenShip s,Mob m,Vec3 to,long now) {
        Vec3 from=local(s,m);
        var order=route(m,from,to,now,Math.max(7,(int)Math.ceil(from.distanceTo(to)/.15)));
        if(!(s instanceof Brig || s instanceof Coaster))return order;
        boolean brig=s instanceof Brig;
        double door=brig?-6.28:-2.95;
        if((from.z<door)==(to.z<door) || Math.max(from.y,to.y)>3.45)return order;
        double side=from.z<door?-1:1;
        var a=new Vec3(brig?1.26:.87,brig?1.77:2.425,door+side*.58);
        var b=a.add(0,0,-side*1.16);
        put(order,"Entry",a); put(order,"Exit",b);
        order.putInt("Walk",(int)Math.ceil((from.distanceTo(a)+1.16+to.distanceTo(b))/.15));
        if(s instanceof Brig ship && !ship.doorOpen())ship.toggleDoor();
        if(s instanceof Coaster ship)ship.openForCrew();
        return order;
    }

    private static Vec3 along(CompoundTag job,double t) {
        Vec3 from=at(job,"From"),to=at(job,"To");
        if(!job.contains("EntryX"))return from.lerp(to,t);
        Vec3 a=at(job,"Entry"),b=at(job,"Exit");
        double first=from.distanceTo(a),last=b.distanceTo(to);
        double dist=t*(first+1.16+last);
        if(dist<first)return from.lerp(a,dist/first);
        if(dist<first+1.16)return a.lerp(b,(dist-first)/1.16);
        return last<.001?to:b.lerp(to,(dist-first-1.16)/last);
    }

    private static int dryIndex(WoodenShip s,CompoundTag job) {
        var cuts=TimberCuts.of(s);
        for(int i=0;i<cuts.size();i++) {
            var cut=cuts.get(i);
            if(cut.axis()==job.getInt("Axis") && cut.layer()==job.getInt("Layer")
                    && cut.centre().equals(at(job,"Target")))return i;
        }
        return -1;
    }

    private static void start(WoodenShip s,long now,Mob assigned,Vec3 home) {
        int worst=0,slot=-1;
        for(int i=0;i<HullLeaks.LIMIT;i++) {
            int need=HullLeaks.needed(HullLeaks.scar(s,i));
            if(need>worst){slot=i;worst=need;}
        }
        if(slot<0 && TimberCuts.of(s).isEmpty())return;
        var cut=slot<0?TimberCuts.of(s).get(0):null;
        var hole=slot<0?null:HullLeaks.scar(s,slot);
        var stock=cargo(s);
        if(stock.count==0)return;
        Vec3 point=cut==null?HullSight.breachPoint(s,hole):cut.centre();
        var dest=cut==null?post(s,hole.getInt("Side"),point):dryPost(s,cut);
        Mob hand=assigned;
        double best=Double.MAX_VALUE;
        if(hand==null)for(var e:s.getPassengers())if(sailor(e) && e instanceof Mob m && !m.isNoAi()
                && !CrewPost.crossing(s,m) && !m.isSleeping()) {
            double cost=local(s,m).distanceToSqr(dest)+(s.getControllingPassenger()==m ? 400 : 0);
            if(cost<best){best=cost;hand=m;}
        }
        if(hand==null)return;
        var job=walk(s,hand,dest,now);
        put(job,"Home",home==null?local(s,hand):home);
        put(job,"Target",point);
        job.putString("Plank",stock.material());
        if(cut!=null) {
            job.putInt("Axis",cut.axis());job.putInt("Layer",cut.layer());
        }
        job.putInt("Hole",slot);
        job.putLong("Fit",now+job.getInt("Walk")+ShipRepair.SECOND);
        publish(s,WORK,job);
    }

    private static void work(WoodenShip s,ServerLevel sea,long now,CompoundTag job) {
        if(!job.hasUUID("Crew") || !(sea.getEntity(job.getUUID("Crew")) instanceof Mob m)
                || !m.isAlive() || m.isNoAi() || m.getVehicle()!=s || CrewPost.crossing(s,m)) {
            publish(s,WORK,null);return;
        }
        long reached=job.getLong("Start")+job.getInt("Walk");
        boolean back=job.getBoolean("Return");
        int slot=job.getInt("Hole");
        Vec3 home=at(job,back?"To":job.contains("HomeX")?"Home":"From");
        if((back || slot<0) && HullLeaks.inflow(s)>0 && supplies(s)>0) {
            start(s,now,m,home);
            return;
        }
        if(back) {
            if(now>=reached)publish(s,WORK,null);
            return;
        }
        // A completed blow still needs a follow-through before the sailor moves.
        if(job.getBoolean("Done") && now-job.getLong("Fit")<ShipRepair.END-ShipRepair.SECOND)return;
        var stock=cargo(s);
        int dry=slot<0?dryIndex(s,job):-1;
        var hole=slot>=0 && slot<HullLeaks.LIMIT?HullLeaks.scar(s,slot):null;
        Vec3 point=target(job);
        boolean active=slot<0 ? dry>=0 : HullLeaks.needed(hole)>0 &&
                hole.getInt("Side")==Math.signum(point.x) && Math.abs(hole.getFloat("Z")-point.z)<.001;
        if(!job.getBoolean("Done") && active && stock.count>0 && job.contains("Plank")) {
            if(!job.getString("Plank").equals(stock.material())) {
                job=job.copy();
                job.putString("Plank",stock.material());
                publish(s,WORK,job);
            }
            if(now<reached)return;
            long time=now-job.getLong("Fit")+ShipRepair.SECOND;
            if(time<ShipRepair.FIRST || time>ShipRepair.FIRST && time<ShipRepair.SECOND)return;
            // Do not complete an abandoned swing when a chunk is loaded again.
            if(time>ShipRepair.SECOND) {
                var next=job.copy();
                next.putLong("Fit",now+ShipRepair.SECOND);
                publish(s,WORK,next);
                return;
            }
            boolean first=time==ShipRepair.FIRST;
            if(first || stock.take()) {
                Vec3 impact=s.position().add(point.yRot(-s.getYRot()*Mth.DEG_TO_RAD));
                ShipRepair.impact(sea,impact,m.getEyePosition(),s.wood().getDeckItem(),first);
                if(first)return;
                if(slot<0)TimberCuts.repair(s,dry);
                else HullLeaks.fitBoard(s,slot,false);
                var next=job.copy();
                var remaining=cargo(s);
                if(slot>=0 && HullLeaks.needed(HullLeaks.scar(s,slot))>0 && remaining.count>0) {
                    next.putLong("Fit",now+ShipRepair.END);
                    next.putString("Plank",remaining.material());
                } else next.putBoolean("Done",true);
                publish(s,WORK,next);
                return;
            }
        }
        if(HullLeaks.open(s)>0 && stock.count>0) {
            start(s,now,m,home);
            return;
        }
        var returning=walk(s,m,home,now);
        returning.putBoolean("Return",true);
        publish(s,WORK,returning);
    }

    /** Walking contacts use the ordinary deck release packet on takeoff. */
    public static boolean releaseWalker(WoodenShip s,Mob m) {
        if(!leaving(s) || !sailor(m) || m.isPassenger() || m.isLeashed())return false;
        Vec3 foot=local(s,m);
        if(Math.abs(foot.x)>s.hull().halfWidth()+.25 || Math.abs(foot.z)>s.hull().halfLength()+.25
                || foot.y<0 || foot.y>5.5)return false;
        jump(s,m,foot);
        return true;
    }

    private static void jump(WoodenShip s,Mob m,Vec3 p) {
        int side=p.x<0?-1:1;
        m.stopRiding();
        m.stopUsingItem();m.setTarget(null);m.getNavigation().stop();
        var spot=s.position().add(p.yRot(-s.getYRot()*Mth.DEG_TO_RAD));
        m.setPos(spot.x,spot.y+.06,spot.z);
        m.setOnGround(false);m.fallDistance=0;
        float yaw=s.getYRot()-side*90;
        m.setYRot(yaw);m.setYBodyRot(yaw);m.setYHeadRot(yaw);
        double speed=Mth.clamp((s.hull().halfWidth()+1.85-Math.abs(p.x))*.14,.38,.8);
        var leap=new Vec3(side*speed,.49,Mth.clamp(p.z*.022,-.13,.13));
        m.setDeltaMovement(leap.yRot(-s.getYRot()*Mth.DEG_TO_RAD).add(s.getDeltaMovement().multiply(1,0,1)));
        m.hasImpulse=true;m.hurtMarked=true;
    }

    private static void abandon(WoodenShip s,long now) {
        var orders=new CompoundTag();
        int i=0;
        for(var e:s.getPassengers())if(sailor(e) && e instanceof Mob m) {
            Vec3 from=local(s,m);
            int side=Math.abs(from.x)>.35 ? (from.x<0?-1:1) : (i%2==0?1:-1);
            double edge=s.hull().halfWidth()*.84;
            if(s instanceof Brig && Math.abs(from.z)>5.5)edge=1.64;
            if(s instanceof Coaster && from.z< -2.7)edge=1.35;
            var dest=new Vec3(side*edge,from.y,from.z);
            int run=Mth.clamp((int)(from.distanceTo(dest)/.17),5,19);
            orders.put(m.getStringUUID(),route(m,from,dest,now+2*(i++%4),run));
        }
        if(!(s instanceof Brig b && b.raider()) && !s.transfer().isEmpty())s.transfer(new CompoundTag());
        publish(s,WORK,null);
        publish(s,LEAVE,orders);
    }

    static void tick(WoodenShip s,ServerLevel sea) {
        long now=sea.getGameTime();
        int stage=HullLeaks.foundering(s);
        int need=HullLeaks.inflow(s)/2;
        if(stage==0 && leaving(s))publish(s,LEAVE,null);
        if(HullLeaks.open(s)>0 && !leaving(s) && !s.hullScars().contains(WORK) && (now%5==0 || stage>=2))start(s,now,null,null);
        if(stage>=2 && !leaving(s)) {
            // Reserve enough time to reach the rail before the deck submerges.
            var job=s.hullScars().getCompound(WORK);
            long wait=Math.max(0,job.getLong("Fit")-now);
            if(supplies(s)<need || job.isEmpty() && stage>=3 ||
                    wait+Math.max(0,need-1)*ShipRepair.END > (9-stage)*20L) abandon(s,now);
        }
        if(leaving(s)) {
            for(var rider:List.copyOf(s.getPassengers()))if(sailor(rider) && rider instanceof Mob m) {
                var job=assignment(s,m);
                if(job==null || elapsed(s,job,1)>=job.getInt("Walk"))jump(s,m,job==null?local(s,m):at(job,"To"));
            }
            return;
        }
        if(s.hullScars().contains(WORK))work(s,sea,now,s.hullScars().getCompound(WORK));
    }
}
