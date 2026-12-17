package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.*;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.Vec3;

// Published snapshots are never mutated. The integrated server has a different engine.
public final class LanternLight {
    private record Sources(Object engine, Long2IntOpenHashMap values) {}
    private static volatile Sources sources=new Sources(null,new Long2IntOpenHashMap());
    public static int emission(Object engine,long pos){
        Sources s=sources;
        return s.engine==engine ? s.values.get(pos) : 0;
    }
    static void tick(Minecraft mc){
        var level=mc.level;
        var engine=level==null ? null : level.getLightEngine().getLayerListener(LightLayer.BLOCK);
        Sources old=sources;
        if(old.engine!=engine) sources=old=new Sources(engine,new Long2IntOpenHashMap());
        if(level==null || mc.player==null || mc.isPaused() || level.getGameTime()%4!=0)return;
        var next=new Long2IntOpenHashMap();
        if(ViewOptions.lights) for(var e:level.entitiesForRendering()){
            if(!(e instanceof ShipHardware.Owner owner) || e.distanceToSqr(mc.gameRenderer.getMainCamera().getPosition())>96*96)continue;
            var h=owner.hardware();
            var data=h.equipment();
            if(data.isEmpty() || !Rigging.ready(e))continue;
            for(String key:data.getAllKeys()){
                if(!key.startsWith("Lamp"))continue;
                int id;
                try{id=Integer.parseInt(key.substring(4));}catch(NumberFormatException ignored){continue;}
                if(id<0 || id/32>=h.cleats().size() || id%32<5 || id%32>25)continue;
                Vec3 foot=h.cleats().get(id/32);
                Vec3 p=Rigging.point(foot,Rigging.head(e,foot,1),id%32/32.,.16,0).add(0,-.35,0)
                    .yRot(-e.getYRot()*Mth.DEG_TO_RAD).add(e.position());
                long pos=BlockPos.containing(p).asLong();
                next.put(pos,Math.max(next.get(pos),Math.abs(data.getInt(key))==2 ? 10 : 15));
            }
        }
        if(!next.equals(old.values)){
            sources=new Sources(engine,next);
            for(long p:old.values.keySet()) if(old.values.get(p)!=next.get(p))engine.checkBlock(BlockPos.of(p));
            for(long p:next.keySet()) if(!old.values.containsKey(p))engine.checkBlock(BlockPos.of(p));
        }
        // Server light packets can replace a stationary source's client section.
        if(level.getGameTime()%40==0)for(long p:next.keySet())engine.checkBlock(BlockPos.of(p));
    }
}
