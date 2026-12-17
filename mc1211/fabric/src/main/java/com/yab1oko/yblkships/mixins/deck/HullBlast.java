package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.physics.HullImpact;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The vanilla explosion must exclude the firing vessel before applying
 * damage and knockback, just as the Forge explosion handler does. */
@Mixin(Explosion.class)
abstract class HullBlast {
    @Shadow @Final private Entity source;

    @ModifyVariable(method="explode", at=@At("STORE"), ordinal=0)
    private List<Entity> ships$excludeSource(List<Entity> victims) {
        if (!(source instanceof HullImpact shot) || shot.launchHull() == null) return victims;
        var affected = new ArrayList<>(victims);
        affected.removeIf(shot::fromSameShip);
        return affected;
    }
}
