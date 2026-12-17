package com.yab1oko.yblkships.drakkar;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;

/** Optional NPC integration. The NPC mod owns alliances, hire contracts and synced targets. */
public final class CrewDiplomacy {
    private static final MethodHandle ENEMY = find("navalEnemy",boolean.class,Mob.class,Mob.class);
    private static final MethodHandle FOCUS = find("navalFocus",LivingEntity.class,Mob.class);
    private static MethodHandle find(String name,Class<?> result,Class<?>... args) {
        try {
            Class<?> type=Class.forName("com.ksorgh.yblknpc.role.ShipOrders",false,CrewDiplomacy.class.getClassLoader());
            return MethodHandles.publicLookup().findStatic(type,name,MethodType.methodType(result,args));
        } catch (ReflectiveOperationException | LinkageError absent) { return null; }
    }

    static boolean enemies(Mob a,Mob b) {
        if(ENEMY==null || a==null || b==null || !b.isAlive())return false;
        try { return (boolean)ENEMY.invokeExact(a,b); }
        catch(Throwable e) { throw new IllegalStateException("NPC faction lookup",e); }
    }

    public static LivingEntity focus(Mob actor) {
        if(FOCUS==null)return null;
        try {
            var target=(LivingEntity)FOCUS.invokeExact(actor);
            return target!=null && target.isAlive() && actor.distanceToSqr(target)<96*96 ? target:null;
        } catch(Throwable e) { throw new IllegalStateException("NPC visual target",e); }
    }
}
