package com.yab1oko.yblkships.drakkar;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

public final class Cabins extends SavedData {
    public static final ResourceKey<Level> LEVEL = ResourceKey.create(Registries.DIMENSION, ResourceLocation.fromNamespaceAndPath("yblk_ships", "cabins"));
    private static final int SPACING = 64;
    private static final int COLUMNS = 8192;
    private final Map<UUID, Cabins.Room> ships = new HashMap<>();
    private final Map<BlockPos, Cabins.Room> rooms = new HashMap<>();
    private int next;

    private static Cabins get(ServerLevel level) {
        return (Cabins)level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Cabins::new,(tag,registry)->Cabins.load(tag),null), "yblk_ship_cabins");
    }

    private void index(Cabins.Room room) {
        this.ships.put(room.ship, room);
        this.rooms.put(room.center, room);
    }

    private static Cabins load(CompoundTag tag) {
        Cabins data = new Cabins();
        data.next = tag.getInt("Next");

        for (Tag entry : tag.getList("Rooms", 10)) {
            CompoundTag row = (CompoundTag)entry;
            data.index(
                new Cabins.Room(
                    row.getUUID("Ship"),
                    BlockPos.of(row.getLong("Center")),
                    ResourceKey.create(Registries.DIMENSION, ResourceLocation.parse(row.getString("Sea"))),
                    BlockPos.of(row.getLong("Last"))
                )
            );
        }

        return data;
    }

    public CompoundTag save(CompoundTag compoundTag, net.minecraft.core.HolderLookup.Provider registries) {
        ListTag list = new ListTag();

        for (Cabins.Room room : this.ships.values()) {
            CompoundTag row = new CompoundTag();
            row.putUUID("Ship", room.ship);
            row.putLong("Center", room.center.asLong());
            row.putString("Sea", room.sea.location().toString());
            row.putLong("Last", room.last.asLong());
            list.add(row);
        }

        compoundTag.putInt("Next", this.next);
        compoundTag.put("Rooms", list);
        return compoundTag;
    }

    static void track(Coaster ship, ServerLevel sea) {
        Cabins data = get(sea);
        Cabins.Room room = data.ships.get(ship.getUUID());
        if (room != null && (!ship.blockPosition().equals(room.last) || room.sea != sea.dimension())) {
            room.sea = sea.dimension();
            room.last = ship.blockPosition();
            data.setDirty();
        }
    }

    static boolean hasRoom(ServerLevel sea, Coaster ship) {
        return get(sea).ships.containsKey(ship.getUUID());
    }

    static void enter(ServerPlayer player, Coaster ship) {
        ServerLevel sea = player.serverLevel();
        ServerLevel inside = sea.getServer().getLevel(LEVEL);
        if (inside != null && sea != inside) {
            Cabins data = get(sea);
            Cabins.Room room = data.ships.get(ship.getUUID());
            if (room == null) {
                int id = data.next++;
                BlockPos center = new BlockPos(id % 8192 * 64 + 8, 80, id / 8192 * 64 + 8);
                room = new Cabins.Room(ship.getUUID(), center, sea.dimension(), ship.blockPosition());
                furnish(inside, center);
                data.index(room);
                data.setDirty();
            }

            BlockPos entry = room.center.south(2).above();
            Optional<BlockPos> clear = BlockPos.findClosestMatch(
                entry,
                4,
                0,
                pos -> Math.abs(pos.getX() - entry.getX()) <= 2
                    && pos.getZ() <= entry.getZ()
                    && pos.getZ() >= entry.getZ() - 4
                    && inside.getBlockState(pos).getCollisionShape(inside, pos).isEmpty()
                    && inside.getBlockState(pos.above()).getCollisionShape(inside, pos.above()).isEmpty()
            );
            if (clear.isEmpty()) {
                player.displayClientMessage(Component.translatable("message.yblk_ships.cabin_full"), true);
            } else {
                BlockPos landing = clear.get();
                player.stopRiding();
                player.teleportTo(inside, landing.getX() + 0.5, landing.getY(), landing.getZ() + 0.5, 180.0F, 0.0F);
                player.fallDistance = 0.0F;
            }
        }
    }

    private static void furnish(ServerLevel level, BlockPos center) {
        for (BlockPos shell : BlockPos.betweenClosed(center.offset(-4, -1, -4), center.offset(4, 5, 4))) {
            if (Math.abs(shell.getX() - center.getX()) == 4
                || Math.abs(shell.getZ() - center.getZ()) == 4
                || shell.getY() == center.getY() - 1
                || shell.getY() == center.getY() + 5) {
                level.setBlock(shell, Blocks.BEDROCK.defaultBlockState(), 2);
            }
        }

        for (int x = -3; x <= 3; x++) {
            for (int z = -3; z <= 3; z++) {
                for (int y = 0; y <= 4; y++) {
                    if (Math.abs(x) >= 3 || Math.abs(z) >= 3 || y <= 0 || y >= 4) {
                        boolean beam = Math.abs(x) == 3 && Math.abs(z) == 3;
                        Block material = beam ? Blocks.STRIPPED_SPRUCE_LOG : (y == 0 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS);
                        level.setBlock(center.offset(x, y, z), material.defaultBlockState(), 2);
                    }
                }
            }
        }

        for (int x : new int[]{-3, 3}) {
            level.setBlock(center.offset(x, 2, 0), Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState(), 2);
            level.setBlock(center.offset(x + Integer.signum(x), 2, 0), Blocks.SEA_LANTERN.defaultBlockState(), 2);
            level.setBlock(center.offset(x + 2 * Integer.signum(x), 2, 0), Blocks.BEDROCK.defaultBlockState(), 2);
        }

        level.setBlock(center.offset(0, 3, 0), (BlockState)Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), 2);
        BlockPos doorway = center.south(3).above();
        BlockState door = (BlockState)Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        level.setBlock(doorway, door, 2);
        level.setBlock(doorway.above(), (BlockState)door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER), 2);
    }

    public static InteractionResult useExit(Player player, BlockPos pos) {
        if (player.level().dimension() != LEVEL) {
            return InteractionResult.PASS;
        } else {
            BlockPos center = centerAt(pos);
            if (!pos.equals(center.south(3).above()) && !pos.equals(center.south(3).above(2))) {
                return InteractionResult.PASS;
            } else if (!(player.level().getBlockState(pos).getBlock() instanceof DoorBlock)) {
                return InteractionResult.PASS;
            } else {
                return player instanceof ServerPlayer serverPlayer && !leave(serverPlayer)
                    ? InteractionResult.PASS
                    : InteractionResult.sidedSuccess(player.level().isClientSide);
            }
        }
    }

    private static BlockPos centerAt(BlockPos pos) {
        return new BlockPos(Math.floorDiv(pos.getX() + 24, 64) * 64 + 8, 80, Math.floorDiv(pos.getZ() + 24, 64) * 64 + 8);
    }

    public static boolean leave(ServerPlayer player) {
        ServerLevel inside = player.serverLevel();
        if (inside.dimension() != LEVEL) {
            return false;
        } else {
            Cabins.Room room = get(inside).rooms.get(centerAt(player.blockPosition()));
            if (room == null) {
                return false;
            } else {
                ServerLevel sea = inside.getServer().getLevel(room.sea);
                if (sea == null) {
                    sea = inside.getServer().overworld();
                }

                sea.getChunkAt(room.last);
                Vec3 dest = Vec3.atBottomCenterOf(room.last.above());
                float yaw = player.getYRot();
                if (sea.getEntity(room.ship) instanceof Coaster ship) {
                    dest = ship.position().add(0.0, ship.getBoundingBox().getYsize() + 0.05, 0.0);
                    yaw = ship.getYRot();
                } else {
                    BlockPos surface = sea.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, room.last);
                    if (surface.getY() > sea.getMinBuildHeight()) {
                        dest = Vec3.atBottomCenterOf(surface);
                    }
                }

                player.teleportTo(sea, dest.x, dest.y, dest.z, yaw, 0.0F);
                player.fallDistance = 0.0F;
                return true;
            }
        }
    }

    private static final class Room {
        final UUID ship;
        final BlockPos center;
        ResourceKey<Level> sea;
        BlockPos last;

        Room(UUID ship, BlockPos center, ResourceKey<Level> sea, BlockPos last) {
            this.ship = ship;
            this.center = center;
            this.sea = sea;
            this.last = last;
        }
    }
}
