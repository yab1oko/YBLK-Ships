package com.yab1oko.yblkships.rowboat;

import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.drakkar.ShipBay;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.EntityType.Builder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.BuiltInLootTables;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;

public final class RaiderSloop extends YblkRowboat implements RaiderShips.Vessel {
    private final com.yab1oko.yblkships.commands.RaiderPatrol patrol = new com.yab1oko.yblkships.commands.RaiderPatrol();

    @Override
    public void move(net.minecraft.world.entity.MoverType type, Vec3 movement) {
        if (type == net.minecraft.world.entity.MoverType.SELF && level() instanceof ServerLevel sea && patrol != null) {
            movement = patrol.steer(sea, this, movement.y);
            setYRot(getYRot() + patrol.turn);
            setDeltaMovement(movement);
        }
        super.move(type, movement);
    }

    public static final ResourceLocation RAID_ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "raider_sloop");
    public static final int PORT_GUN = 4;
    public static final int STARBOARD_GUN = 3;
    private static final ResourceLocation CANNON = ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannon");
    private final RaiderShips.Broadside broadside = new RaiderShips.Broadside();

    private RaiderSloop(EntityType<? extends Boat> type, Level level) {
        super(type, level, true);
    }

    public static EntityType<RaiderSloop> raidType() {
        return Builder.of(RaiderSloop::new, MobCategory.MISC).sized(2.6F, 1.3F).clientTrackingRange(12).updateInterval(1).build(RAID_ID.toString());
    }

    public boolean hasGun(int slot) {
        return (slot == 4 || slot == 3) && this.fitting(slot).is((Item)BuiltInRegistries.ITEM.get(CANNON));
    }

    @Override
    public void outfit(ServerLevel sea, ItemStack banner) {
        this.finishRig("dark_oak", DyeColor.GRAY.getId(), DyeColor.GRAY.getId());
        this.raiseSails();
        int first = sea.random.nextBoolean() ? 4 : 3;
        boolean both = sea.random.nextBoolean();

        for (int slot : new int[]{4, 3}) {
            if (slot == first || both) {
                this.bay(slot).fitting = new ItemStack((ItemLike)BuiltInRegistries.ITEM.get(CANNON));
                this.publish(slot);
            }
        }

        LootParams params = new net.minecraft.world.level.storage.loot.LootParams.Builder(sea)
            .withParameter(LootContextParams.ORIGIN, this.position())
            .create(LootContextParamSets.CHEST);

        for (int slotx = 5; slotx <= 6; slotx++) {
            ShipBay barrel = this.bay(slotx);
            barrel.fitting = new ItemStack(Items.BARREL);
            var loot = slotx == 5 ? BuiltInLootTables.SHIPWRECK_SUPPLY : BuiltInLootTables.SHIPWRECK_TREASURE;
            sea.getServer().reloadableRegistries().getLootTable(loot).fill(barrel.cargo, params, sea.random.nextLong());
            if (barrel.cargo.isEmpty()) {
                barrel.cargo.setItem(0, new ItemStack(Items.IRON_NUGGET));
            }

            this.publish(slotx);
        }
    }

    public List<String> crewRoles(ServerLevel sea) {
        ArrayList<String> roles = new ArrayList<>();
        roles.add("yblk_ships.captain");
        if (this.hasGun(4)) {
            roles.add("yblk_ships.port_gunner");
        }

        if (this.hasGun(3)) {
            roles.add("yblk_ships.starboard_gunner");
        }

        roles.addAll(List.of("yblk_ships.swordsman", "yblk_ships.crossbowman", "yblk_ships.crossbowman"));
        return roles.subList(0, 3 + sea.random.nextInt(3));
    }

    @Override
    public boolean boardMob(Mob mob) {
        if (mob.getTags().contains("yblk_ships.port_gunner")) {
            return this.boardAt(mob, 2);
        } else {
            return mob.getTags().contains("yblk_ships.starboard_gunner") ? this.boardAt(mob, 1) : mob.startRiding(this);
        }
    }

    @Override
    protected boolean canAddPassenger(Entity rider) {
        return RaiderShips.station(rider) >= 0 && super.canAddPassenger(rider);
    }

    @Override
    public InteractionResult useSlot(int slot, Player player, InteractionHand hand) {
        if (slot != 5 && slot != 6) {
            return InteractionResult.PASS;
        } else {
            if (!this.level().isClientSide) {
                this.bay(slot).openStation(player, player.getItemInHand(hand));
            }

            return InteractionResult.sidedSuccess(this.level().isClientSide);
        }
    }

    @Override
    public void upgradeHold() {
    }

    @Override
    public void floodDamage(float fraction) {
        this.setDamage(35.0F * fraction);
    }

    @Override
    public Vec3 gunPosition(boolean port) {
        int slot = port ? 4 : 3;
        return !this.hasGun(slot)
            ? null
            : this.position().add(this.point(slot).add(port ? -0.76 : 0.76, 0.33, 0.0).yRot((float)(-Math.toRadians(this.getYRot()))));
    }

    @Override
    public Projectile createRound(ServerLevel sea) {
        return (Projectile)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannonball"))).create(sea);
    }

    @Override
    public void tick() {
        if (!(this.level() instanceof ServerLevel sea && !RaiderShips.isRaid(this) && !RaiderShips.populate(sea, this, this))) {
            super.tick();
            if (this.level() instanceof ServerLevel seax) {
                this.broadside.tick(seax, this, this);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        this.broadside.save(tag);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        this.broadside.load(tag);
    }
}
