package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.shipyard.ShipAssembly;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;

public final class Rigging {
    public static final int BELL = 256;
    public static final int STEPS = 32;
    public static boolean ready(Entity e) {
        return e instanceof ShipHardware.Owner owner && !owner.hardware().cleats().isEmpty()
            && (!(e instanceof Drakkar d) || d.ready())
            && (!(e instanceof ShipAssembly.Hull h) || h.assembly().ready())
            && (!(e instanceof Brig b) || !b.raider());
    }

    public static Vec3 head(Entity e, Vec3 foot, float partial) {
        boolean fore = foot.z > 0;
        if (e instanceof Brig) return fore ? new Vec3(0,9.6,3.5625) : new Vec3(0,10.9,-2.875);
        if (e instanceof Coaster) return fore ? new Vec3(0,9.8,2.75) : new Vec3(0,10.9,-2.5625);
        if (e instanceof Drakkar) return new Vec3(0,5.5,.225);
        if (e instanceof FishingLaunch launch) {
            float angle = Mth.clamp((launch.fold(partial)*1.35F-.6F)/.75F,0,1)*86*Mth.DEG_TO_RAD;
            return new Vec3(13/16.,1.3275+3.4*Mth.cos(angle),23/16.-3.4*Mth.sin(angle));
        }
        return new Vec3(0,7.2,1.52);
    }

    public static Vec3 bell(Entity ship, ShipHardware h) {
        if (ship instanceof Drakkar) return new Vec3(-.4, 1.9, 1.92);
        Vec3 base = h.cleats().get(0);
        return base.add(-Math.signum(base.x)*.44, .64, 0);
    }

    // Slots encode the cleat and a fixed fraction of the stay, independent of tessellation.
    public static Vec3 point(Vec3 foot, Vec3 head, double t, double sag, double sway) {
        double weight = 4*t*(1-t);
        return foot.lerp(head,t).add(sway*weight,-sag*weight,0);
    }

    public static int target(Player player, Entity ship) {
        if (!ready(ship) || !player.mayBuild() || player.isSpectator() || !ship.isAlive()) return -1;
        var held = player.getMainHandItem();
        boolean empty = held.isEmpty(), lamp = held.is(Items.LANTERN) || held.is(Items.SOUL_LANTERN);
        if (!empty && !lamp && !held.is(Items.BELL)) return -1;
        var h = ((ShipHardware.Owner)ship).hardware();
        var data = h.equipment();
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        Vec3 end = eye.add(look.scale(player.getAbilities().instabuild ? 5 : 4.5));
        var hit = ship.level().clip(new ClipContext(eye,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.NONE,player));
        double reach = hit.getLocation().distanceTo(eye);
        float angle = ship.getYRot()*Mth.DEG_TO_RAD;
        eye = eye.subtract(ship.position()).yRot(angle);
        look = look.yRot(angle);
        if (held.is(Items.BELL) ? !data.contains("Bell") : empty && data.contains("Bell")) {
            Vec3 v = bell(ship, h).subtract(eye);
            double d = v.dot(look);
            if (d>0 && d<=reach && v.distanceToSqr(look.scale(d))<.16) return BELL;
        }
        if (!lamp && !(empty && player.isShiftKeyDown())) return -1;

        double best = .10;
        int slot = -1;
        for (int i=0;i<h.cleats().size();i++) {
            Vec3 foot = h.cleats().get(i), head = head(ship,foot,1);
            for (int j=5;j<=25;j++) {
                int id = i*STEPS+j;
                if (empty != data.contains("Lamp"+id)) continue;
                Vec3 v = point(foot,head,j/32.,.16,0).add(0,empty ? -.23 : 0,0).subtract(eye);
                double d = v.dot(look);
                if (d<=0 || d>reach) continue;
                double miss = v.distanceToSqr(look.scale(d));
                if (miss < best) { best=miss; slot=id; }
            }
        }
        if (lamp && slot>=0) {
            int i=slot/STEPS;
            Vec3 foot=h.cleats().get(i);
            double step=foot.distanceTo(head(ship,foot,1))/STEPS;
            for (int j=5;j<=25;j++)
                if (Math.abs(slot%STEPS-j)*step < .78 && data.contains("Lamp"+(i*STEPS+j))) return -1;
        }
        return slot;
    }

    public static boolean use(Player player, Entity ship, int slot) {
        if (ship == null || ship.level().isClientSide || !player.isAlive() || slot < 0 || slot != target(player,ship)) return false;
        var h=((ShipHardware.Owner)ship).hardware();
        var data=h.equipment().copy();
        var held=player.getMainHandItem();
        String key=slot==BELL ? "Bell" : "Lamp"+slot;
        if (held.isEmpty()) {
            if (!player.isShiftKeyDown()) {
                long now=ship.level().getGameTime();
                if (data.contains("Ring") && now-data.getLong("Ring")<6) return false;
                data.putLong("Ring",now);
                ship.level().playSound(null,ship.blockPosition(),SoundEvents.BELL_BLOCK,SoundSource.BLOCKS,2,1);
            } else {
                int type=data.getInt(key);
                data.remove(key);
                if (slot==BELL) data.remove("Ring");
                h.update(data);
                if (type>0 && !player.getAbilities().instabuild) ship.spawnAtLocation(item(type));
                return true;
            }
        } else {
            int type=slot==BELL ? 3 : held.is(Items.SOUL_LANTERN) ? 2 : 1;
            data.putInt(key,player.getAbilities().instabuild ? -type : type);
            if (!player.getAbilities().instabuild) held.shrink(1);
        }
        h.update(data);
        return true;
    }

    public static Item item(int type) {
        return Math.abs(type)==3 ? Items.BELL : Math.abs(type)==2 ? Items.SOUL_LANTERN : Items.LANTERN;
    }

    static void pack(ShipHardware h, java.util.function.Consumer<net.minecraft.world.item.ItemStack> pack) {
        var old=h.equipment();
        h.update(new net.minecraft.nbt.CompoundTag());
        for (String key : old.getAllKeys())
            if ((key.startsWith("Lamp") || key.equals("Bell")) && old.getInt(key)>0)
                pack.accept(new net.minecraft.world.item.ItemStack(item(old.getInt(key))));
    }
}
