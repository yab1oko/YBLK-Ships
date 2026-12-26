package com.yab1oko.yblkships.commands;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Cabins;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.function.Function;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class SpawnShips {
    public static void register(
        CommandDispatcher<CommandSourceStack> dispatcher,
        Function<ServerLevel, Entity> rowboat,
        Function<ServerLevel, Entity> sloop,
        Function<ServerLevel, Entity> raider
    ) {
        dispatcher.register(Commands.literal("shipplan").then(Commands.argument("page",
            com.mojang.brigadier.arguments.IntegerArgumentType.integer(-1,23))
            .then(Commands.argument("anchor",net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                .executes(ctx -> com.yab1oko.yblkships.shipyard.PlanBook.pin(ctx.getSource().getPlayerOrException(),
                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx,"page"),
                    net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx,"anchor"))))
            .executes(ctx ->
                com.yab1oko.yblkships.shipyard.PlanBook.select(ctx.getSource().getPlayerOrException(),
                    com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx,"page")))));
        dispatcher.register(
            (LiteralArgumentBuilder)Commands.literal("leavecabin")
                .executes(ctx -> Cabins.leave(((CommandSourceStack)ctx.getSource()).getPlayerOrException()) ? 1 : 0)
        );
        dispatcher.register(
            (LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal("yblkships").requires(source -> source.hasPermission(2)))
                .then(
                    Commands.literal("board")
                        .then(
                            Commands.argument("mob", EntityArgument.entity())
                                .then(
                                    Commands.argument("ship", EntityArgument.entity())
                                        .executes(
                                            ctx -> {
                                                Entity mob = EntityArgument.getEntity(ctx, "mob");
                                                Entity ship = EntityArgument.getEntity(ctx, "ship");
                                                if (mob instanceof Mob passenger
                                                    && RaiderShips.compatible(mob)
                                                    && mob.level() == ship.level()
                                                    && !(mob.distanceToSqr(ship) > 64.0)
                                                    && !mob.isPassenger()
                                                    && !RaiderShips.isRaid(ship)
                                                    && ship instanceof RaiderShips.PassengerSeats seats
                                                    && seats.boardMob(passenger)) {
                                                    ((CommandSourceStack)ctx.getSource())
                                                        .sendSuccess(() -> Component.translatable("command.yblk_ships.aboard", mob.getDisplayName()), false);
                                                    return 1;
                                                } else {
                                                    ((CommandSourceStack)ctx.getSource())
                                                        .sendFailure(Component.translatable("command.yblk_ships.board"));
                                                    return 0;
                                                }
                                            }
                                        )
                                )
                        )
                )
        );
        dispatcher.register(Commands.literal("yblkships").requires(source -> source.hasPermission(2))
            .then(Commands.literal("spawn").then(launches()).then(coasters()).then(brigs())
                .then(variants("raider_brig",level -> Brig.create(level,true),true))
                .then(variants("drakkar",level -> {
                    Drakkar ship=Drakkar.create(level);
                    if (ship!=null) ship.finish();
                    return ship;
                },false))
                .then(variants("rowboat",rowboat,false))
                .then(variants("raider_sloop",raider,true))
                .then(variants("raider",raider,true))
                .then(variants("sloop",sloop,false))));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> variants(String id,Function<ServerLevel,Entity> factory,boolean raid) {
        var node=Commands.literal(id).executes(ctx -> spawn(ctx.getSource(),factory,raid));
        for (VanillaWood wood:VanillaWood.values()) {
            node.then(Commands.literal(wood.getSerializedName()).executes(ctx -> spawn(ctx.getSource(),factory,raid,wood)));
        }
        return node;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> coasters() {
        LiteralArgumentBuilder<CommandSourceStack> node = (LiteralArgumentBuilder<CommandSourceStack>)Commands.literal("coaster")
            .executes(ctx -> spawnCoaster((CommandSourceStack)ctx.getSource(), VanillaWood.SPRUCE));

        for (VanillaWood wood : VanillaWood.values()) {
            node.then(Commands.literal(wood.getSerializedName()).executes(ctx -> spawnCoaster((CommandSourceStack)ctx.getSource(), wood)));
        }

        return node;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> launches() {
        LiteralArgumentBuilder<CommandSourceStack> node = Commands.literal("fishing_launch");
        node.executes(ctx -> spawnLaunch(ctx.getSource(), VanillaWood.OAK));
        for (VanillaWood wood : VanillaWood.values())
            node.then(Commands.literal(wood.getSerializedName()).executes(ctx -> spawnLaunch(ctx.getSource(), wood)));
        return node;
    }

    private static int spawnLaunch(CommandSourceStack source, VanillaWood wood) throws CommandSyntaxException {
        return spawn(source, level -> {
            FishingLaunch boat = (FishingLaunch)BuiltInRegistries.ENTITY_TYPE.get(FishingLaunch.ID).create(level);
            if (boat != null) boat.setWood(wood);
            return boat;
        }, false);
    }

    private static LiteralArgumentBuilder<CommandSourceStack> brigs() {
        LiteralArgumentBuilder<CommandSourceStack> node = (LiteralArgumentBuilder<CommandSourceStack>)Commands.literal("brig")
            .executes(ctx -> spawn((CommandSourceStack)ctx.getSource(), level -> Brig.create(level, false), false));

        for (VanillaWood wood : VanillaWood.values()) {
            node.then(Commands.literal(wood.getSerializedName()).executes(ctx -> spawn((CommandSourceStack)ctx.getSource(), level -> {
                Brig b = Brig.create(level, false);
                b.setWood(wood);
                return b;
            }, false)));
        }

        return node;
    }

    private static int spawnCoaster(CommandSourceStack source, VanillaWood wood) throws CommandSyntaxException {
        return spawn(source, level -> {
            Coaster ship = (Coaster)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(Coaster.ID)).create(level);
            if (ship != null) {
                ship.setWood(wood);
            }

            return ship;
        }, false);
    }

    private static int spawn(CommandSourceStack source, Function<ServerLevel, Entity> factory, boolean raid) throws CommandSyntaxException {
        return spawn(source,factory,raid,null);
    }

    private static int spawn(CommandSourceStack source, Function<ServerLevel, Entity> factory, boolean raid, VanillaWood wood) throws CommandSyntaxException {
        if (raid && source.getLevel().getDifficulty() == Difficulty.PEACEFUL) {
            source.sendFailure(Component.translatable("command.yblk_ships.peaceful"));
            return 0;
        } else {
            ServerPlayer player = source.getPlayerOrException();
            ServerLevel level = source.getLevel();
            Vec3 eye = player.getEyePosition();
            BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(32.0)), Block.OUTLINE, Fluid.SOURCE_ONLY, player));
            if (hit.getType() == Type.BLOCK && level.getFluidState(hit.getBlockPos()).is(FluidTags.WATER)) {
                Entity ship = factory.apply(level);
                if (ship == null) {
                    return 0;
                } else {
                    Vec3 position = hit.getLocation();
                    ship.moveTo(position.x, position.y, position.z, player.getYRot(), 0.0F);
                    boolean hullFits = !(ship instanceof HullCollision.Vessel vessel && !HullCollision.fitsAtCurrentPose(ship, vessel.hull()));
                    if (hullFits && level.noCollision(ship) && (raid ? RaiderShips.launch(level, ship) : level.addFreshEntity(ship))) {
                        // Raider outfitting selects dark oak during launch. Explicit command options win.
                        if (wood != null) {
                            if (ship instanceof Brig b) b.setWood(wood);
                            if (ship instanceof Drakkar d) d.setWood(wood);
                            if (ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat) boat.setWood(wood);
                        }
                        source.sendSuccess(() -> Component.translatable("command.yblk_ships.created", ship.getDisplayName()), true);
                        return 1;
                    } else {
                        source.sendFailure(Component.translatable("command.yblk_ships.blocked"));
                        return 0;
                    }
                }
            } else {
                source.sendFailure(Component.translatable("command.yblk_ships.water"));
                return 0;
            }
        }
    }
}
