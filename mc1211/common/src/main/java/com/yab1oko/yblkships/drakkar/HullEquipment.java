package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.rowboat.RaiderSloop;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public interface HullEquipment {
    boolean ironBow();
    void fitBow();
    float damageFraction();
    void repairPlate();
    void repairTimber();
    default float strengthMultiplier() { return ironBow() ? 1.25F : 1F; }
    boolean seatAnimal(Mob animal);

    static boolean ready(Entity ship) {
        if (ship instanceof Brig b) return !b.raider() && b.assembly().ready();
        if (ship instanceof Coaster c) return c.assembly().ready();
        if (ship instanceof FishingLaunch l) return l.assembly().ready();
        if (ship instanceof Drakkar d) return d.ready();
        return ship instanceof YblkRowboat && !(ship instanceof RaiderSloop);
    }

    static boolean fitting(Player player,InteractionHand hand) {
        var stack=player.getItemInHand(hand);
        return stack.is(Items.IRON_INGOT) || stack.is(Items.IRON_BLOCK);
    }

    static boolean use(Entity ship, Player player, InteractionHand hand) {
        if (hand!=InteractionHand.MAIN_HAND || !(ship instanceof HullEquipment gear)
            || !ready(ship) || player.isSpectator() || !player.mayBuild()) return false;
        var stack=player.getItemInHand(hand);
        boolean install=stack.is(Items.IRON_BLOCK) && !gear.ironBow();
        boolean repair=stack.is(Items.IRON_INGOT) && gear.ironBow() && gear.damageFraction()>0;
        if (install || repair) {
            if (!ship.level().isClientSide) {
                if (install) gear.fitBow();
                else gear.repairPlate();
                if (!player.getAbilities().instabuild) stack.shrink(1);
                ship.playSound(net.minecraft.sounds.SoundEvents.ANVIL_USE,.6F,install?1.2F:1.55F);
                player.displayClientMessage(net.minecraft.network.chat.Component.translatable("ship.yblk_ships.hull_condition",
                    Math.round(100*(1-gear.damageFraction()))),true);
            }
            return true;
        }
        if (!stack.isEmpty() && !stack.is(Items.LEAD)) return false;
        for (Mob mob:ship.level().getEntitiesOfClass(Mob.class,player.getBoundingBox().inflate(7),
            m->m.isAlive() && !m.isPassenger() && m.getLeashHolder()==player)) {
            if (ship.level().isClientSide) return true;
            if (player.isShiftKeyDown()) {
                if (!DeckWalking.putOnDeck(ship,mob,player.position())) continue;
                mob.dropLeash(true,true);
                return true;
            }
            if (gear.seatAnimal(mob)) return true;
        }
        return false;
    }

    static void strike(Entity ship, HullCollision.Hull hull, Vec3 motion) {
        if (ship.level().isClientSide || !(ship instanceof HullEquipment gear) || !gear.ironBow()) return;
        Vec3 forward=Vec3.directionFromRotation(0,ship.getYRot());
        double speed=motion.dot(forward);
        if (speed<.055) return;
        Vec3 bow=ship.position().add(forward.scale(hull.halfLength()));
        double width=hull.halfWidth()*.36;
        var box=new net.minecraft.world.phys.AABB(bow,bow.add(motion)).inflate(width+.55,1.1,width+.55);
        for (Mob mob:ship.level().getEntitiesOfClass(Mob.class,box,m->m.isAlive()&&!m.isPassenger()&&!m.isSpectator())) {
            Vec3 offset=mob.position().subtract(bow);
            double z=offset.dot(forward), radius=mob.getBbWidth()*.5;
            if (z < -radius || z > speed+(ship instanceof Brig ? 1.0 : .46)+radius || Math.abs(offset.x*forward.z-offset.z*forward.x)>width+radius
                || offset.y>=hull.height() || mob.getBoundingBox().maxY<ship.getY()-.35) continue;
            if (mob.hurt(ship.damageSources().cramming(),(float)Math.min(10,2+speed*18)))
                mob.push(forward.x*.48,.18,forward.z*.48);
        }
    }
}
