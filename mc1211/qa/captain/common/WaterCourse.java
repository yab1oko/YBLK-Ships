package com.yab1oko.yblkships.drakkar;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.ChunkPos;
import java.util.ArrayList;

/** In 1.21 GameTest only ticks the structure itself. These scenarios travel beyond its walls. */
final class WaterCourse {
    static Runnable hold(GameTestHelper h) {
        var sea = h.getLevel();
        var center = new ChunkPos(h.absolutePos(BlockPos.ZERO));
        var added = new ArrayList<ChunkPos>();
        for(int x=-4;x<=5;x++) for(int z=-4;z<=6;z++) {
            var p=new ChunkPos(center.x+x,center.z+z);
            if(sea.setChunkForced(p.x,p.z,true)) added.add(p);
        }
        return () -> added.forEach(p -> sea.setChunkForced(p.x,p.z,false));
    }
}
