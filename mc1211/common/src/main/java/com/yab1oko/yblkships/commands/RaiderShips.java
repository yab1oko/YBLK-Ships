package com.yab1oko.yblkships.commands;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.physics.HullCollision;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Pillager;
import net.minecraft.world.entity.monster.Vindicator;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.saveddata.maps.MapDecorationTypes;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootParams.Builder;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class RaiderShips {
    private static final String RAID = "yblk_ships.raider";
    public static final String PORT = "yblk_ships.port_gunner";
    public static final String STARBOARD = "yblk_ships.starboard_gunner";
    public static final String CAPTAIN = "yblk_ships.captain";
    public static final String SWORD = "yblk_ships.swordsman";
    public static final String BOW = "yblk_ships.crossbowman";
    public static final String OFFICER = "yblk_ships.cabin_officer";
    private static final String CREW_READY = "yblk_ships.crew_v2";
    private static final ResourceLocation NPC = ResourceLocation.fromNamespaceAndPath("yblk_npc", "npc");

    public static boolean isRaid(Entity ship) {
        return ship.getTags().contains("yblk_ships.raider");
    }

    public static boolean compatible(Entity mob) {
        return mob instanceof Pillager || NPC.equals(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()));
    }

    public static void pickup(ServerLevel level, Entity ship, RaiderShips.PassengerSeats seats) {
        if (!isRaid(ship) && !(ship.getDeltaMovement().horizontalDistanceSqr() > 0.01) && (level.getGameTime() + ship.getId()) % 10L == 0L) {
            HullCollision.Hull hull = ((HullCollision.Vessel)ship).hull();
            double reach = Math.hypot(hull.halfWidth(), hull.halfLength());
            double top = ship.getBoundingBox().maxY;
            AABB deck = new AABB(ship.getX() - reach, top - 0.24, ship.getZ() - reach, ship.getX() + reach, top + 0.22, ship.getZ() + reach);

            for (Mob mob : level.getEntitiesOfClass(Mob.class, deck, m -> !m.isPassenger() && compatible(m))) {
                if (!(Math.abs(mob.getY() - top) > 0.24)) {
                    Vec3 feet = mob.position().subtract(ship.position()).yRot((float)Math.toRadians(ship.getYRot()));
                    if (Math.abs(feet.x) <= hull.halfWidth() && Math.abs(feet.z) <= hull.halfLength()) {
                        seats.boardMob(mob);
                    }
                }
            }
        }
    }

    public static void treasure(ServerLevel level, Entity ship, Container hold) {
        if (level.random.nextBoolean()) {
            Item item = level.random.nextBoolean() ? (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannonball")) : Items.GUNPOWDER;
            hold.setItem(0, new ItemStack(item, 1 + level.random.nextInt(item == Items.GUNPOWDER ? 6 : 3)));
        }

        if (level.random.nextInt(8) == 0) {
            TagKey<Structure> wrecks = TagKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("yblk_ships", "submerged_shipwrecks"));
            BlockPos wreck = level.findNearestMapStructure(wrecks, ship.blockPosition(), 3, false);
            if (wreck != null) {
                ItemStack map = MapItem.create(level, wreck.getX(), wreck.getZ(), (byte)2, true, true);
                MapItem.renderBiomePreviewMap(level, map);
                MapItemSavedData.addTargetDecoration(map, wreck, "+", MapDecorationTypes.RED_X);
                map.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.translatable("item.yblk_ships.wreck_chart"));
                hold.setItem(1, map);
            }
        }

        LootParams params = new Builder(level).withParameter(LootContextParams.ORIGIN, ship.position()).create(LootContextParamSets.CHEST);
        level.getServer().reloadableRegistries().getLootTable(BuiltInLootTables.SHIPWRECK_TREASURE).fill(hold, params, level.random.nextLong());
    }

    public static boolean launch(ServerLevel level, Entity ship) {
        if (ship instanceof RaiderShips.Vessel vessel && level.getDifficulty() != Difficulty.PEACEFUL) {
            ship.addTag("yblk_ships.raider");
            return !level.addFreshEntity(ship) ? false : populate(level, ship, vessel);
        } else {
            return false;
        }
    }

    public static boolean populate(ServerLevel level, Entity ship, RaiderShips.Vessel vessel) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            return cancelLaunch(ship);
        } else {
            ship.addTag("yblk_ships.raider");
            vessel.outfit(level, Raid.getLeaderBannerInstance(level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN)));

            var stations = ship instanceof com.yab1oko.yblkships.rowboat.RaiderSloop sloop ? sloop.crewRoles(level)
                : java.util.List.of("yblk_ships.captain", "yblk_ships.port_gunner", "yblk_ships.starboard_gunner",
                    "yblk_ships.swordsman", "yblk_ships.crossbowman");
            for (String station : stations) {
                if (!addCrew(level, ship, vessel, station)) {
                    return cancelLaunch(ship);
                }
            }

            if (ship instanceof Brig && !addCrew(level, ship, vessel, "yblk_ships.cabin_officer")) {
                return cancelLaunch(ship);
            } else {
                ship.addTag("yblk_ships.crew_v2");
                return true;
            }
        }
    }

    private static boolean addCrew(ServerLevel level, Entity ship, RaiderShips.Vessel vessel, String station) {
        boolean captain = ship instanceof Brig && station.equals(CAPTAIN);
        Raider mob = !captain && !station.equals(SWORD) && !station.equals(OFFICER)
            ? (Raider)EntityType.PILLAGER.create(level)
            : (Raider)EntityType.VINDICATOR.create(level);
        if (mob == null) {
            return false;
        } else {
            mob.moveTo(ship.getX(), ship.getY() + 1.0, ship.getZ(), ship.getYRot(), 0.0F);
            mob.finalizeSpawn(level, level.getCurrentDifficultyAt(ship.blockPosition()), MobSpawnType.EVENT, null);
            mob.setCanJoinRaid(false);
            mob.setPersistenceRequired();
            mob.setCanPickUpLoot(false);
            ItemStack weapon = station.equals("yblk_ships.cabin_officer")
                ? new ItemStack(Items.DIAMOND_AXE)
                : (
                    station.equals("yblk_ships.swordsman")
                        ? new ItemStack(Items.IRON_SWORD)
                        : (station.equals("yblk_ships.crossbowman") ? new ItemStack(Items.CROSSBOW) : ItemStack.EMPTY)
                );
            if (ship instanceof Brig) {
                if (captain) weapon = new ItemStack(Items.IRON_AXE);
                mob.setItemSlot(EquipmentSlot.CHEST, new ItemStack(captain || station.equals(OFFICER)
                        ? Items.IRON_CHESTPLATE : Items.CHAINMAIL_CHESTPLATE));
                mob.setDropChance(EquipmentSlot.CHEST, 0);
                if (captain) mob.setDropChance(EquipmentSlot.MAINHAND, 0);
            }
            mob.setItemSlot(EquipmentSlot.MAINHAND, weapon);
            mob.addTag(station);
            if (!level.addFreshEntity(mob)) {
                return false;
            } else if (vessel.boardMob(mob)) {
                CrewManifest.board(level, ship, mob);
                return true;
            } else {
                mob.discard();
                return false;
            }
        }
    }

    public static int station(Entity mob) {
        Set<String> tags = mob.getTags();
        if (tags.contains("yblk_ships.captain")) {
            return 0;
        } else if (tags.contains("yblk_ships.port_gunner")) {
            return 8;
        } else if (tags.contains("yblk_ships.starboard_gunner")) {
            return 11;
        } else if (tags.contains("yblk_ships.crossbowman")) {
            return 6;
        } else {
            return tags.contains("yblk_ships.swordsman") ? 5 : -1;
        }
    }

    public static void maintainCrew(ServerLevel level, Entity ship, RaiderShips.Vessel vessel) {
        if (isRaid(ship)) {
            ArrayList<Player> trapped = new ArrayList<>();
            boolean legacy = false;

            for (Entity rider : ship.getIndirectPassengers()) {
                if (rider instanceof Player player) {
                    trapped.add(player);
                }

                if (!ship.getTags().contains("yblk_ships.crew_v2") && rider instanceof Pillager mob && (station(mob) == 8 || station(mob) == 11)) {
                    mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                    mob.setCanPickUpLoot(false);
                    legacy = true;
                }
            }

            trapped.forEach(Entity::stopRiding);
            advanceBoarders(level, ship);
            if (ship.tickCount % 5 == 0) {
                HullCollision.Hull hull = ((HullCollision.Vessel)ship).hull();

                for (Entity rider : ship.getIndirectPassengers()) {
                    if (rider instanceof Vindicator guard) {
                        ServerPlayer intruder = level.players().stream().filter(p -> !p.isCreative() && !p.isSpectator() && p.isAlive()).filter(p -> {
                            Vec3 at = p.position().subtract(ship.position()).yRot((float)Math.toRadians(ship.getYRot()));
                            return Math.abs(at.x) <= hull.halfWidth() && Math.abs(at.z) <= hull.halfLength() && at.y >= 0.4 && at.y < 5.0;
                        }).filter(guard::hasLineOfSight).min(Comparator.comparingDouble(p -> p.distanceToSqr(guard))).orElse(null);
                        if (intruder != null) {
                            Vec3 feet = guard.position();
                            guard.addTag("yblk_ships.guard." + ship.getUUID());
                            guard.stopRiding();
                            guard.teleportTo(feet.x, feet.y + 0.1, feet.z);
                            guard.setTarget(intruder);
                            guard.getNavigation().moveTo(intruder, 1.1);
                            break;
                        }
                    }
                }
            }

            if (ship.tickCount > 20 && !ship.getTags().contains("yblk_ships.crew_v2")) {
                vessel.upgradeHold();
                if (legacy) {
                    for (String role : new String[]{"yblk_ships.captain", "yblk_ships.swordsman", "yblk_ships.crossbowman"}) {
                        addCrew(level, ship, vessel, role);
                    }
                }

                ship.addTag("yblk_ships.crew_v2");
            }
        }
    }

    private static void advanceBoarders(ServerLevel level, Entity ship) {
        if (ship instanceof HullCollision.Vessel vessel) {
            HullCollision.Hull hull = vessel.hull();
            AABB area = ship.getBoundingBox().inflate(hull.halfLength() + 1.0, 5.0, hull.halfLength() + 1.0);

            for (Vindicator guard : level.getEntitiesOfClass(
                Vindicator.class, area, mob -> !mob.isPassenger() && mob.getTags().contains("yblk_ships.guard." + ship.getUUID())
            )) {
                Vec3 local = guard.position().subtract(ship.position()).yRot((float)Math.toRadians(ship.getYRot()));
                if (!(Math.abs(local.x) > hull.halfWidth()) && !(Math.abs(local.z) > hull.halfLength())) {
                    double floor = ship instanceof Brig b ? ship.getY() + b.deckHeight(local.z) : ship.getBoundingBox().maxY;
                    if (!(guard.getY() < floor - 1.0) && !(guard.getY() > floor + 0.8)) {
                        LivingEntity target = guard.getTarget();
                        Vec3 step = Vec3.ZERO;
                        if (target != null && target.isAlive() && guard.hasLineOfSight(target)) {
                            Vec3 toward = target.position().subtract(guard.position()).multiply(1.0, 0.0, 1.0);
                            if (toward.lengthSqr() > 1.4) {
                                step = toward.normalize().scale(0.12);
                            }
                        }

                        Vec3 next = guard.position().add(ship.getDeltaMovement()).add(step);
                        guard.setPos(next.x, floor, next.z);
                        guard.setDeltaMovement(0.0, 0.0, 0.0);
                        guard.setOnGround(true);
                    }
                }
            }
        }
    }

    private static boolean cancelLaunch(Entity ship) {
        ArrayList<Entity> crew = new ArrayList<>();
        ship.getIndirectPassengers().forEach(crew::add);
        crew.forEach(Entity::discard);
        ship.discard();
        return false;
    }

    public static void encounterTick(ServerLevel level, Function<ServerLevel, Entity> factory) {
        if (level.getGameTime() % 1200L == 0L
            && level.dimension() == Level.OVERWORLD
            && level.getDifficulty() != Difficulty.PEACEFUL
            && level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)
            && !level.players().isEmpty()
            && level.random.nextInt(24) == 0) {
            ServerPlayer player = (ServerPlayer)level.players().get(level.random.nextInt(level.players().size()));
            if (!player.isSpectator() && level.getEntities(player, player.getBoundingBox().inflate(192.0), RaiderShips::isRaid).isEmpty()) {
                double angle = level.random.nextDouble() * 2.0 * Math.PI;
                int distance = 48 + level.random.nextInt(33);
                BlockPos p = BlockPos.containing(player.getX() + distance * Math.cos(angle), level.getSeaLevel(), player.getZ() + distance * Math.sin(angle));
                tryOceanSite(level, p, level.random.nextInt(4) == 0 ? l -> Brig.create(l, true) : factory);
            }
        }
    }

    public static boolean tryOceanSite(ServerLevel level, BlockPos p, Function<ServerLevel, Entity> factory) {
        if (level.hasChunksAt(p.offset(-6, 0, -6), p.offset(6, 0, 6)) && level.getBiome(p).is(BiomeTags.IS_OCEAN)) {
            p = level.getHeightmapPos(Types.WORLD_SURFACE, p);

            for (int x = -4; x <= 4; x += 2) {
                for (int z = -4; z <= 4; z += 2) {
                    BlockPos surface = p.offset(x, 0, z);
                    if (!level.getBlockState(surface).isAir()
                        || !level.getFluidState(surface.below()).is(FluidTags.WATER)
                        || !level.getFluidState(surface.below(2)).is(FluidTags.WATER)) {
                        return false;
                    }
                }
            }

            Entity ship = factory.apply(level);
            if (ship == null) {
                return false;
            } else {
                ship.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, level.random.nextFloat() * 360.0F, 0.0F);
                return level.noCollision(ship) && HullCollision.fitsAtCurrentPose(ship, ((HullCollision.Vessel)ship).hull()) && launch(level, ship);
            }
        } else {
            return false;
        }
    }

    public static final class Broadside {
        private int remaining;
        private int duration;
        private double surface;
        private final RaiderShips.Broadside.Shot[] pending = new RaiderShips.Broadside.Shot[2];

        public void save(CompoundTag tag) {
            if (this.duration > 0) {
                tag.putInt("SinkingTime", this.remaining);
                tag.putInt("SinkingDuration", this.duration);
                tag.putDouble("SinkingSurface", this.surface);
            }
        }

        public void load(CompoundTag tag) {
            this.duration = tag.getInt("SinkingDuration");
            this.remaining = tag.getInt("SinkingTime");
            this.surface = tag.getDouble("SinkingSurface");
        }

        private boolean sink(ServerLevel sea, Entity ship) {
            if (this.duration == 0) {
                if (ship.tickCount % 20 != 0) {
                    return false;
                }

                for (Entity rider : ship.getIndirectPassengers()) {
                    if (rider.isAlive() && (RaiderShips.station(rider) >= 0 || rider.getTags().contains("yblk_ships.cabin_officer"))) {
                        CrewManifest.board(sea, ship, rider);
                    }
                }

                if (!CrewManifest.lost(sea, ship)) {
                    return false;
                }

                this.duration = this.remaining = 2400 + sea.random.nextInt(1201);
                this.surface = ship.getY();
            }

            double progress = 1.0 - (double)(--this.remaining) / this.duration;
            ship.setDeltaMovement(0.0, 0.0, 0.0);
            ship.setPos(ship.getX(), this.surface - progress * (1.0 + 4.0 * progress), ship.getZ());
            if (this.remaining % 20 == 0) {
                sea.sendParticles(ParticleTypes.BUBBLE_COLUMN_UP, ship.getX(), ship.getY() + 0.8, ship.getZ(), 8, 1.0, 0.2, 2.0, 0.02);
                ((RaiderShips.Vessel)ship).floodDamage((float)progress);
            }

            if (this.remaining <= 0) {
                CrewManifest.forget(ship);
                ship.discard();
            }

            return true;
        }

        public void tick(ServerLevel level, Entity ship, RaiderShips.Vessel vessel) {
            if (RaiderShips.isRaid(ship) && !this.sink(level, ship)) {
                RaiderShips.maintainCrew(level, ship, vessel);
                int phase = (int)Math.floorMod(level.getGameTime() + ship.getId(), 80L);
                if (phase >= 60 || phase == 0) {
                    if (level.getDifficulty() == Difficulty.PEACEFUL) {
                        Arrays.fill(this.pending, null);
                    } else {
                        if (phase == 60) {
                            Arrays.fill(this.pending, null);
                        }

                        if (phase == 60 || this.pending[0] != null || this.pending[1] != null) {
                            for (Entity rider : ship.getIndirectPassengers()) {
                                if (rider instanceof Pillager gunner && gunner.isAlive()) {
                                    boolean port = gunner.getTags().contains("yblk_ships.port_gunner");
                                    if (port || gunner.getTags().contains("yblk_ships.starboard_gunner")) {
                                        int side = port ? 0 : 1;
                                        Vec3 origin = vessel.gunPosition(port);
                                        if (origin == null) {
                                            this.pending[side] = null;
                                        } else {
                                            Vec3 outward = origin.subtract(ship.position()).multiply(1.0, 0.0, 1.0).normalize();
                                            if (phase == 60) {
                                                ServerPlayer target = level.players()
                                                    .stream()
                                                    .filter(p -> this.canFire(level, ship, gunner, p, origin, outward))
                                                    .min(Comparator.comparingDouble(p -> p.distanceToSqr(origin)))
                                                    .orElse(null);
                                                if (target == null) {
                                                    continue;
                                                }

                                                this.pending[side] = new RaiderShips.Broadside.Shot(
                                                    gunner.getUUID(), target.getUUID(), level.getGameTime() + 20L
                                                );
                                                level.playSound(
                                                    null, origin.x, origin.y, origin.z, SoundEvents.FLINTANDSTEEL_USE, SoundSource.HOSTILE, 3.0F, 0.85F
                                                );
                                                level.sendParticles(ParticleTypes.SMOKE, origin.x, origin.y + 0.2, origin.z, 5, 0.08, 0.12, 0.08, 0.01);
                                            }

                                            RaiderShips.Broadside.Shot shot = this.pending[side];
                                            if (shot != null && shot.gunner.equals(gunner.getUUID())) {
                                                gunner.getLookControl().setLookAt(origin.x, origin.y, origin.z, 60.0F, 50.0F);
                                                if (phase == 0 && level.getGameTime() == shot.fireAt) {
                                                    if (level.getPlayerByUUID(shot.target) instanceof ServerPlayer target
                                                            && this.canFire(level, ship, gunner, target, origin, outward)) {
                                                        Projectile round = vessel.createRound(level);
                                                        if (round != null) {
                                                            Vec3 aim = target.getEyePosition().subtract(origin).normalize();
                                                            round.setOwner(gunner);
                                                            if (round instanceof com.yab1oko.yblkships.physics.HullImpact impact) impact.launchedFrom(ship);
                                                            round.setPos(origin.add(aim.scale(1.25)));
                                                            round.shoot(aim.x, aim.y, aim.z, 1.8F, 1.0F);
                                                            if (level.addFreshEntity(round)) {
                                                                com.yab1oko.yblkships.drakkar.ShotEffects.flash(level, round.position(), aim);
                                                            }
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (phase == 0) {
                                Arrays.fill(this.pending, null);
                            }
                        }
                    }
                }
            }
        }

        private boolean canFire(ServerLevel level, Entity ship, Pillager gunner, ServerPlayer player, Vec3 origin, Vec3 outward) {
            if (!player.isCreative() && !player.isSpectator() && player.isAlive() && player.getRootVehicle() != ship && !gunner.isAlliedTo(player)) {
                Vec3 aim = player.getEyePosition().subtract(origin);
                // A pilot stands high on the aft deck. Use hull separation for
                // the range of a naval encounter, while retaining line of sight.
                double distance = aim.lengthSqr();
                if (ship instanceof Brig patrol && player.getRootVehicle() instanceof Brig target) {
                    distance = ship.distanceToSqr(target);
                    if (distance < 14 * 14 || patrol.closingOn(target)) return false;
                }
                return distance >= 64.0
                    && distance < 2304.0
                    && aim.normalize().dot(outward) >= 0.65
                    && level.clip(new ClipContext(origin, player.getEyePosition(), Block.COLLIDER, Fluid.NONE, gunner)).getType()
                        == net.minecraft.world.phys.HitResult.Type.MISS;
            } else {
                return false;
            }
        }

        private record Shot(UUID gunner, UUID target, long fireAt) {
        }
    }

    public interface PassengerSeats {
        boolean boardMob(Mob var1);
    }

    public interface Vessel extends RaiderShips.PassengerSeats {
        void outfit(ServerLevel var1, ItemStack var2);

        void upgradeHold();

        void floodDamage(float var1);

        Vec3 gunPosition(boolean var1);

        Projectile createRound(ServerLevel var1);
    }
}
