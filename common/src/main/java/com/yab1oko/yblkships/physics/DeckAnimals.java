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
        boolean boarding;
        Mob pursue;
        Vec3 returnTo;
        DeckRoute route;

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

    public boolean remount(Mob mob, java.util.function.BooleanSupplier move) {
        Contact c=contacts.remove(mob.getUUID());
        if(move.getAsBoolean())return true;
        if(c!=null)contacts.put(mob.getUUID(),c);
        return false;
    }

    public void pursue(Mob mob,Mob target) {
        Contact c=contacts.get(mob.getUUID());
        if(c!=null)c.pursue=target;
    }

    /** Transfer a walking passenger to an explicit seat. */
    public boolean board(Mob mob, HullEquipment seats) {
        Contact contact = contacts.remove(mob.getUUID());
        boolean seated = seats.seatAnimal(mob);
        if (!seated && contact != null) contacts.put(mob.getUUID(),contact);
        return seated;
    }

    void track(Entity ship,Mob mob) {
        Vec3 local=mob.position().subtract(ship.position()).yRot(ship.getYRot()*Mth.DEG_TO_RAD);
        contacts.put(mob.getUUID(),new Contact(local,mob.position(),ship.getYRot()));
    }

    /** Membership belongs to a walking contact, so a dismount ends the order. */
    public void joinBoarding(Mob mob) {
        Contact c=contacts.get(mob.getUUID());
        if(c!=null)c.boarding=true;
    }

    private void boarding(ServerLevel level, Brig ship) {
        var attackers=new java.util.ArrayList<Mob>();
        var defenders=new java.util.ArrayList<Mob>();
        contacts.forEach((id,c)->{
            if(c.pursue!=null && (!c.pursue.isAlive() || c.pursue.isRemoved())) c.pursue=null;
            if(c.boarding && level.getEntity(id) instanceof Mob m && canWalk(m))
                (m instanceof net.minecraft.world.entity.monster.AbstractIllager ? defenders : attackers).add(m);
        });
        if(attackers.isEmpty()) {
            CrewPost.focus(ship, new CompoundTag());
            // Repelled parties must not leave the patrol permanently without a pilot.
            for(Mob defender:defenders) {
                Contact station=contacts.get(defender.getUUID());
                station.pursue=null;
                station.returnTo=null;
                var target=defender.getTarget();
                if(target!=null && target.isAlive() && target.getVehicle()!=ship
                        && target.distanceToSqr(ship)<100 && target.getVehicle()==null)continue;
                // Walk back to the foot of the quarterdeck or to the bow
                // before reserving a station again. Never warp across the hold.
                Vec3 post = defender.getTags().contains(com.yab1oko.yblkships.commands.RaiderShips.CAPTAIN)
                        ? new Vec3(0, Brig.ROOF_HEIGHT, -7.5)
                        : defender.getTags().contains(com.yab1oko.yblkships.commands.RaiderShips.OFFICER)
                                ? Brig.BERTH : new Vec3(0, ship.deckHeight(2.5), 2.5);
                if (station.local.distanceToSqr(post) > .25*.25) {
                    station.returnTo=post;
                    defender.getNavigation().stop();
                    continue;
                }
                Contact previous=contacts.remove(defender.getUUID());
                if(!ship.boardMob(defender))contacts.put(defender.getUUID(),previous);
                else defender.getNavigation().stop();
            }
            return;
        }
        for (Mob guard : defenders) contacts.get(guard.getUUID()).returnTo = null;
        for(Entity e:java.util.List.copyOf(ship.getPassengers())) {
            if(!(e instanceof net.minecraft.world.entity.monster.AbstractIllager guard) || !guard.isAlive())continue;
            // Leave sailors at their stations. The guards meet the boarding party.
            if(guard instanceof net.minecraft.world.entity.monster.Vindicator
                    || guard.getTags().contains(com.yab1oko.yblkships.commands.RaiderShips.CAPTAIN)) {
                Vec3 local=guard.position().subtract(ship.position()).yRot(ship.getYRot()*Mth.DEG_TO_RAD);
                Vec3 step=new Vec3(local.x,ship.deckHeight(local.z),Math.max(-5.65,local.z));
                Vec3 feet=ship.position().add(step.yRot(-ship.getYRot()*Mth.DEG_TO_RAD));
                guard.stopRiding();
                if(DeckWalking.putOnDeck(ship,guard,feet))joinBoarding(guard);
                else guard.startRiding(ship,true);
            }
            defenders.add(guard);
        }
        CompoundTag focus = new CompoundTag();
        for(Mob mate:attackers)engage(mate,defenders,focus);
        for(Mob guard:defenders)engage(guard,attackers,focus);
        CrewPost.focus(ship, focus);
    }

    private void engage(Mob mob,java.util.List<Mob> opponents, CompoundTag targets) {
        if(mob.isNoAi())return;
        Contact c=contacts.get(mob.getUUID());
        Mob focus=c==null?null:c.pursue;
        Mob enemy=null;
        double best=Double.MAX_VALUE;
        for(Mob target:opponents) {
            if(mob.isAlliedTo(target) || !mob.canAttack(target))continue;
            double distance=mob.distanceToSqr(target);
            // Keep a reachable opponent through the swing. With several mobs
            // shoulder to shoulder the nearest one can change every tick.
            if (target == focus && distance < 2.8 * 2.8) {
                enemy = target;
                break;
            }
            if (!(mob instanceof net.minecraft.world.entity.monster.AbstractIllager)) {
                // Assist the first boarder in trouble, and finish a wounded opponent in reach.
                if (target.getTarget() instanceof Mob mate && mate!=mob && contacts.containsKey(mate.getUUID())
                        && mate.getHealth()<mate.getMaxHealth()*.55F) distance*=.62;
                if (distance<16)distance*=.54+.46*target.getHealth()/target.getMaxHealth();
            }
            if (target == focus || mob.getTarget() == target) distance *= .65;
            if(distance<best){best=distance;enemy=target;}
        }
        if (enemy != null && mob.getTarget() != enemy) mob.setTarget(enemy);
        if (c != null) c.pursue = mob.getTarget() == enemy ? enemy : null;
        if (enemy != null && mob.getTarget() == enemy) targets.putInt(Integer.toString(mob.getId()), enemy.getId());
    }

    public void save(CompoundTag tag) {
        if (contacts.isEmpty()) return;
        ListTag list=new ListTag();
        contacts.forEach((id,c)->{
            CompoundTag t=new CompoundTag();
            t.putUUID("Mob",id);
            if(c.boarding)t.putBoolean("Boarding",true);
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
            contacts.get(t.getUUID("Mob")).boarding=t.getBoolean("Boarding");
        }
    }

    void advance(Entity ship, DeckWalking.Sync sync) {
        ServerLevel level=(ServerLevel)ship.level();
        var hull=((HullCollision.Vessel)ship).hull();
        // Keep the saved contact during chunk loading, including across chunk boundaries.
        if (ship instanceof WoodenShip sinking && DamageControl.leaving(sinking)) {
            var crew=contacts.keySet().iterator();
            while(crew.hasNext()) {
                if(level.getEntity(crew.next()) instanceof Mob m && DamageControl.releaseWalker(sinking,m)) {
                    sync.send(m,ship,null,0);
                    crew.remove();
                }
            }
        } else if (ship instanceof Brig brig && brig.raider() && !contacts.isEmpty())boarding(level,brig);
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

    private boolean carry(Entity ship,HullCollision.Hull hull,Mob mob,Contact c) {
        // Only the mob's own step happened since the last contact. Never infer hull
        // motion from xo/yRotO: vanilla can already have reset them on this tick.
        Vec3 delta=mob.position().subtract(c.world);
        if (delta.lengthSqr()>4 || mob.distanceToSqr(ship)>Math.pow(hull.halfLength()+6,2)) return false;
        CabinWalls walls=CabinWalls.forShip(ship);
        boolean open=ship instanceof Brig b && b.doorOpen() || ship instanceof Coaster co && co.doorOpen();
        Vec3 move=delta.yRot(c.heading*Mth.DEG_TO_RAD);
        boolean climbing=false;
        if (!mob.isNoAi() && delta.y<=.1 && delta.horizontalDistanceSqr()<.09) {
            Vec3 goal=c.returnTo;
            var target=c.pursue!=null ? c.pursue : mob.getTarget();
            boolean returning=goal!=null;
            if (!returning && target!=null && target.isAlive()
                    && (c.pursue!=null || !(mob instanceof net.minecraft.world.entity.monster.RangedAttackMob))) {
                Contact other=contacts.get(target.getUUID());
                if (other!=null) goal=other.local;
                else if (target instanceof net.minecraft.server.level.ServerPlayer player && DeckWalking.attached(player,ship))
                    goal=target.position().subtract(ship.position()).yRot(ship.getYRot()*Mth.DEG_TO_RAD);
            }
            if (goal!=null) {
                // Reach the outside of the quarterdeck before climbing vertically past the roof.
                if (returning && goal.y==Brig.ROOF_HEIGHT && c.local.y<Brig.ROOF_HEIGHT) {
                    goal=new Vec3(0,((Brig)ship).deckHeight(-5.65),-5.65);
                    climbing=goal.subtract(c.local).horizontalDistanceSqr()<.025;
                }
                if (c.route==null) c.route=new DeckRoute();
                double speed=returning?.13:Math.min(.14,mob.getAttributeValue(
                    net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)*.48);
                Vec3 step;
                if (climbing) step=Vec3.ZERO;
                else if (returning && goal.y==Brig.ROOF_HEIGHT && c.local.z > -6.1)
                    step=goal.subtract(c.local).normalize().scale(speed);
                else step=c.route.step(ship,mob,walls,open,c.local,goal,speed,returning?0:1.05);
                move=new Vec3(step.x,move.y,step.z);
            } else c.route=null;
        }
        Vec3 p=c.local.add(move);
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
        Vec3 requested=new Vec3(x-c.local.x,move.y,z-c.local.z);
        Vec3 allowed=walls==null ? requested : walls.walk(c.local,mob,requested,open);
        boolean blocked=allowed.subtract(requested).horizontalDistanceSqr()>1e-12;
        Vec3 next=c.local.add(allowed);
        double floor=DeckWalking.animalFloor(ship,next);
        if (!Double.isFinite(floor)) return false;
        boolean atHelm=c.returnTo!=null && c.returnTo.y==Brig.ROOF_HEIGHT && c.local.y>=Brig.ROOF_HEIGHT;
        if (!atHelm && Math.abs(floor-DeckWalking.animalFloor(ship,c.local))>.6
                || walls!=null && floor>next.y && walls.rise(next,mob,floor-next.y,open)<floor-next.y-1e-7) {
            next=c.local;
            floor=DeckWalking.animalFloor(ship,next);
            if (!Double.isFinite(floor)) return false;
            blocked=true;
        }
        if (climbing || atHelm && next.z > -6.1) {
            floor=Math.min(Brig.ROOF_HEIGHT,c.local.y+.14);
        }
        double lift=next.y-floor;
        if (lift>2.4 || lift< -1.6) return false;
        boolean grounded=lift<=.1 && mob.getDeltaMovement().y<=.08;
        next=new Vec3(next.x,grounded?floor:Math.max(floor,next.y),next.z);
        Vec3 feet=ship.position().add(next.yRot(-ship.getYRot()*Mth.DEG_TO_RAD));
        var box=mob.getBoundingBox().move(feet.subtract(mob.position()));
        if (ship.level().getBlockCollisions(mob,box).iterator().hasNext()) return false;
        mob.setPos(feet);
        if (allowed.y < requested.y) mob.setDeltaMovement(mob.getDeltaMovement().multiply(1,0,1));
        if (grounded) {
            // Do not perpetuate a shove or an AI path into the gunwale.
            boolean edge = blocked || Math.abs(x-p.x) + Math.abs(z-p.z) > .001;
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
