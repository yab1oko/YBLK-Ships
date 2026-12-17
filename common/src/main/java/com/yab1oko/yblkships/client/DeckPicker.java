package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.ShipRepair;
import com.yab1oko.yblkships.drakkar.HullEquipment;
import com.yab1oko.yblkships.drakkar.HullLivery;
import com.yab1oko.yblkships.physics.HullCollision;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.*;

public final class DeckPicker {
    public static void pick(Minecraft mc, float partial) {
        if (mc.level == null || mc.player == null || mc.gameMode == null || mc.getCameraEntity() != mc.player) return;
        Vec3 eye = mc.player.getEyePosition(partial);
        double reach = mc.gameMode.hasFarPickRange() ? 5 : 3;
        Vec3 end = eye.add(mc.player.getViewVector(partial).scale(reach));
        HitResult previous = mc.hitResult;
        if (previous instanceof EntityHitResult hit && hit.getEntity() instanceof CabinEntrance part && (!part.visibleTo(mc.player) || part.pickPart(eye,end).isEmpty())) {
            mc.hitResult = previous = mc.player.pick(reach,partial,false);
            mc.crosshairPickEntity = null;
        }
        if (previous instanceof EntityHitResult hit && !(hit.getEntity() instanceof HullCollision.Vessel)
            && !(hit.getEntity() instanceof CabinEntrance)) return;
        if(ShipRepair.equipped(mc.player)) {
            var limit=mc.player.pick(reach,partial,false).getLocation();
            double closest=Double.MAX_VALUE;
            EntityHitResult repair=null;
            for(var ship:mc.level.getEntities(mc.player,new AABB(eye,end).inflate(12),e->e instanceof HullEquipment)) {
                var point=ShipRepair.aim(ship,eye,limit);
                if(point==null || eye.distanceToSqr(point)>=closest)continue;
                // The brig's bow and stern are outside vanilla's central hitbox.
                // Reuse a nearby interaction anchor for the same vessel.
                net.minecraft.world.entity.Entity handle=ship;
                double gap=ship.getBoundingBox().distanceToSqr(eye);
                for(var part:mc.level.getEntitiesOfClass(CabinEntrance.class,new AABB(eye,point).inflate(3))) {
                    if(!part.belongsTo(ship))continue;
                    double d=part.getBoundingBox().distanceToSqr(eye);
                    if(d<gap){gap=d;handle=part;}
                }
                if(gap>reach*reach)continue;
                closest=eye.distanceToSqr(point);
                repair=new EntityHitResult(handle,point);
            }
            if(repair!=null) {
                mc.hitResult=repair;
                mc.crosshairPickEntity=repair.getEntity();
                return;
            }
        }
        var targets = mc.level.getEntitiesOfClass(CabinEntrance.class,new AABB(eye,end).inflate(.65));
        if (targets.isEmpty()) return;
        HitResult block = mc.player.pick(reach,partial,false);
        var held = mc.player.getMainHandItem();
        boolean tool = held.isEmpty() && mc.player.isShiftKeyDown() || held.is(net.minecraft.tags.ItemTags.PICKAXES)
            || held.is(net.minecraft.tags.ItemTags.AXES) || held.is(net.minecraft.world.item.Items.SHEARS);
        double best = block.getType() == HitResult.Type.MISS ? reach*reach : block.getLocation().distanceToSqr(eye);
        for (var part : targets) {
            boolean anchor = part.paintAnchor();
            if (anchor) {
                if (!HullLivery.tool(held) || HullLivery.hint(part.hull(), mc.player) < 0) continue;
            } else if (part.role() == 160 || !part.isPickable()) continue;
            // A passenger seat must not intercept a tool aimed at a fitting behind it.
            if (tool && (part.role() >= 90 && part.role() < 95 || part.role()==200)) continue;
            var hit = part.pickPart(eye,end);
            if (hit.isEmpty()) continue;
            double distance = hit.get().distanceToSqr(eye);
            if (distance >= best || !anchor && !part.visibleTo(mc.player)) continue;
            best = distance;
            mc.crosshairPickEntity = part;
            mc.hitResult = new EntityHitResult(part,hit.get());
        }
    }
}
