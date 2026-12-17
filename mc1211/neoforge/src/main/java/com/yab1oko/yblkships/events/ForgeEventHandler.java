package com.yab1oko.yblkships.events;

import com.mojang.logging.LogUtils;
import com.yab1oko.yblkships.common.entity.vehicle.AbstractVehicle;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveAnchorWindlass;
import com.yab1oko.yblkships.common.entity.vehiclecapability.IHaveSailSwitches;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.SailSwitchEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.WindlassSwitchEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.drakkar.Cabins;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.LeashFenceKnotEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.GameEvent.Context;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;
import org.slf4j.Logger;

@EventBusSubscriber(
    modid = "yblk_ships",
    bus = Bus.GAME
)
public class ForgeEventHandler {
    public static final Logger LOGGER = LogUtils.getLogger();

    @SubscribeEvent
    public static void onPlayerLeave(PlayerLoggedOutEvent event) {
        Player player = event.getEntity();
        if (player.level().getServer().isSingleplayer() && player.level().getServer().isSingleplayerOwner(player.getGameProfile())) {
            if (player.getVehicle() instanceof EmptyCompartmentEntity compartment) {
                AbstractVehicle vehicle = compartment.getTrueVehicle();
                if (vehicle != null) {
                    player.setYBodyRot(vehicle.getYRot());
                    player.setYHeadRot(vehicle.getYRot());
                    player.setYRot(vehicle.getYRot());
                }
            }
        } else if (player.getVehicle() instanceof EmptyCompartmentEntity compartmentx) {
            player.stopRiding();
            player.setPos(compartmentx.getRootVehicle().getDismountLocationForPassenger(player));
            if (compartmentx.isPassenger() && compartmentx.getRootVehicle() instanceof IHaveSailSwitches boat) {
                List<Player> players = ((AbstractVehicle)boat).collectPlayerPassengers();
                players.addAll(((AbstractVehicle)boat).collectPlayersToTakeWith());
                if (players.size() == 1) {
                    for (SailSwitchEntity sail : boat.getSailSwitches()) {
                        sail.setSwitched(false);
                    }
                }
            }

            if (compartmentx.isPassenger() && compartmentx.getRootVehicle() instanceof IHaveAnchorWindlass boatx) {
                List<Player> players = ((AbstractVehicle)boatx).collectPlayerPassengers();
                players.addAll(((AbstractVehicle)boatx).collectPlayersToTakeWith());
                if (players.size() == 1) {
                    for (WindlassSwitchEntity windlass : boatx.getWindlasses()) {
                        windlass.setSwitched(true);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onEntityInteract(EntityInteract event) {
        if (event.getTarget() instanceof AbstractCompartmentEntity station && station.adjustFitting(event.getEntity(), event.getItemStack())) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        } else if (event.getTarget() instanceof LivingEntity living) {
            if (living.isPassenger()) {
                if (living.getVehicle() instanceof EmptyCompartmentEntity) {
                    if (!(living instanceof Player) || !(living.getRootVehicle() instanceof AbstractVehicle ship && ship.getControllingPassenger() == living)) {
                        if (event.getEntity().isSecondaryUseActive()) {
                            living.stopRiding();
                            event.setCanceled(true);
                            event.setCancellationResult(InteractionResult.SUCCESS);
                        }
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void onPlayerAttack(AttackEntityEvent event) {
        Entity target = event.getTarget();
        if (target instanceof AbstractCompartmentEntity) {
            if (!(target instanceof EmptyCompartmentEntity)) {
                Player player = event.getEntity();
                double attackDamage = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
                if (target.hurt(player.damageSources().playerAttack(player), (float)attackDamage)) {
                    player.setLastHurtMob(target);
                    player.causeFoodExhaustion(0.1F);
                }

                player.resetAttackStrengthTicker();
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingAttack(LivingIncomingDamageEvent event) {
        if (event.getSource().is(DamageTypes.IN_WALL) && event.getEntity().getVehicle() instanceof EmptyCompartmentEntity) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBlockClick(RightClickBlock event) {
        InteractionResult tied = ShipHardware.tie(event.getEntity(), event.getHand(), event.getPos());
        if (tied != InteractionResult.PASS) {
            event.setCancellationResult(tied);
            event.setCanceled(true);
        } else {
            InteractionResult cabin = Cabins.useExit(event.getEntity(), event.getPos());
            if (cabin.consumesAction()) {
                event.setCancellationResult(cabin);
                event.setCanceled(true);
            } else {
                Level level = event.getLevel();
                if (!level.isClientSide()) {
                    BlockPos blockPos = event.getPos();
                    BlockState blockState = level.getBlockState(blockPos);
                    if (blockState.is(BlockTags.FENCES)) {
                        Player player = event.getEntity();
                        LeashFenceKnotEntity knotEntity = null;
                        boolean leashedSomething = false;

                        for (CleatEntity cleat : level.getEntitiesOfClass(
                            CleatEntity.class,
                            new AABB(
                                blockPos.getX() - 7, blockPos.getY() - 7, blockPos.getZ() - 7, blockPos.getX() + 7, blockPos.getY() + 7, blockPos.getZ() + 7
                            )
                        )) {
                            if (cleat.getLeashHolder() == player) {
                                if (knotEntity == null) {
                                    knotEntity = LeashFenceKnotEntity.getOrCreateKnot(level, blockPos);
                                    knotEntity.playPlacementSound();
                                }

                                cleat.setLeashedTo(knotEntity, true);
                                leashedSomething = true;
                            }
                        }

                        if (leashedSomething) {
                            level.gameEvent(GameEvent.BLOCK_ATTACH, blockPos, Context.of(player));
                        }

                        event.setCancellationResult(InteractionResult.SUCCESS);
                    }
                }
            }
        }
    }
}
