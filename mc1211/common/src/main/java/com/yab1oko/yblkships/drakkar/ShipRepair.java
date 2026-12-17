package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.shipyard.DeckWork;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

/** Keep the contact in ship space through both blows. A patch and a hull
 * repair are separate operations: never redirect a spent plank to another hole. */
public final class ShipRepair {
    private ShipRepair() {}
    // Server effects and the hand animation share the same impact frames, in ticks.
    public static final int FIRST = 11, SECOND = 26, END = 34;
    private record Job(UUID ship,long start,Vec3 point,Vec3 opening,Vec3 origin) {}
    private static final WeakHashMap<Player,Job> jobs=new WeakHashMap<>();

    public static boolean equipped(Player p) {
        return p.getOffhandItem().is(ItemTags.PLANKS) &&
            BuiltInRegistries.ITEM.getKey(p.getMainHandItem().getItem()).toString().equals("yblk_ships:shipwright_hammer");
    }

    public static Vec3 local(Entity s,Vec3 world) {
        return world.subtract(s.position()).yRot(s.getYRot()*Mth.DEG_TO_RAD);
    }

    /** Trace the original skin, including the missing timber at an opening. */
    public static Vec3 aim(Entity ship,Vec3 eye,Vec3 end) {
        if(!(ship instanceof HullEquipment) || !HullEquipment.ready(ship))return null;
        return HullSight.repairPoint(ship,eye,end);
    }

    private static Vec3 opening(Entity ship,Vec3 point) {
        return ship instanceof WoodenShip s ? HullLeaks.openingAt(s,point):null;
    }

    private static void condition(Player p,HullEquipment hull) {
        p.displayClientMessage(Component.translatable("ship.yblk_ships.hull_condition",
                Math.round(100*(1-hull.damageFraction()))),true);
    }

    public static boolean begin(Entity ship,Player p,InteractionHand hand) {
        if(!(ship instanceof HullEquipment hull) || !equipped(p) || p.isSpectator() || !p.mayBuild()
                || !HullEquipment.ready(ship))return false;
        if(hand!=InteractionHand.MAIN_HAND || !(p instanceof ServerPlayer server) || jobs.containsKey(p))return true;
        Vec3 eye=p.getEyePosition();
        Vec3 contact=aim(ship,eye,p.pick(p.entityInteractionRange(),1,false).getLocation());
        if(contact==null)return true;
        Vec3 point=local(ship,contact);
        Vec3 opening=opening(ship,point);
        if(opening==null) {
            condition(p,hull);
            if(hull.damageFraction()<=0)return true;
        }
        jobs.put(p,new Job(ship.getUUID(),ship.level().getGameTime(),point,opening,local(ship,eye)));
        DeckWork.broadcastHaul.send(server,hand,ship.getId());
        return true;
    }

    static void impact(ServerLevel level,Vec3 impact,Vec3 eye,net.minecraft.world.item.Item plank,boolean first) {
        Vec3 dust=impact.add(eye.subtract(impact).normalize().scale(.055));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,Block.byItem(plank).defaultBlockState()),
                dust.x,dust.y,dust.z,first?4:7,.042,.032,.042,.052);
        level.playSound(null,impact.x,impact.y,impact.z,ShotEffects.HAMMER,SoundSource.PLAYERS,.85F,first?.98F:1.02F);
    }

    public static void tick(ServerPlayer p) {
        Job job=jobs.get(p);
        if(job==null)return;
        ServerLevel level=p.serverLevel();
        long age=level.getGameTime()-job.start;
        if(age>=END || age<0) { jobs.remove(p);return; }
        if(age>SECOND)return;
        var ship=level.getEntity(job.ship);
        if(!p.isAlive() || p.isSpectator() || !p.mayBuild() || !equipped(p)
                || !(ship instanceof HullEquipment hull) || !ship.isAlive() || !HullEquipment.ready(ship)
                || job.origin.distanceToSqr(local(ship,p.getEyePosition()))>2.25
                || (job.opening==null && hull.damageFraction()<=0)) {
            jobs.remove(p);
            return;
        }
        if(age!=FIRST && age!=SECOND)return;
        Vec3 impact=ship.position().add(job.point.yRot(-ship.getYRot()*Mth.DEG_TO_RAD));
        Vec3 eye=p.getEyePosition();
        Vec3 ray=impact.subtract(eye);
        if(ray.length()>p.entityInteractionRange()+.25 || ray.normalize().dot(p.getLookAngle())<.90
                || !java.util.Objects.equals(job.opening,opening(ship,job.point))
                || !HullSight.clear(ship,eye,impact,false)
                || level.clip(new net.minecraft.world.level.ClipContext(eye,impact,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE,p)).getType()!=net.minecraft.world.phys.HitResult.Type.MISS) {
            jobs.remove(p);
            return;
        }
        var plank=ship instanceof WoodenShip s?s.wood().getDeckItem():p.getOffhandItem().getItem();
        impact(level,impact,eye,plank,age==FIRST);
        if(age!=SECOND)return;
        if(job.opening!=null && ship instanceof WoodenShip s) {
            HullLeaks.patchAt(s,p,job.point);
        } else {
            hull.repairTimber();
            if(!p.getAbilities().instabuild)p.getOffhandItem().shrink(1);
            condition(p,hull);
        }
    }
}
