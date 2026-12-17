package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.yab1oko.yblkships.client.IngameOverlays;
import com.yab1oko.yblkships.common.entity.IHaveIcons;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import java.util.ArrayList;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

public abstract class AbstractPassthroughHelper extends AbstractHelper implements IHaveIcons {
    public AbstractPassthroughHelper(EntityType<?> pEntityType, Level pLevel) {
        super(pEntityType, pLevel);
    }

    public boolean hurt(DamageSource damageSource, float amount) {
        return hurt(this, damageSource, amount);
    }

    public static boolean hurt(Entity entity, DamageSource damageSource, float amount) {
        if (damageSource.is(DamageTypes.EXPLOSION) || damageSource.is(DamageTypes.PLAYER_EXPLOSION)) {
            return false;
        } else if (!(damageSource.getEntity() instanceof Player)) {
            return false;
        } else {
            return entity.getRootVehicle() instanceof AbstractVehicle vehicle ? vehicle.hurt(damageSource, amount) : true;
        }
    }

    public boolean isInvulnerableTo(DamageSource damageSource) {
        return damageSource.is(DamageTypeTags.IS_EXPLOSION) ? true : super.isInvulnerableTo(damageSource);
    }

    public boolean isPickable() {
        return !this.isRemoved();
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        return this.getRootVehicle().interact(player, hand);
    }

    @Override
    public ArrayList<IngameOverlays.IconState> getIconStates(Player player) {
        return this.getRootVehicle() instanceof AbstractVehicle vehicle ? vehicle.getIconStates(player) : new ArrayList<>();
    }

    public Component getName() {
        return this.getRootVehicle() instanceof AbstractVehicle vehicle ? vehicle.getName() : super.getName();
    }
}
