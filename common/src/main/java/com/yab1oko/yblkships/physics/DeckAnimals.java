package com.yab1oko.yblkships.physics;

import com.yab1oko.yblkships.drakkar.*;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-side walking contacts. A mob may tick either before or after its vessel. */
public final class DeckAnimals {
    private static final String KEY="WalkingAnimals";
    private final Map<UUID,Contact> contacts=new HashMap<>();

    private static final class Contact {
        Vec3 local,world;
        float heading;
        int missing;

        Contact(Vec3 local,Vec3 world,float heading) {
            this.local=local;
            this.world=world;
            this.heading=heading;
        }
    }

    public static DeckAnimals of(Entity ship) {
        if (ship instanceof Brig b) return b.deck.animals;
        if (ship instanceof Coaster c) return c.deck.animals;
        if (ship instanceof Drakkar d) return d.deck.animals;
        if (ship instanceof FishingLaunch l) return l.deck.animals;
        return ((YblkRowboat)ship).deck.animals;
    }

    public boolean walking(Entity e) {
        return e instanceof Mob mob && !mob.isLeashed() && contacts.containsKey(e.getUUID());
    }

    void track(Entity ship,Mob mob) {
        Vec3 local=mob.position().subtract(ship.position()).yRot(ship.getYRot()*Mth.DEG_TO_RAD);
        contacts.put(mob.getUUID(),new Contact(local,mob.position(),ship.getYRot()));
    }

    public void save(CompoundTag tag) {
        if (contacts.isEmpty()) return;
        ListTag list=new ListTag();
        contacts.forEach((id,c)->{
            CompoundTag t=new CompoundTag();
            t.putUUID("Mob",id);
            t.putDouble("X",c.local.x);
            t.putDouble("Y",c.local.y);
            t.putDouble("Z",c.local.z);
            t.putDouble("WorldX",c.world.x);
            t.putDouble("WorldY",c.world.y);
            t.putDouble("WorldZ",c.world.z);
            t.putFloat("Yaw",c.heading);
            list.add(t);
        });
        tag.put(KEY,list);
    }

    public void load(CompoundTag tag) {
        contacts.clear();
        ListTag list=tag.getList(KEY,Tag.TAG_COMPOUND);
        for (int i=0;i<list.size();i++) {
            var t=list.getCompound(i);
            if (!t.hasUUID("Mob")) continue;
            contacts.put(t.getUUID("Mob"),new Contact(
                new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z")),
                new Vec3(t.getDouble("WorldX"),t.getDouble("WorldY"),t.getDouble("WorldZ")),t.getFloat("Yaw")));
        }
    }

    void advance(Entity ship, DeckWalking.Sync sync) {
        ServerLevel level=(ServerLevel)ship.level();
        var hull=((HullCollision.Vessel)ship).hull();
        // Keep the saved contact during chunk loading, including across chunk boundaries.
        var it=contacts.entrySet().iterator();
        while (it.hasNext()) {
            var entry=it.next();
            Contact c=entry.getValue();
            Entity e=level.getEntity(entry.getKey());
            if (e==null) {
                if (++c.missing>100) it.remove();
                continue;
            }
            if (!(e instanceof Mob mob) || !canWalk(mob) || !carry(ship,hull,mob,c)) {
                sync.send(e,ship,null,0);
                it.remove();
            } else if (ship.tickCount % 3 == 0) sync.send(mob,ship,c.local,0);
        }
        double radius=Math.hypot(hull.halfLength(),hull.halfWidth())+.6;
        var bounds=new AABB(ship.position(),ship.position().add(0,5.25,0)).inflate(radius,.45,radius);
        for (Mob mob:level.getEntitiesOfClass(Mob.class,bounds,DeckAnimals::canWalk)) {
            if (contacts.containsKey(mob.getUUID()) || mob.getDeltaMovement().y>.08) continue;
            Vec3 p=mob.position().subtract(ship.position()).yRot(ship.getYRot()*Mth.DEG_TO_RAD);
            double floor=DeckWalking.animalFloor(ship,p);
            double dy=p.y-floor;
            if (!Double.isFinite(floor) || dy>.24 || dy<-.55 || dy<-.16 && mob.yo<ship.getY()+floor-.16) continue;
            track(ship,mob);
            if (!carry(ship,hull,mob,contacts.get(mob.getUUID()))) contacts.remove(mob.getUUID());
        }
    }

    private static boolean canWalk(Mob mob) {
        return mob.isAlive() && !mob.isPassenger() && !mob.isNoGravity() && !mob.isLeashed();
    }

    private static boolean carry(Entity ship,HullCollision.Hull hull,Mob mob,Contact c) {
        // Only the mob's own step happened since the last contact. Never infer hull
        // motion from xo/yRotO: vanilla can already have reset them on this tick.
        Vec3 delta=mob.position().subtract(c.world);
        if (delta.lengthSqr()>4 || mob.distanceToSqr(ship)>Math.pow(hull.halfLength()+6,2)) return false;
        Vec3 p=c.local.add(delta.yRot(c.heading*Mth.DEG_TO_RAD));
        double margin=Math.min(.65,mob.getBbWidth()*.48);
        double length=hull.halfLength()*.82, width=hull.halfWidth()*.82;
        double z,x;
        if (ship instanceof Brig) {
            z=Mth.clamp(p.z,-9.1+margin,9.3-margin);
            width=3.1-Math.max(0,z-3.5)*.49-Math.max(0,-z-5)*.23;
        } else if (ship instanceof Coaster) {
            z=Mth.clamp(p.z,-5.42+margin,6.05-margin);
            width=z>2.7?Math.max(.18,2.1-(z-2.7)*.51):2.12;
        } else z=Mth.clamp(p.z,-length+margin,length-margin);
        double limit=Math.max(.02,width-margin);
        x=Mth.clamp(p.x,-limit,limit);
        Vec3 next=new Vec3(x,c.local.y,z);
        double floor=DeckWalking.animalFloor(ship,next);
        if (!Double.isFinite(floor)) return false;
        if (Math.abs(floor-DeckWalking.animalFloor(ship,c.local))>.6) {
            next=c.local;
            floor=DeckWalking.animalFloor(ship,next);
        }
        double lift=p.y-floor;
        if (lift>2.4 || lift< -1.6) return false;
        boolean grounded=lift<=.1 && mob.getDeltaMovement().y<=.08;
        next=new Vec3(next.x,grounded?floor:Math.max(floor,p.y),next.z);
        Vec3 feet=ship.position().add(next.yRot(-ship.getYRot()*Mth.DEG_TO_RAD));
        var box=mob.getBoundingBox().move(feet.subtract(mob.position()));
        if (ship.level().getBlockCollisions(mob,box).iterator().hasNext()) return false;
        mob.setPos(feet);
        if (grounded) {
            // Do not perpetuate a shove or an AI path into the gunwale.
            boolean edge = Math.abs(x-p.x) + Math.abs(z-p.z) > .001;
            if (edge) mob.getNavigation().stop();
            double drag = edge ? 0 : 1;
            mob.setDeltaMovement(mob.getDeltaMovement().multiply(drag,0,drag));
            mob.setOnGround(true);
            mob.fallDistance=0;
        }
        c.local=next;
        c.world=feet;
        c.heading=ship.getYRot();
        c.missing=0;
        return true;
    }
}
