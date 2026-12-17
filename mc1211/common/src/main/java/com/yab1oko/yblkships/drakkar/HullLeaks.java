package com.yab1oko.yblkships.drakkar;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/** Bounded, hull-local scars. Water is simulated on the vessel and never placed in the world. */
public final class HullLeaks {
    public static final int LIMIT=6;
    private static final String[] KEYS={"A","B","C","D","E","F"};
    public static CompoundTag scar(WoodenShip s,int i) {
        return s.hullScars().contains(KEYS[i],10) ? s.hullScars().getCompound(KEYS[i]) : null;
    }
    public static int open(WoodenShip s) {
        int count=0;
        for(int i=0;i<LIMIT;i++) {
            var hole=scar(s,i);
            if(hole!=null && !hole.getBoolean("Patch"))count++;
        }
        return count+TimberCuts.of(s).size();
    }

    public static final int MAX_SIZE = 3;

    // Legacy marks only stored Patch. Each fitted board seals one course.
    public static int size(CompoundTag hole) {
        return Mth.clamp(hole.getInt("Size"), 1, MAX_SIZE);
    }

    public static int needed(CompoundTag hole) {
        if (hole == null || hole.getBoolean("Patch")) return 0;
        return Mth.clamp(size(hole) - hole.getInt("Boards"), 1, size(hole));
    }

    public static int boardsNeeded(WoodenShip ship) {
        return wetBoards(ship)+TimberCuts.of(ship).size();
    }

    private static int wetBoards(WoodenShip ship) {
        int total = 0;
        for (int i=0; i<LIMIT; i++) total += needed(scar(ship,i));
        return total;
    }

    /** Percentage points per second while afloat. */
    public static int inflow(WoodenShip ship) {
        return 2 * wetBoards(ship);
    }

    private static Vec3 local(WoodenShip s,Vec3 v) {
        return v.subtract(s.position()).yRot(s.getYRot()*Mth.DEG_TO_RAD);
    }
    static void strike(WoodenShip s,Vec3 impact) {
        strike(s,impact,Vec3.ZERO);
    }

    static void strike(WoodenShip s,Vec3 impact,Vec3 normal) {
        Vec3 at=local(s,impact);
        if(TimberCuts.strike(s,at,normal.yRot(s.getYRot()*Mth.DEG_TO_RAD)))return;
        if(!(s instanceof Brig || s instanceof Coaster || s instanceof Drakkar))return;
        int side=at.x<0?-1:1;
        double z=Mth.clamp(at.z,-s.hull().halfLength()*.72,s.hull().halfLength()*.72);
        int index=-1, free=-1, patched=-1;
        double nearest=1.1;
        for(int i=0;i<LIMIT;i++) {
            var mark=scar(s,i);
            if(mark==null) {
                if(free<0)free=i;
                continue;
            }
            if(patched<0 && mark.getBoolean("Patch"))patched=i;
            if(mark.getInt("Side")!=side)continue;
            double distance=Math.abs(z-mark.getFloat("Z"));
            if(distance<nearest) {
                nearest=distance;
                index=i;
            }
        }
        // Keep the original centre. A series of grazing hits must not drag
        // one hole along the entire waterline.
        var previous=index<0?null:scar(s,index);
        if(index<0)index=free>=0?free:patched;
        if(index<0)return;
        CompoundTag hole=new CompoundTag();
        hole.putInt("Side",side);
        hole.putFloat("Z",previous==null?Math.round((float)z*16)/16f:previous.getFloat("Z"));
        // A direct hit shears off unfinished work. A sealed patch starts over.
        int size=needed(previous)==0 ? 1 : Math.min(MAX_SIZE,size(previous)+1);
        hole.putInt("Size",size);
        hole.putFloat("Y",s instanceof Coaster?1.32f:s instanceof Drakkar?.67f:1.04f);
        var next=s.hullScars().copy();
        next.remove("Dry");
        next.put(KEYS[index],hole);
        s.hullScars(next);
    }
    public static float markY(WoodenShip ship,CompoundTag hole) {
        return (Math.round(hole.getFloat("Y")*16)+(ship instanceof Brig ? 2 : 0))/16F;
    }

    public static int water(WoodenShip s) { return s.hullScars().getInt("Water"); }

    // Count only simulated, dry seconds. Persist the counter with the scars so
    // unloading a chunk neither completes a repair nor starts it over.
    static final int CURE_START = 10, CURE_END = 30;

    public static boolean weathered(WoodenShip ship) {
        return ship.hullScars().getInt("Dry") >= CURE_START;
    }

    static void interruptRepair(WoodenShip ship) {
        if (!ship.hullScars().contains("Dry")) return;
        var data = ship.hullScars().copy();
        data.remove("Dry");
        ship.hullScars(data);
    }

    private static void mend(WoodenShip ship) {
        if (!TimberCuts.of(ship).isEmpty()) return;
        boolean patched = ship.hullScars().getBoolean("Mended");
        for (int i = 0; i < LIMIT; i++) {
            var hole = scar(ship, i);
            if (hole == null) continue;
            if (!hole.getBoolean("Patch")) return;
            patched = true;
        }
        if (!patched) {
            ship.hullScars(new CompoundTag());
            return;
        }
        int dry = Mth.clamp(ship.hullScars().getInt("Dry"), 0, CURE_END - 1) + 1;
        if (dry > CURE_START) {
            float damage = ship.damageFraction() - 1F / (CURE_END - CURE_START);
            // Do not consume another manual repair plank for a rounding remainder.
            ship.restoreHullDamage(dry == CURE_END || damage < 1e-6F ? 0 : ship.maxHull() * damage);
        }
        if (dry == CURE_END) {
            ship.hullScars(new CompoundTag());
        } else {
            var data = ship.hullScars().copy();
            data.putInt("Dry", dry);
            ship.hullScars(data);
        }
    }

    public static final int SINK_SECONDS=16;

    public static int foundering(WoodenShip ship) {
        return Mth.clamp(ship.hullScars().getInt("Sink"),0,SINK_SECONDS);
    }

    // Called after the helm and vanilla buoyancy. Entity.move still resolves
    // solid blocks, so a flooded ship can run aground but never cross a seabed.
    static Vec3 motion(WoodenShip ship, Vec3 requested) {
        int stage=foundering(ship);
        if (stage==0) return requested;
        double down=.008+.005*(stage-1);
        Vec3 delta=new Vec3(requested.x*.65,-down,requested.z*.65);
        ship.setDeltaMovement(delta);
        return delta;
    }

    static void tick(WoodenShip s) {
        boolean wet=s.level().getFluidState(s.blockPosition()).is(FluidTags.WATER)
                || s.level().getFluidState(s.blockPosition().below()).is(FluidTags.WATER);
        int water=water(s);
        if(!s.level().isClientSide) {
            if(s.tickCount%20==0) {
                int flow=inflow(s);
                int next=Mth.clamp(water+(wet && flow>0?flow:-8),0,100);
                int prior=foundering(s);
                int sink=wet && flow>0 && next==100 ? prior+1 : 0;
                if(sink>SINK_SECONDS) {
                    // The regular destruction path salvages cargo, creates a
                    // single debris field and respects doEntityDrops.
                    s.hurt(s.damageSources().drown(),s.maxHull());
                    return;
                }
                if(next!=water || sink!=prior) {
                    var data=s.hullScars().copy();
                    data.putInt("Water",next);
                    if(sink>0)data.putInt("Sink",sink);
                    else data.remove("Sink");
                    s.hullScars(data);
                }
                if (flow == 0 && water == 0) mend(s);
                if(sink>0) {
                    if(s.level() instanceof net.minecraft.server.level.ServerLevel sea) {
                        sea.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP,s.getX(),s.getY()+.8,s.getZ(),
                                16,.85,.23,1.8,.025);
                    }
                    if(sink==1) s.playSound(SoundEvents.WOOD_BREAK,1.6F,.62F);
                    for(var rider:s.getPassengers())if(rider instanceof Player p)
                        p.displayClientMessage(Component.translatable("ship.yblk_ships.sinking",SINK_SECONDS+1-sink),true);
                    if(sink>=5) for(var rider:java.util.List.copyOf(s.getPassengers())) {
                        if(!CrewPost.standing(rider) || sink>=12)rider.stopRiding();
                    }
                } else if(wet && flow>0 && s.tickCount%60==0 && s.getControllingPassenger() instanceof Player p)
                    p.displayClientMessage(Component.translatable("ship.yblk_ships.leaks",open(s),next,flow,boardsNeeded(s)),true);
            }
            if(s.level() instanceof net.minecraft.server.level.ServerLevel sea)
                DamageControl.tick(s,sea);
            if(water>0 && wet) {
                double drag=1-water*.00065;
                s.setDeltaMovement(s.getDeltaMovement().multiply(drag,1,drag).add(0,-water*.00004,0));
            }
        } else if(wet && s.tickCount%3==0) {
            for(int i=0;i<LIMIT;i++) {
                var h=scar(s,i);
                if(h==null || h.getBoolean("Patch"))continue;
                int side=h.getInt("Side");
                int jets=needed(h);
                float angle=-s.getYRot()*Mth.DEG_TO_RAD;
                var spray=new Vec3(-side*(.08+.02*jets),.09,0).yRot(angle);
                for(int j=0;j<jets;j++) {
                    double dz=(j-(jets-1)*.5)*.32;
                    var offset=new Vec3(side*s.hull().halfWidth(),h.getFloat("Y"),h.getFloat("Z")+dz);
                    Vec3 pos=s.position().add(offset.yRot(angle));
                    s.level().addParticle(ParticleTypes.SPLASH,pos.x,pos.y,pos.z,spray.x,spray.y,spray.z);
                    s.level().addParticle(ParticleTypes.FALLING_WATER,pos.x,pos.y+.13,pos.z,0,0,0);
                }
            }
        }
    }

    private record Selection(int wet,int dry,Vec3 point) {}

    // Ordinary planks retain the nearest-hole shortcut. The hammer only
    // patches the opening under the tool, leaving distant leaks alone.
    private static Selection at(WoodenShip s,Vec3 point) {
        var cuts=TimberCuts.of(s);
        for(int i=0;i<cuts.size();i++) {
            var cut=cuts.get(i);
            for(var box:cut.boxes())if(box.inflate(.08).contains(point))
                return new Selection(-1,i,cut.centre());
        }
        double best=Double.MAX_VALUE;
        Selection result=null;
        for(int i=0;i<LIMIT;i++) {
            var hole=scar(s,i);
            if(needed(hole)==0)continue;
            var centre=new Vec3(hole.getInt("Side")*s.hull().halfWidth(),hole.getFloat("Y"),hole.getFloat("Z"));
            double dz=Math.abs(point.z-centre.z);
            double radius=.60+.18*(size(hole)-1);
            // On a tapered hull the real side sits inboard of the beam.
            if(point.x*hole.getInt("Side")<s.hull().halfWidth()*.48 || dz>radius
                    || Math.abs(point.y-centre.y)>radius+.18)continue;
            double distance=point.distanceToSqr(centre);
            if(distance<best) { best=distance;result=new Selection(i,-1,centre); }
        }
        return result;
    }

    static Vec3 openingAt(WoodenShip s,Vec3 point) {
        var target=at(s,point);
        return target==null?null:target.point();
    }

    static void patchAt(WoodenShip s,Player p,Vec3 point) {
        var target=at(s,point);
        if(target==null)return;
        s.restoreHullDamage(Math.max(0,s.maxHull()*s.damageFraction()-8));
        patch(s,p,InteractionHand.OFF_HAND,target,false);
    }


    private static Selection select(WoodenShip s,Player p) {
        Vec3 near=local(s,p.getEyePosition());
        int index=-1;
        double best=Double.MAX_VALUE;
        for(int i=0;i<LIMIT;i++) {
            var hole=scar(s,i);
            if(hole==null || hole.getBoolean("Patch"))continue;
            double distance=near.distanceToSqr(hole.getInt("Side")*s.hull().halfWidth(),hole.getFloat("Y"),hole.getFloat("Z"));
            if(distance<best) { best=distance;index=i; }
        }
        int dry=-1;
        var cuts=TimberCuts.of(s);
        for(int i=0;i<cuts.size();i++) {
            double distance=near.distanceToSqr(cuts.get(i).centre());
            if(distance<best) {best=distance;dry=i;}
        }
        Vec3 point=null;
        if(dry>=0)point=cuts.get(dry).centre();
        else if(index>=0) {
            var h=scar(s,index);
            point=new Vec3(h.getInt("Side")*s.hull().halfWidth(),h.getFloat("Y"),h.getFloat("Z"));
        }
        return new Selection(index,dry,point);
    }

    static void patch(WoodenShip s,Player p,InteractionHand hand) {
        patch(s,p,hand,select(s,p),true);
    }

    private static void patch(WoodenShip s,Player p,InteractionHand hand,Selection target,boolean swing) {
        int index=target.wet(),dry=target.dry();
        if(dry>=0) {
            TimberCuts.repair(s,dry);
            if(!p.getAbilities().instabuild)p.getItemInHand(hand).shrink(1);
            if(swing)p.swing(hand,true);
            if(swing)s.playSound(SoundEvents.WOOD_PLACE,1,.85f);
            p.displayClientMessage(Component.translatable("ship.yblk_ships.patch",open(s),Math.round(100*(1-s.damageFraction()))),true);
            return;
        }
        if(index<0)return;
        int left=fitBoard(s,index,swing);
        var hole=scar(s,index);
        if(!p.getAbilities().instabuild)p.getItemInHand(hand).shrink(1);
        if(swing)p.swing(hand,true);
        p.displayClientMessage(left>0
                ? Component.translatable("ship.yblk_ships.patch_progress",size(hole)-left,size(hole),left,inflow(s))
                : Component.translatable("ship.yblk_ships.patch",open(s),Math.round(100*(1-s.damageFraction()))),true);
    }

    static int fitBoard(WoodenShip s,int index) {
        return fitBoard(s,index,true);
    }

    static int fitBoard(WoodenShip s,int index,boolean sound) {
        var data=s.hullScars().copy();
        var hole=data.getCompound(KEYS[index]);
        int left=needed(hole)-1;
        hole.putInt("Boards",size(hole)-left);
        if(left==0) {
            hole.putBoolean("Patch",true);
            if(wetBoards(s)==1)data.remove("Sink");
        }
        s.hullScars(data);
        if(sound)s.playSound(SoundEvents.WOOD_PLACE,1,.85f);
        return left;
    }
}
