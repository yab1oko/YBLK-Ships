package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.physics.DeckWalking;
import java.util.ArrayList;
import java.util.List;
import java.util.Comparator;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractIllager;
import net.minecraft.world.phys.Vec3;

/** Transient transfer between two moving decks. Keep the original seat reserved
 * until the receiving deck accepts the walker. No saved or client-supplied target. */
final class Boarding {
    static final int TICKS=21;

    private static Vec3 local(WoodenShip ship,Vec3 world) {
        return world.subtract(ship.position()).yRot(ship.getYRot()*Mth.DEG_TO_RAD);
    }
    private static boolean eligible(Brig source,Brig target) {
        if(source==target || !target.raider() || !RaiderShips.isRaid(target) || !target.isAlive())return false;
        Vec3 p=local(source,target.position());
        return Math.abs(p.x)<11 && Math.abs(p.z)<6 && Math.abs(p.y)<1.5
            && Math.abs(Mth.sin((target.getYRot()-source.getYRot())*Mth.DEG_TO_RAD))<.55;
    }

    static final int CAPACITY = 3;

    // One destination per wave. The individual paths are immutable once published.
    private static ListTag lines(WoodenShip source) {
        return source.transfer().getList("Lines", Tag.TAG_COMPOUND);
    }

    static CompoundTag line(WoodenShip source, Entity rider) {
        ListTag active = lines(source);
        for (int i=0; i<active.size(); i++) {
            CompoundTag line = active.getCompound(i);
            if (rider.getUUID().equals(line.getUUID("Crew"))) return line;
        }
        return null;
    }

    static boolean begin(Brig source, Mob crew) {
        if (!(source.level() instanceof ServerLevel sea) || source.battle!=null || DamageControl.assignment(source,crew)!=null || line(source,crew)!=null)
            return false;
        ListTag active = lines(source);
        if (active.size()>=CAPACITY) return false;
        Brig target;
        if (active.isEmpty()) {
            target=sea.getEntitiesOfClass(Brig.class,source.getBoundingBox().inflate(12,3,12),
                b->eligible(source,b)).stream().min(Comparator.comparingDouble(b->b.distanceToSqr(crew))).orElse(null);
        } else {
            target=sea.getEntity(source.transfer().getInt("Target")) instanceof Brig b && eligible(source,b) ? b : null;
        }
        if (target==null) return false;
        // A player's order only moves the selected sailor. Never retime an earlier order.
        double preferred = local(target,crew.position()).z;
        double best = Double.MAX_VALUE;
        CompoundTag chosen = null;
        for (int slot=-1; slot<=1; slot++) {
            double z = slot*1.65;
            if (Math.abs(z-preferred)>=best) continue;
            boolean taken=false;
            for (int i=0;i<active.size();i++) if(active.getCompound(i).getInt("Slot")==slot) taken=true;
            if(taken) continue;
            CompoundTag candidate = plan(source,target,crew,slot,z,false);
            if(candidate!=null) {
                best=Math.abs(z-preferred);
                chosen=candidate;
            }
        }
        if (chosen==null) return false;
        ListTag next=active.copy();
        next.add(chosen);
        publish(source,target,next);
        return true;
    }

    static boolean wave(WoodenShip source, WoodenShip target, List<Mob> attackers) {
        if (!source.transfer().isEmpty()) return false;
        List<Mob> ready = new ArrayList<>();
        for (Mob mob : attackers) if (mob.isAlive() && mob.getVehicle()==source && DamageControl.assignment(source,mob)==null) ready.add(mob);
        if (ready.isEmpty()) return false;
        // Melee first, captain last. Four must split 2+2 instead of abandoning the captain.
        int size = ready.size()==CAPACITY+1 ? 2 : Math.min(CAPACITY,ready.size());
        var party = new ArrayList<>(ready.subList(0,size));
        party.sort(Comparator.comparingDouble(m -> local(source,m.position()).z));
        int orientation = Mth.cos((target.getYRot()-source.getYRot())*Mth.DEG_TO_RAD)<0 ? -1 : 1;
        ListTag next = new ListTag();
        long launch = 0;
        for (int i=0; i<size; i++) {
            int slot = size==1 ? 0 : size==2 ? i*2-1 : i-1;
            var path = plan(source,target,party.get(i),slot,slot*1.65*orientation,size>1);
            if (path==null) continue;
            next.add(path);
            launch=Math.max(launch,path.getLong("Start"));
        }
        if (next.isEmpty()) return false;
        // Wait at the post, then run to the rail. All ropes swing at the same tick.
        for(int i=0;i<next.size();i++) next.getCompound(i).putLong("Start",launch);
        publish(source,target,next);
        return true;
    }

    private static void publish(WoodenShip source, WoodenShip target, ListTag next) {
        CompoundTag state = new CompoundTag();
        if (!next.isEmpty()) {
            state.putInt("Target",target.getId());
            state.putInt("Side",local(source,target.position()).x<0 ? -1 : 1);
            state.put("Lines",next);
        }
        source.transfer(state);
    }

    private static CompoundTag plan(WoodenShip source,WoodenShip target,Mob crew,int slot,double z,boolean formation) {
        if(crew.getVehicle()!=source || !crew.isAlive())return null;
        CompoundTag tag=new CompoundTag();
        tag.putUUID("Crew",crew.getUUID());
        tag.putInt("Slot",slot);
        Vec3 pos=local(source,crew.position());
        tag.putDouble("X",pos.x);
        tag.putDouble("Y",pos.y);
        tag.putDouble("Z",pos.z);
        tag.putDouble("DeckX",Math.copySign(target instanceof Brig ? 1.15 : .8,local(target,crew.position()).x));
        tag.putDouble("DeckZ",z);
        double rail = Math.copySign(Math.min(2.08,source.hull().halfWidth()*.73), local(source,target.position()).x);
        // Keep the helm and raised forecastle at their own height instead of running through the cabin.
        double railZ = formation && Math.abs(pos.z)<4 ? slot*1.65 : pos.z;
        double run = Math.hypot(pos.x-rail,pos.z-railZ);
        if (run > (formation ? .2 : 1.8)) {
            tag.putDouble("Rail", rail);
            tag.putDouble("RailZ", railZ);
            tag.putInt("Run", Mth.ceil(run / .20));
        }
        Vec3 line = point(source,target,tag,TICKS).subtract(crew.position());
        float direction = (float)Math.toDegrees(Math.atan2(-line.x, line.z));
        float angle = Math.abs(Mth.wrapDegrees(direction - (source instanceof Brig brig ? CrewPost.stationYaw(brig, crew) : crew.yBodyRot)));
        int prepare = Math.max(3, Mth.ceil(Math.max(0, angle - 30) / 8F));
        tag.putLong("Start", source.level().getGameTime() + prepare + tag.getInt("Run"));
        for(int i=-tag.getInt("Run");i<=TICKS;i++)if(!clear(crew,point(source,target,tag,i)))return null;
        return tag;
    }

    private static boolean clear(Mob crew,Vec3 at) {
        return !crew.level().getBlockCollisions(crew,crew.getBoundingBox().move(at.subtract(crew.position()))).iterator().hasNext();
    }

    private static Vec3 point(WoodenShip source,WoodenShip target,CompoundTag tag,long tick) {
        int run=tag.getInt("Run");
        double x=tag.getDouble("X"), launchZ=tag.getDouble("Z");
        if(run>0) {
            double progress=Mth.clamp(1.0+tick/(double)run,0,1);
            x=Mth.lerp(progress,x,tag.getDouble("Rail"));
            launchZ=Mth.lerp(progress,launchZ,tag.getDouble("RailZ"));
        }
        Vec3 start=source.position().add(new Vec3(x,tag.getDouble("Y"),launchZ)
            .yRot(-source.getYRot()*Mth.DEG_TO_RAD));
        double z=tag.getDouble("DeckZ");
        Vec3 end=target.position().add(new Vec3(tag.getDouble("DeckX"),(target instanceof Brig brig?brig.deckHeight(z):target instanceof Coaster co?co.floorHeight(z):DeckWalking.floorOffset(target))+.025,z)
            .yRot(-target.getYRot()*Mth.DEG_TO_RAD));
        double t=Mth.clamp(tick/(double)TICKS,0,1);
        // Push off, swing through the low point at speed, release above the
        // far rail. Both endpoints stay on their respective moving decks.
        double along = t - .055 * Math.sin(2 * Math.PI * t);
        double rise = 1 - Math.pow(2 * t - 1, 6);
        double sag = Math.min(.62, start.distanceTo(end) * .075);
        double height = rise * (1.36 - sag * Math.sin(Math.PI * t));
        return start.lerp(end, along).add(0, height, 0);
    }

    static float pose(WoodenShip source,Mob crew,float partial) {
        CompoundTag tag=line(source,crew);
        return tag==null ? 0 : Mth.sin(Mth.clamp(progress(source,tag,partial),0,1)*Mth.PI);
    }

    static float progress(WoodenShip source, CompoundTag path, float partial) {
        return (source.level().getGameTime()-path.getLong("Start")-1+partial)/TICKS;
    }

    static Vec3 position(WoodenShip source,Entity rider) {
        Vec3 order=DamageControl.position(source,rider);
        if(order!=null)return order;
        CompoundTag tag=line(source,rider);
        if(tag==null || !(source.level().getEntity(source.transfer().getInt("Target")) instanceof WoodenShip target))return null;
        return point(source,target,tag,source.level().getGameTime()-tag.getLong("Start"));
    }

    static void tick(WoodenShip source,ServerLevel sea) {
        ListTag active=lines(source);
        if(active.isEmpty())return;
        if (!(sea.getEntity(source.transfer().getInt("Target")) instanceof WoodenShip target)
                || !target.isAlive() || source.distanceToSqr(target)>=15*15 || Math.abs(source.getY()-target.getY())>=2.5) {
            source.transfer(new CompoundTag());
            return;
        }
        ListTag remaining=null;
        for(int i=active.size()-1;i>=0;i--) {
            CompoundTag tag=active.getCompound(i);
            if(sea.getEntity(tag.getUUID("Crew")) instanceof Mob crew && crew.isAlive() && crew.getVehicle()==source
                    && ((target instanceof Brig brig && brig.raider() && RaiderShips.isRaid(target) && crew!=source.getControllingPassenger())
                        || (source.battle!=null && source.battle.crossing(source,target,crew)))) {
                long age=sea.getGameTime()-tag.getLong("Start");
                Vec3 feet=point(source,target,tag,age);
                if(clear(crew,feet)) {
                    if(age<TICKS)continue;
                    land(source,target,crew,feet);
                }
            }
            // An interrupted jump must never cancel the other lines.
            if(remaining==null) remaining=active.copy();
            remaining.remove(i);
        }
        if(remaining!=null)publish(source,target,remaining);
    }

    private static void land(WoodenShip source,WoodenShip target,Mob crew,Vec3 feet) {
        boolean helm=crew==source.getControllingPassenger();
        crew.stopRiding();
        if(!DeckWalking.putOnDeck(target,crew,feet)) {
            if(!(helm && source.restorePilot(crew)) && !source.seatAnimal(crew))
                DeckWalking.putOnDeck(source,crew,source.position());
        } else if(source.battle!=null && source.battle.crossing(source,target,crew)) {
            source.battle.landed(crew);
        } else {
            com.yab1oko.yblkships.physics.DeckAnimals.of(target).joinBoarding(crew);
            var defender=target.getPassengers().stream()
                .filter(e->e instanceof AbstractIllager && e.isAlive() && !crew.isAlliedTo(e))
                .map(e->(AbstractIllager)e)
                .min(Comparator.comparingDouble(e->e.distanceToSqr(crew))).orElse(null);
            if(defender!=null)crew.setTarget(defender);
        }
    }
}
