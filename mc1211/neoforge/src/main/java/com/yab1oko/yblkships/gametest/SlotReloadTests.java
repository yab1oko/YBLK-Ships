package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.vehicle.RowboatEntity;
import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.CleatEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.SailSwitchEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.VehiclePart;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("yblk_ships")
@PrefixGameTestTemplate(false)
public final class SlotReloadTests {
    @GameTest(
        template = "harbour"
    )
    public static void mainsailStaysSetWhileBoarding(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SloopEntity ship = (SloopEntity)((EntityType)YblkShipsEntities.SLOOPS.get(VanillaWood.OAK).get()).create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ());
        level.addFreshEntity(ship);
        helper.runAtTickTime(30L, () -> {
            SailSwitchEntity line = (SailSwitchEntity)ship.openSlot(ship.getSailSwitchIndices()[0]);
            helper.assertTrue(line != null, "Missing mainsail control");
            line.setSwitched(true);
        });
        helper.runAtTickTime(70L, () -> {
            helper.assertTrue(ship.getMainsailActive(), "Mainsail furled during the walk to the helm");
            helper.succeed();
        });
    }

    @GameTest(
        template = "harbour"
    )
    public static void cargoStaysOnHull(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SloopEntity ship = (SloopEntity)((EntityType)YblkShipsEntities.SLOOPS.get(VanillaWood.OAK).get()).create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ());
        level.addFreshEntity(ship);
        helper.runAtTickTime(
            8L,
            () -> {
                FakePlayer player = FakePlayerFactory.getMinecraft(level);
                InteractionHand hand = InteractionHand.MAIN_HAND;
                PartEntity<?> target = ship.slotTarget(1);
                player.moveTo(target.getX(), target.getY(), target.getZ());
                player.setItemInHand(hand, new ItemStack(Items.BARREL));
                target.interact(player, hand);
                helper.assertTrue(ship.partAt(1) == null && ship.holdModels().contains("1"), "Barrel spawned a helper");
                int facing = ship.holdModels().getCompound("1").getInt("Facing");
                player.setItemInHand(hand, new ItemStack(Items.STICK));
                target.interact(player, hand);
                CompoundTag saved = ship.saveWithoutId(new CompoundTag());
                CompoundTag hold = saved.getCompound("cargoHolds").getCompound("1");
                NonNullList<ItemStack> contents = NonNullList.withSize(27, ItemStack.EMPTY);
                contents.set(9, new ItemStack(Items.APPLE, 17));
                ContainerHelper.saveAllItems(hold, contents, level.registryAccess());
                SloopEntity loaded = (SloopEntity)((EntityType)YblkShipsEntities.SLOOPS.get(VanillaWood.OAK).get()).create(level);
                loaded.load(saved);
                helper.assertTrue(loaded.holdModels().getCompound("1").getInt("Facing") == (facing + 1 & 3), "Rotated barrel changed facing on reload");
                CompoundTag checked = loaded.saveWithoutId(new CompoundTag());
                contents.clear();
                ContainerHelper.loadAllItems(checked.getCompound("cargoHolds").getCompound("1"), contents, level.registryAccess());
                helper.assertTrue(
                    ((ItemStack)contents.get(9)).is(Items.APPLE) && ((ItemStack)contents.get(9)).getCount() == 17, "Cargo stack or index changed on reload"
                );
                helper.succeed();
            }
        );
    }

    @GameTest(
        template = "harbour"
    )
    public static void boardThroughHullPart(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        RowboatEntity boat = (RowboatEntity)((EntityType)YblkShipsEntities.ROWBOATS.get(VanillaWood.OAK).get()).create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        boat.moveTo(pos.getX(), pos.getY(), pos.getZ());
        level.addFreshEntity(boat);
        helper.runAtTickTime(
            8L,
            () -> {
                helper.assertTrue(boat.getPassengers().isEmpty(), "Unused rowboat has ticking equipment");
                PartEntity<?> target = boat.getParts()[0];
                helper.assertTrue(level.getEntityOrPart(target.getId()) == target, "Server cannot resolve client hit target");
                Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                player.moveTo(target.getX() + 0.5, target.getY(), target.getZ());
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                InteractionResult outcome = target.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(
                    outcome.consumesAction() && player.getVehicle() == boat.getPilotCompartment() && player.getRootVehicle() == boat,
                    "Clicking the helm did not board the pilot"
                );
                Player observer = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                observer.setShiftKeyDown(true);
                CommonHooks.onInteractEntity(observer, player, InteractionHand.MAIN_HAND);
                helper.assertTrue(
                    player.getVehicle() == boat.getPilotCompartment(), "A second player's sneak-interaction ejected the helmsman from an undamaged hull"
                );
                player.stopRiding();
                helper.succeed();
            }
        );
    }

    @GameTest(
        template = "harbour"
    )
    public static void preservesLayoutAfterReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SloopEntity ship = (SloopEntity)((EntityType)YblkShipsEntities.SLOOPS.get(VanillaWood.OAK).get()).create(level);
        BlockPos pos = helper.absolutePos(new BlockPos(4, 2, 4));
        ship.moveTo(pos.getX(), pos.getY(), pos.getZ());
        level.addFreshEntity(ship);
        helper.runAtTickTime(
            12L,
            () -> {
                helper.assertTrue(ship.partAt(1) == null, "Vacant hold spawned a ticking helper");
                helper.assertTrue(ship.openSlot(13) != null, "Cannot take the helm");
                VehiclePart helmBefore = ship.partAt(13);

                for (int slot : ship.getCompartmentIndices()) {
                    if (slot != 13) {
                        helper.assertTrue(ship.openSlot(slot) != null, "Unable to activate cargo slot " + slot);
                    }
                }

                helper.assertTrue(ship.partAt(13) == helmBefore, "Cargo installation moved the helm");

                for (int slotx : ship.getCleatIndices()) {
                    helper.assertTrue(ship.partAt(slotx) == null, "An unused cleat has its own entity");
                    helper.assertTrue(ship.openSlot(slotx) instanceof CleatEntity, "Dock line target is missing");
                }

                for (int slotx : ship.getSailSwitchIndices()) {
                    helper.assertTrue(ship.openSlot(slotx) != null, "Missing sail switch");
                }

                for (int slotx : ship.getMastIndices()) {
                    helper.assertTrue(ship.openSlot(slotx) != null, "Missing mast");
                }

                CompoundTag saved = new CompoundTag();
                helper.assertTrue(ship.save(saved), "Cannot save test sloop");
                ListTag parts = saved.getList("Passengers", 10);
                helper.assertTrue(parts.size() == ship.getMaxPassengers() - ship.getColliderIndices().length, "Saved ship has incomplete equipment");
                UUID pilot = ship.partAt(13).getUUID();
                CompoundTag legacy = saved.copy();
                ListTag legacyParts = legacy.getList("Passengers", 10);

                for (int index : ship.getColliderIndices()) {
                    CompoundTag placeholder = (CompoundTag)legacyParts.get(0).copy();
                    placeholder.putUUID("UUID", UUID.randomUUID());
                    placeholder.putInt("shipSlot", index);
                    placeholder.remove("Passengers");
                    legacyParts.add(placeholder);
                }

                legacyParts.sort(Comparator.comparingInt(tag -> ((CompoundTag)tag).getInt("shipSlot")));

                for (Tag tag : legacyParts) {
                    ((CompoundTag)tag).remove("shipSlot");
                }

                SloopEntity loaded = (SloopEntity)EntityType.loadEntityRecursive(legacy, level, entity -> entity);
                helper.assertTrue(loaded != null && loaded.partAt(13).getUUID().equals(pilot), "Legacy position changed");
                parts.add(0, parts.remove(parts.size() - 1));
                SloopEntity reordered = (SloopEntity)EntityType.loadEntityRecursive(saved, level, entity -> entity);
                helper.assertTrue(reordered != null && reordered.partAt(13).getUUID().equals(pilot), "Helm depends on passenger order");
                helper.assertTrue(reordered.helperAt(13) != null, "Reloaded seat lost its helper");
                Player player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
                Entity seat = reordered.openSlot(0);
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                helper.assertTrue(
                    seat != null && seat.interact(player, InteractionHand.MAIN_HAND).consumesAction() && player.getRootVehicle() == reordered,
                    "Could not take the helm immediately after load"
                );
                EmptyCompartmentEntity controls = reordered.getPilotCompartment();
                controls.setInput(false, true, true, false);
                helper.assertTrue(controls.getInputRight() && controls.getInputUp(), "Reloaded pilot input was ignored");
                player.stopRiding();
                helper.succeed();
            }
        );
    }
}
