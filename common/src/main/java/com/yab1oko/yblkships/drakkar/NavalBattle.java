package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.DeckAnimals;
import com.yab1oko.yblkships.physics.DeckWalking;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** One encounter shared by two hulls, with no global registry or persisted entity ids. */
final class NavalBattle {
    private final WoodenShip from, to;
    private final Mob lead, guard;
    private final List<Mob> attackers, defenders;
    private final long start;
    private long last=-1, nextAttack, nextReply;
    private final float course;
    private double pace;
    private int attacks, replies;
    private boolean boarding;

    private static Mob captain(WoodenShip s) {
        return eligible(s) && s.getControllingPassenger() instanceof Mob m && m.isAlive() ? m:null;
    }

    private static boolean eligible(WoodenShip s) {
        return s.isAlive() && !DamageControl.leaving(s) && (s instanceof Brig || s instanceof Coaster || s instanceof Drakkar)
                && HullEquipment.ready(s) && s.hardware().post().isEmpty()
                && !(s.getControllingPassenger() instanceof Player);
    }

    private static List<Mob> party(WoodenShip ship,Mob enemy) {
        List<Mob> group=new ArrayList<>();
        for(var e:ship.getPassengers())if(e instanceof Mob m && CrewDiplomacy.enemies(m,enemy))group.add(m);
        // Keep the captain at the wheel and ranged support in the rear until the last crossing.
        group.sort(Comparator.comparingInt(m->m==ship.getControllingPassenger()?2:
                m.getMainHandItem().getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem?1:0));
        return group;
    }

    private NavalBattle(WoodenShip a,WoodenShip b,long now) {
        from=a; to=b; lead=captain(a); guard=captain(b);
        attackers=party(a,guard); defenders=party(b,lead);
        start=now;nextAttack=nextReply=now+8;
        var line=b.position().subtract(a.position());
        float angle=(float)Math.toDegrees(Math.atan2(line.z,line.x));
        if(Math.abs(Mth.wrapDegrees(angle-a.getYRot()))>90)angle+=180;
        course=angle;
        a.battle=b.battle=this;
    }

    static boolean steer(WoodenShip s) {
        if(!(s.level() instanceof ServerLevel sea))return false;
        long now=sea.getGameTime();
        if(s.battle==null && s.tickCount%10==0 && captain(s)!=null && s.transfer().isEmpty()) {
            Mob pilot=captain(s);
            var rival=sea.getEntitiesOfClass(WoodenShip.class,s.getBoundingBox().inflate(42,5,42),
                v->v!=s && v.battle==null && v.transfer().isEmpty() && s.distanceToSqr(v)<=42*42
                    && Math.abs(v.getY()-s.getY())<3 && captain(v)!=null
                    && CrewDiplomacy.enemies(pilot,captain(v)) && CrewDiplomacy.enemies(captain(v),pilot)
                    && pilot.hasLineOfSight(captain(v))).stream().min(Comparator.comparingDouble(s::distanceToSqr)).orElse(null);
            if(rival!=null) {
                if(s instanceof Brig || !(rival instanceof Brig))new NavalBattle(s,rival,now);
                else new NavalBattle(rival,s,now);
            }
        }
        if(s.battle==null)return false;
        s.battle.advance(now);
        return s.battle!=null;
    }

    boolean crossing(WoodenShip s,WoodenShip t,Mob mob) {
        return boarding && from==s && to==t && attackers.contains(mob) && defenders.stream().anyMatch(d->CrewDiplomacy.enemies(mob,d));
    }

    boolean onDuty(Mob mob,WoodenShip ship) {
        return boarding && ((mob==guard && ship==to)||(mob==lead && ship==from)) && DeckAnimals.of(to).walking(mob);
    }

    private static double priority(Mob mate,Mob enemy) {
        double d=mate.distanceToSqr(enemy);
        if(mate.getTarget()==enemy && d<7)return d*.25;
        if(d<16)d*=.5+.5*enemy.getHealth()/enemy.getMaxHealth();
        if(enemy.getTarget() instanceof Mob friend && friend!=mate && friend.getHealth()<friend.getMaxHealth()*.5f)d*=.65;
        return d;
    }

    private boolean valid(Mob mob,WoodenShip home) {
        return mob.isAlive() && (mob.getVehicle()==home || boarding && DeckAnimals.of(to).walking(mob));
    }

    private void advance(long now) {
        if(last==now)return;
        last=now;
        if(!eligible(from) || !eligible(to) || now-start>1800 || from.distanceToSqr(to)>52*52
                || !boarding && (captain(from)!=lead || captain(to)!=guard)) { finish();return; }
        attackers.removeIf(m->!valid(m,from));
        defenders.removeIf(m->!valid(m,to));
        if(attackers.isEmpty() || defenders.isEmpty() || !CrewDiplomacy.enemies(attackers.get(0),defenders.get(0))
                || !CrewDiplomacy.enemies(defenders.get(0),attackers.get(0))) {finish();return;}
        if(boarding) {
            hold(from);hold(to);
            if(from.transfer().isEmpty()) Boarding.wave(from,to,attackers);
            if(attackers.stream().anyMatch(m->DeckAnimals.of(to).walking(m))) {
                for(Mob m:defenders)if(m.getVehicle()==to && DamageControl.assignment(to,m)==null && (m!=guard || defenders.size()==1)) {
                    Vec3 near=to.position().add(0,1.5,0);
                    m.stopRiding();
                    if(!DeckWalking.putOnDeck(to,m,near)) CaptainApi.restoreSeat(m,to,m==guard);
                }
                engage(attackers,defenders);
                engage(defenders,attackers);
            }
            return;
        }
        double separation=from.distanceTo(to);
        // A missing gunner or a blocked broadside on one hull must not spend
        // the other crew's firing window. Each crew has its own reload clock.
        if(separation>9) {
            if(attacks<2 && now>=nextAttack) {
                if(fire(from,to,attackers)) { attacks++;nextAttack=now+122; }
                else nextAttack=now+10;
            }
            if(replies<2 && now>=nextReply) {
                if(fire(to,from,defenders)) { replies++;nextReply=now+122; }
                else nextReply=now+10;
            }
        }
        boolean approach=now-start>160 || attacks+replies==0 && now-start>45 || separation<13;
        Vec3 local=to.position().subtract(from.position()).yRot(course*Mth.DEG_TO_RAD);
        double width=from.hull().halfWidth()+to.hull().halfWidth()+2.3;
        double gap=Math.abs(local.x)-width;
        if(approach && gap<1.6 && Math.abs(local.z)<4 && separation<11) {
            // Coast to a stop before opening the crossing instead of dropping anchor at full speed.
            pace=Math.max(0,pace-.016);
            if(pace>.01) {
                sail(from,course,pace);
                sail(to,course,pace);
            } else {
                boarding=true;
                hold(from);hold(to);
            }
            return;
        }
        double close=approach?Math.min(1,Math.max(0,gap/8)):0;
        pace=Mth.approach((float)pace,approach?.235f:.095f,.005f);
        float bend=(float)(Math.signum(local.x)*close*27);
        sail(from,course-bend,pace+Mth.clamp(local.z*.023,-.1,.1));
        sail(to,course+bend,pace-Mth.clamp(local.z*.023,-.1,.1));
    }

    private void engage(List<Mob> team,List<Mob> enemies) {
        var deck=DeckAnimals.of(to);
        for(var mate:team) {
            if(!deck.walking(mate))continue;
            var target=enemies.stream().filter(m->deck.walking(m) && CrewDiplomacy.enemies(mate,m))
                .min(Comparator.comparingDouble(m->priority(mate,m))).orElse(null);
            if(target!=null && target!=mate.getTarget())mate.setTarget(target);
            deck.pursue(mate,target);
        }
    }

    void landed(Mob mob) {
        mob.getNavigation().stop();
        engage(attackers,defenders);
    }

    private static boolean fire(WoodenShip s,WoodenShip other,List<Mob> crew) {
        for(Mob m:crew)if(m.getVehicle()==s && DamageControl.assignment(s,m)==null && s.hardware().volley(other,m))return true;
        return false;
    }

    private static void hold(WoodenShip ship) {
        ship.setCaptainRig(false,true);
        ship.setDeltaMovement(0,ship.getDeltaMovement().y,0);
    }

    private static void sail(WoodenShip ship,float target,double speed) {
        ship.setCaptainRig(true,false);
        float error=Mth.wrapDegrees(target-ship.getYRot());
        speed=Math.max(.015,speed);
        float turn=(float)(Math.min(speed,.03+ship.getDeltaMovement().horizontalDistance())*57.296/17);
        ship.setYRot(ship.getYRot()+Mth.clamp(error,-turn,turn));
        Vec3 step=new Vec3(0,ship.getDeltaMovement().y,speed).yRot(-ship.getYRot()*Mth.DEG_TO_RAD);
        ship.setDeltaMovement(step);
    }

    private void finish() {
        from.battle=to.battle=null;
        if(!from.transfer().isEmpty())from.transfer(new net.minecraft.nbt.CompoundTag());
        from.captainHelm().resume();
        to.captainHelm().resume();
        if(!to.isAlive())return;
        var deck=DeckAnimals.of(to);
        for(var m:defenders)if(m.isAlive() && deck.walking(m)) {
            deck.pursue(m,null);
            deck.remount(m,()->m==guard?to.restorePilot(m):to.seatAnimal(m));
        }
        for(var m:attackers)deck.pursue(m,null);
    }
}
