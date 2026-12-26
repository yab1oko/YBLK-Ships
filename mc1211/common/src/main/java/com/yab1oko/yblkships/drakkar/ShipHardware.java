package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.common.block.CleatBlock;
import com.yab1oko.yblkships.physics.HullImpact;
import com.yab1oko.yblkships.physics.HullStrike;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.shipyard.DeckWork;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.HitResult.Type;

public final class ShipHardware {
    public static final int ELEVATION_MIN = -8;
    public static final int ELEVATION_MAX = 40;
    public static final int TRAVERSE_LIMIT = 20;
    public static final int LEAVE_SEAT = 3;
    public static final int GUN_AIM = 0;
    public static final int GUN_FIRE = 1;
    public static final int GUN_POWDER = 2;
    public static final int FUSE_TICKS = 20;
    public static final int COOLDOWN_TICKS = 100;
    private static final String PENDING = "yblk_ships:mooring";
    private final Entity ship;
    private final List<EntityDataAccessor<ItemStack>> slots;
    private final EntityDataAccessor<CompoundTag> post;
    private final CabinEntrance[] points;
    public record Line(int index, BlockPos dock, double length, boolean paid) {}
    private CompoundTag cached;
    private List<Line> lines = List.of();

    public CompoundTag equipment() { return ship.getEntityData().get(post); }

    void update(CompoundTag value) { ship.getEntityData().set(post, value); }

    public List<Line> lines() {
        CompoundTag state = equipment();
        if (state != cached) {
            List<Line> result = new ArrayList<>();
            for (int i = 0; i < cleats().size(); i++) {
                if (!state.contains("Line" + i, 10)) continue;
                CompoundTag entry = state.getCompound("Line" + i);
                double len = entry.getDouble("Length");
                if (entry.contains("Post", 4) && Double.isFinite(len))
                    result.add(new Line(i, BlockPos.of(entry.getLong("Post")), Mth.clamp(len,1,12), !entry.getBoolean("Free")));
            }
            lines = List.copyOf(result);
            cached = state;
        }
        return lines;
    }

    private void attach(int index, BlockPos pos, double length, boolean free) {
        CompoundTag entry = new CompoundTag();
        entry.putLong("Post", pos.asLong());
        entry.putDouble("Length", length);
        entry.putBoolean("Free", free);
        CompoundTag state = equipment().copy();
        state.put("Line" + index, entry);
        update(state);
        ship.getEntityData().set(fairlead, index);
    }
    private final EntityDataAccessor<Integer> fairlead;
    private HullImpact flight;
    private final int[] fuse;
    private final LivingEntity[] gunner;
    private static final List<Vec3> BRIG_CLEATS = mirrored(
        new double[][]{{41.7, 46.2, -133.2}, {52.44, 38.56, -48.88}, {47.75, 38.75, 68.25}, {35.88, 42.28, 109.56}}
    );
    private static final List<Vec3> DRAKKAR_CLEATS = List.of(
        // Centres of the flat gunwale caps, in hull pixels scaled by .09375 and raised by .32.
        new Vec3(-1.14140625, 1.2575, 1.40625), new Vec3(1.14140625, 1.2575, 1.40625),
        new Vec3(-1.14140625, 1.2575, -1.40625), new Vec3(1.14140625, 1.2575, -1.40625)
    );
    private static final List<Vec3> COASTER_CLEATS = mirrored(new double[][]{{45.65, 39.599999237060544, -39.0}, {33.3, 37.52999923706055, 52.8}});
    private static final List<Vec3> LAUNCH_CLEATS = mirrored(new double[][]{{14.25, 20.25, -18}, {14.25, 20.25, 13}});
    private static final List<Vec3> SLOOP_CLEATS = mirrored(new double[][]{{18.42, 21.5, 32.0}, {20.21, 21.4, -26.0}});

    public ShipHardware(
        Entity ship, List<EntityDataAccessor<ItemStack>> slots, EntityDataAccessor<CompoundTag> post, EntityDataAccessor<Integer> fairlead
    ) {
        this.ship = ship;
        this.slots = slots;
        this.post = post;
        this.fairlead = fairlead;
        this.fuse = new int[slots.size()];
        this.gunner = new LivingEntity[slots.size()];
        this.points = new CabinEntrance[slots.size() + this.cleats().size() + this.ladders().size()];
    }

    public Optional<BlockPos> post() {
        return lines().isEmpty() ? Optional.empty() : Optional.of(lines().get(0).dock());
    }

    private static List<Vec3> mirrored(double[][] stations) {
        ArrayList<Vec3> points = new ArrayList<>();

        for (int side : new int[]{-1, 1}) {
            for (double[] p : stations) {
                points.add(new Vec3(side * p[0] / 16.0, p[1] / 16.0, p[2] / 16.0));
            }
        }

        return List.copyOf(points);
    }

    public List<Vec3> cleats() {
        if (this.ship instanceof YblkRowboat small) {
            return small.sloop() ? SLOOP_CLEATS : List.of();
        } else if (this.ship instanceof FishingLaunch) {
            return LAUNCH_CLEATS;
        } else if (this.ship instanceof Brig) {
            return BRIG_CLEATS;
        } else {
            return this.ship instanceof Drakkar ? DRAKKAR_CLEATS : COASTER_CLEATS;
        }
    }

    public Vec3 cleat() {
        return this.cleats().get((Integer)this.ship.getEntityData().get(this.fairlead));
    }

    static Vec3 upperLanding(Entity hull, Vec3 base) {
        return hull instanceof Brig ? new Vec3(base.x, 4.275, -6.65)
            : new Vec3(base.x, Coaster.ROOF_HEIGHT + .035, -3.15);
    }

    public List<Vec3> ladders() {
        if (this.ship instanceof Brig) {
            // Keep the boarding ladder slots stable. The third ladder is bolted to the cabin front.
            return List.of(new Vec3(-3.70, -0.50, 1.0), new Vec3(3.70, -0.50, 1.0),
                new Vec3(-1.53125, 1.55, -5.875));
        } else {
            return this.ship instanceof Coaster
                ? List.of(new Vec3(-3.52, -0.22, 1.52), new Vec3(3.52, -0.22, 1.52), new Vec3(-1.53125, 1.925F, -2.48))
                : List.of();
        }
    }

    boolean isLadder(int slot) {
        return slot >= this.size() + this.cleats().size();
    }

    public int size() {
        return this.slots.size();
    }

    public boolean installed(int slot) {
        return !((ItemStack)this.ship.getEntityData().get(this.slots.get(slot))).isEmpty();
    }

    public Vec3 point(int slot) {
        if (this.isLadder(slot)) {
            return this.ladders().get(slot - this.size() - this.cleats().size());
        } else if (slot >= this.size()) {
            return this.cleats().get(slot - this.size());
        } else if (this.ship instanceof Coaster) {
            return new Vec3(slot == 0 ? -2.18 : 2.18, 2.01875F, 0.71875);
        } else if (this.ship instanceof Brig) {
            return new Vec3(slot < 3 ? -2.95 : 2.95, (slot % 3 == 0 ? 23 : 22) / 16.0, new double[]{-59.0, -12.0, 35.0}[slot % 3] / 16.0);
        } else {
            int row = slot % 5;
            return new Vec3(
                (slot < 5 ? -1 : 1) * new double[]{11.0, 13.0, 13.0, 13.0, 10.0}[row] * 1.5 / 16.0,
                0.97625F,
                new double[]{-30.0, -15.0, 2.0, 18.0, 32.0}[row] * 1.5 / 16.0
            );
        }
    }

    private Vec3 world(Vec3 local) {
        return this.ship.position().add(local.yRot(-this.ship.getYRot() * (float) (Math.PI / 180.0)));
    }

    public void tick() {
        if (!(this.ship.level() instanceof ServerLevel sea)) {
            return;
        }

        this.burnFuses(sea);
        if (!(this.ship instanceof Drakkar d && !d.ready())) {
            for (Line line : lines()) {
                if (sea.hasChunkAt(line.dock()) && !dock(sea, line.dock())) release(line, true);
            }

            for (int i = 0; i < this.points.length; i++) {
                if (!(this.ship instanceof Brig b && b.raider() && i < this.size())) {
                    CabinEntrance target = this.points[i];
                    if (target != null && !target.isRemoved()) {
                        target.followHardware(this.ship, this, i, this.point(i));
                    } else if (((EntityType)BuiltInRegistries.ENTITY_TYPE.get(CabinEntrance.ID)).create(sea) instanceof CabinEntrance created) {
                        created.followHardware(this.ship, this, i, this.point(i));
                        if (sea.addFreshEntity(created)) {
                            this.points[i] = created;
                        }
                    }
                }
            }
        }
    }

    private static boolean dock(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof CleatBlock || state.is(BlockTags.FENCES);
    }

    private static CompoundTag mooring(ItemStack stack) {
        var data=stack.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if(data==null)return null;
        var root=data.copyTag();
        return root.contains("yblk_ships:mooring")?root.getCompound("yblk_ships:mooring"):null;
    }

    public static InteractionResult tie(Player player, InteractionHand hand, BlockPos pos) {
        ItemStack lead = player.getItemInHand(hand);
        CompoundTag selected = mooring(lead);
        if (!lead.is(Items.LEAD) || selected == null || !dock(player.level(), pos)) {
            return InteractionResult.PASS;
        } else if (player.mayBuild() && !player.isSpectator()) {
            if (player.level() instanceof ServerLevel sea) {
                if (!selected.hasUUID("Ship") || !(sea.getEntity(selected.getUUID("Ship")) instanceof ShipHardware.Owner owner)) {
                    return InteractionResult.FAIL;
                }

                ShipHardware var12 = owner.hardware();
                int index = selected.getInt("Cleat");
                if (index < 0 || index >= var12.cleats().size()) {
                    return InteractionResult.FAIL;
                }

                double distance = var12.world(var12.cleats().get(index)).distanceTo(Vec3.atCenterOf(pos));
                if (distance > 12.0 || var12.equipment().contains("Line" + index) || !var12.ship.isAlive()) {
                    return InteractionResult.FAIL;
                }

                var12.attach(index, pos, Math.max(1, distance), player.getAbilities().instabuild);
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,lead,root->root.remove("yblk_ships:mooring"));
                if (!player.getAbilities().instabuild) {
                    lead.shrink(1);
                }
            }

            return InteractionResult.sidedSuccess(player.level().isClientSide);
        } else {
            return InteractionResult.FAIL;
        }
    }

    public Vec3 constrain(Vec3 motion) {
        Vec3 correction = Vec3.ZERO;
        int taut = 0;
        for (Line line : lines()) {
            Vec3 delta = world(cleats().get(line.index())).add(motion).subtract(Vec3.atCenterOf(line.dock()));
            double excess = delta.length() - line.length();
            if (excess <= 0) continue;
            Vec3 direction = delta.multiply(1,0,1).normalize();
            double pull = excess * .32 + Math.max(0, motion.dot(direction)) * .62;
            correction = correction.add(direction.scale(Math.min(.38, pull)));
            taut++;
        }
        return taut == 0 ? motion : motion.subtract(correction.scale(1.0 / taut));
    }

    private void release(Line line, boolean drop) {
        CompoundTag state = equipment().copy();
        state.remove("Line" + line.index());
        update(state);
        if (drop && line.paid()) ship.spawnAtLocation(Items.LEAD);
    }

    public int selectedCleat(ItemStack stack) {
        CompoundTag tag = mooring(stack);
        if (stack.is(Items.LEAD) && tag != null && tag.hasUUID("Ship") && tag.getUUID("Ship").equals(this.ship.getUUID())) {
            int index = tag.getInt("Cleat");
            return index >= 0 && index < this.cleats().size() ? index : -1;
        } else {
            return -1;
        }
    }

    public InteractionResult useAimedCleat(Player player, InteractionHand hand) {
        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(player.getAbilities().instabuild ? 5.0 : 4.5));
        int best = -1;
        double distance = Double.MAX_VALUE;

        for (int i = 0; i < this.cleats().size(); i++) {
            Vec3 at = this.world(this.cleats().get(i));
            Optional<Vec3> hit = new AABB(at, at.add(0.0, 0.18, 0.0)).inflate(0.32).clip(eye, end);
            if (hit.isPresent() && hit.get().distanceToSqr(eye) < distance && HullSight.clear(ship,eye,at.add(0,.1,0),false)) {
                best = i;
                distance = hit.get().distanceToSqr(eye);
            }
        }

        if (best < 0) {
            return InteractionResult.PASS;
        } else {
            return this.ship.level().isClientSide ? InteractionResult.SUCCESS : this.use(this.size() + best, player, hand);
        }
    }

    boolean detach(int slot, Player player) {
        if (!player.mayBuild() || player.isSpectator() || !installed(slot)) return false;
        boolean cannon = cannonSlot(slot);
        EntityDataAccessor<ItemStack> key = slots.get(slot);
        if (cannon) {
            if (this.loaded(slot)) {
                this.ship.spawnAtLocation(this.roundItem());
            }

            if (this.powder(slot) > 0) {
                this.ship.spawnAtLocation(new ItemStack(Items.GUNPOWDER, this.powder(slot)));
            }

            this.writeGun(slot, 0);
        }

        ItemStack removed = ((ItemStack)this.ship.getEntityData().get(key)).copy();
        this.ship.getEntityData().set(key, ItemStack.EMPTY);
        if (ship instanceof Drakkar d) d.limitHullDamage();
        if (!player.getInventory().add(removed)) {
            player.drop(removed, false);
        }
        return true;
    }

    public InteractionResult use(int slot, Player player, InteractionHand hand) {
        if (this.isLadder(slot)) {
            if (!player.isSpectator() && !player.isPassenger()) {
                Vec3 base = this.point(slot);
                if (base.y > 1.0 && (ship instanceof Coaster || ship instanceof Brig)) {
                    Vec3 top=upperLanding(ship,base);
                    Vec3 bottom=ship instanceof Brig brig
                        ? new Vec3(base.x, brig.deckHeight(-5.45) + .035, -5.45)
                        : new Vec3(base.x, ((Coaster)ship).floorHeight(-2.2) + .035, -2.2);
                    Vec3 landing = world(player.getY() >= ship.getY() + top.y - .335 ? bottom : top);
                    player.teleportTo(landing.x, landing.y, landing.z);
                    player.fallDistance = 0;
                } else if (points[slot] != null) {
                    points[slot].climb(player);
                }
                return InteractionResult.CONSUME;
            } else {
                return InteractionResult.PASS;
            }
        } else if (player.mayBuild() && !player.isSpectator()) {
            ItemStack held = player.getItemInHand(hand);
            if (slot >= this.size()) {
                Line tied = lines().stream().filter(l -> l.index() == slot - size()).findFirst().orElse(null);
                if (tied != null && held.is(Items.STRING)) {
                    if (!ship.level().isClientSide) {
                        double adjusted=Mth.clamp(tied.length()+(player.isShiftKeyDown() ? -.5 : .5),1,12);
                        attach(tied.index(),tied.dock(),adjusted,!tied.paid());
                        player.displayClientMessage(Component.translatable("view.yblk_ships.length",String.format(java.util.Locale.ROOT,"%.1f",adjusted)),true);
                    }
                    return InteractionResult.sidedSuccess(ship.level().isClientSide);
                }
                if (tied != null && (held.isEmpty() || held.is(Items.LEAD))) {
                    release(tied, !player.getAbilities().instabuild);
                } else {
                    if (!held.is(Items.LEAD)) {
                        return InteractionResult.PASS;
                    }

                    CompoundTag mooring=new CompoundTag();
                mooring.putInt("Cleat",slot-this.size());
                mooring.putUUID("Ship",this.ship.getUUID());
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,held,root->root.put("yblk_ships:mooring",mooring));
                    player.displayClientMessage(Component.translatable("message.yblk_ships.tie_to_cleat"), true);
                }
            } else {
                boolean cannon = this.ship instanceof Brig || this.ship instanceof Coaster;
                EntityDataAccessor<ItemStack> key = this.slots.get(slot);
                Item expected = cannon ? (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannon")) : Items.SHIELD;
                if (cannon && !installed(slot) && held.isEmpty()) {
                    boolean seated = ship instanceof Brig b ? b.boardGun(player, slot) : ((Coaster) ship).boardGun(player, slot);
                    return seated ? InteractionResult.CONSUME : InteractionResult.PASS;
                }
                if (!this.installed(slot) && held.is(expected)) {
                    if (cannon && (ship instanceof Brig b ? b.seatsOccupied(slot) : ((Coaster)ship).seatsOccupied(slot)))
                        return InteractionResult.FAIL;
                    this.ship.getEntityData().set(key, held.copyWithCount(1));
                    if (!player.getAbilities().instabuild) {
                        held.shrink(1);
                    }
                } else if (this.installed(slot) && player.isSecondaryUseActive() && held.getItem() instanceof AxeItem) {
                    detach(slot, player);
                } else {
                    if (!cannon || !this.installed(slot)) {
                        return InteractionResult.PASS;
                    }

                    if (held.isEmpty()) {
                        if (this.ship.getControllingPassenger() == player) {
                            return InteractionResult.PASS;
                        }

                        this.seatGunner(player, slot);
                    } else if (held.is(Items.GUNPOWDER) && this.powder(slot) < 3) {
                        this.setPowder(slot, this.powder(slot) + 1);
                        if (!player.getAbilities().instabuild) {
                            held.shrink(1);
                        }

                        player.swing(hand, true);
                        this.showArc(slot, player);
                    } else if (held.is(this.roundItem()) && !this.loaded(slot)) {
                        DeckWork.begin(player, hand, false);
                        this.gunState(slot, this.elevation(slot), true);
                        if (!player.getAbilities().instabuild) {
                            held.shrink(1);
                        }

                        this.ship.playSound(SoundEvents.IRON_TRAPDOOR_CLOSE, 0.65F, 0.7F);
                    } else if (held.is(Items.FLINT_AND_STEEL)) {
                        if (!this.loaded(slot)) {
                            return InteractionResult.PASS;
                        }

                        if (!this.ignite(slot, player, hand)) {
                            return InteractionResult.FAIL;
                        }
                    } else {
                        return InteractionResult.PASS;
                    }
                }
            }

            return InteractionResult.CONSUME;
        } else {
            return InteractionResult.PASS;
        }
    }

    public Vec3 muzzle(int slot, Vec3 direction) {
        return this.world(this.point(slot)).add(0.0, 0.4375, 0.0).add(direction);
    }

    private Item roundItem() {
        return (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannonball"));
    }

    private int gun(int slot) {
        return ((WoodenShip)this.ship).gunSettings().getInt(Integer.toString(slot));
    }

    public int powder(int slot) {
        return this.gun(slot) >>> 9 & 3;
    }

    public float shotSpeed(int slot) {
        return launchSpeed(this.powder(slot));
    }

    public interface FieldCharge {
        int powder();
        int cooldown();
        float savedYaw();
    }

    public int cooldown(int slot) {
        long until = ((WoodenShip)ship).gunSettings().getLong("Ready" + slot);
        return (int)Mth.clamp(until - ship.level().getGameTime(), 0L, (long)COOLDOWN_TICKS);
    }

    public static float launchSpeed(int powder) {
        return 1.38F + .21F * Mth.clamp(powder,0,3);
    }

    private void setPowder(int slot, int amount) {
        this.writeGun(slot, this.gun(slot) & ~0x600 | (amount & 3) << 9);
    }

    private void showArc(int slot, Player player) {
        if (player instanceof ServerPlayer viewer && this.ship.level() instanceof ServerLevel sea) {
            List<Vec3> arc = new ArrayList<>();
            this.sampleFlight(this.muzzle(slot, this.aimDirection(slot)), this.aimDirection(slot).scale(this.shotSpeed(slot)), arc, false);

            for (int i = 1; i < arc.size(); i += 2) {
                Vec3 point = arc.get(i);
                sea.sendParticles(viewer, ParticleTypes.END_ROD, false, point.x, point.y, point.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
        }
    }

    public boolean loaded(int slot) {
        return (this.gun(slot) & 256) != 0;
    }

    public int elevation(int slot) {
        return (byte)this.gun(slot);
    }

    public int traverse(int slot) {
        return (byte)(this.gun(slot) >> 11);
    }

    public Entity vessel() {
        return this.ship;
    }

    public Vec3 worldPoint(int slot) {
        return this.world(this.point(slot));
    }

    public boolean cannonSlot(int slot) {
        return (this.ship instanceof Brig || this.ship instanceof Coaster) && slot >= 0 && slot < this.size() && this.installed(slot);
    }

    public float restYaw(int slot) {
        return this.ship.getYRot() + (this.point(slot).x < 0.0 ? 90.0F : -90.0F);
    }

    public Vec3 aimDirection(int slot) {
        return this.aimDirection(slot, this.ship.getYRot(), this.elevation(slot), this.traverse(slot));
    }

    public Vec3 aimDirection(int slot, float shipYaw, float elevation, float traverse) {
        float yaw = shipYaw + (this.point(slot).x < 0.0 ? 90.0F : -90.0F) + traverse;
        return Vec3.directionFromRotation(-elevation, yaw);
    }

    public Vec3 muzzleAt(int slot, Vec3 direction, Vec3 shipPos, float shipYaw) {
        return shipPos.add(this.point(slot).yRot(-shipYaw * (float) (Math.PI / 180.0))).add(0.0, 0.4375, 0.0).add(direction);
    }

    public HullStrike.Hit sampleFlight(Vec3 start, Vec3 velocity, List<Vec3> points, boolean hulls) {
        points.clear();
        points.add(start);
        Vec3 point = start;
        Vec3 speed = velocity;
        Level level = this.ship.level();

        for (int tick = 0; tick < 100 && speed.lengthSqr() > 1.0E-4; tick++) {
            Vec3 next = point.add(speed);
            var block = level.clip(new ClipContext(point, next, Block.COLLIDER, Fluid.NONE, this.ship));
            Vec3 limit = block.getType() == Type.MISS ? next : block.getLocation();
            if (hulls) {
                HullStrike.Hit struck = HullStrike.clip(level, point, limit, this.ship);
                if (struck != null) {
                    points.add(struck.point());
                    return struck;
                }
            }

            if (block.getType() != Type.MISS) {
                points.add(block.getLocation());
                return null;
            }

            points.add(next);
            point = next;
            speed = this.step(speed);
        }
        return null;
    }

    public void gunCommand(Player player, int slot, int action, int elevation, int traverse, int powderDelta) {
        if (action == LEAVE_SEAT) {
            if (player != null && !player.level().isClientSide && player.getVehicle() == ship
                    && ship.getControllingPassenger() != player) player.stopRiding();
            return;
        }
        if (player == null || player.level().isClientSide || !player.mayBuild() || player.isSpectator() || !this.cannonSlot(slot)) {
            return;
        }

        if (player.distanceToSqr(this.worldPoint(slot)) > 100.0) {
            return;
        }

        switch (action) {
            case GUN_AIM -> this.aim(slot, elevation, traverse);
            case GUN_FIRE -> {
                if (!this.loaded(slot)) {
                    player.displayClientMessage(Component.translatable("ship.yblk_ships.gun_need_ball"), true);
                } else {
                    this.ignite(slot, player, null);
                }
            }
            case GUN_POWDER -> this.scrollPowder(player, slot, Mth.clamp(powderDelta, -3, 3));
            default -> {
            }
        }
    }

    private void seatGunner(Player player, int slot) {
        if (!(player instanceof ServerPlayer server) || server.connection == null || player.getVehicle() == this.ship) {
            return;
        }

        boolean mounted = ship instanceof Brig brig ? brig.boardGun(player, slot)
            : ship instanceof Coaster coaster && coaster.boardGun(player, slot);
        if (mounted) {
            player.setYRot(restYaw(slot) + traverse(slot));
            player.setYHeadRot(player.getYRot());
            player.setXRot(-elevation(slot));
        }
    }

    private void aim(int slot, int elevation, int traverse) {
        elevation = Mth.clamp(elevation, ELEVATION_MIN, ELEVATION_MAX);
        traverse = Mth.clamp(traverse, -TRAVERSE_LIMIT, TRAVERSE_LIMIT);
        int gun = this.gun(slot);
        this.writeGun(slot, (gun & 0x600) | (gun & 256) | (elevation & 0xFF) | ((traverse & 0xFF) << 11));
    }

    public double wickFraction(int slot, float partial) {
        if (!(ship instanceof WoodenShip hull) || !loaded(slot)) return 0;
        long remaining = hull.gunSettings().getLong("Wick" + slot) - ship.level().getGameTime();
        return Mth.clamp((remaining - partial) / FUSE_TICKS, 0F, 1F);
    }

    /** Use the installed stations, existing cooldowns and real inventory of the ship. */
    boolean volley(WoodenShip other, net.minecraft.world.entity.Mob sailor) {
        for(int i=0;i<size();i++) {
            if(!cannonSlot(i) || cooldown(i)>0 || fuse[i]>0)continue;
            Vec3 delta=other.position().subtract(worldPoint(i));
            double distance=delta.horizontalDistance();
            float turn=Mth.wrapDegrees((float)Math.toDegrees(Math.atan2(-delta.x,delta.z))-restYaw(i));
            if(Math.abs(turn)>TRAVERSE_LIMIT || distance<7 || distance>44)continue;
            if(!loaded(i)) {
                if(sailor.getOffhandItem().is(roundItem()))sailor.getOffhandItem().shrink(1);
                else if(!(ship instanceof Brig b && b.weatherDeck().takeRound(roundItem()))
                        && !(ship instanceof Coaster c && c.takeRound(roundItem())))continue;
                gunState(i,0,true);
            }
            float elevation=(float)Math.toDegrees(Math.atan2(delta.y+.70+.0064*distance*distance,distance));
            aim(i,Math.round(elevation),Math.round(turn));
            if(crewShot(i,sailor))return true;
        }
        return false;
    }

    boolean crewShot(int slot,net.minecraft.world.entity.Mob crew) {
        if(crew.getVehicle()!=ship || !cannonSlot(slot) || !ignite(slot,crew,null))return false;
        crew.swing(InteractionHand.MAIN_HAND,true);
        return true;
    }

    private boolean ignite(int slot, LivingEntity player, InteractionHand hand) {
        if (!this.loaded(slot) || this.fuse[slot] > 0 || cooldown(slot) > 0 || !(this.ship.level() instanceof ServerLevel)) {
            return false;
        }

        this.fuse[slot] = FUSE_TICKS;
        WoodenShip hull = (WoodenShip)ship;
        CompoundTag settings = hull.gunSettings().copy();
        settings.putLong("Wick" + slot, ship.level().getGameTime() + FUSE_TICKS);
        hull.setGunSettings(settings);
        this.gunner[slot] = player;
        this.ship.playSound(SoundEvents.TNT_PRIMED, 1.0F, 0.9F);
        if (hand != null) {
            player.getItemInHand(hand).hurtAndBreak(1, player, net.minecraft.world.entity.LivingEntity.getSlotForHand(hand));
        }

        return true;
    }

    private void burnFuses(ServerLevel sea) {
        for (int slot = 0; slot < this.fuse.length; slot++) {
            if (this.fuse[slot] <= 0) {
                continue;
            }

            if (!this.cannonSlot(slot) || !this.loaded(slot)) {
                this.fuse[slot] = 0;
                this.gunner[slot] = null;
                continue;
            }

            ShotEffects.spark(sea, worldPoint(slot).add(0, .4375, 0), aimDirection(slot), fuse[slot]);
            if (--this.fuse[slot] == 0) {
                this.discharge(slot, sea);
            }
        }
    }

    private void discharge(int slot, ServerLevel sea) {
        LivingEntity player = this.gunner[slot];
        this.gunner[slot] = null;
        if (!(((EntityType)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannonball"))).create(sea) instanceof Projectile round)) {
            return;
        }

        Vec3 direction = this.aimDirection(slot);
        round.setOwner(player);
        if (round instanceof com.yab1oko.yblkships.physics.HullImpact impact) impact.launchedFrom(ship);
        round.setPos(this.muzzle(slot, direction));
        round.shoot(direction.x, direction.y, direction.z, this.shotSpeed(slot), 0.0F);
        if (!sea.addFreshEntity(round)) {
            return;
        }

        ShotEffects.flash(sea, round.position(), direction);
        WoodenShip hull = (WoodenShip)ship;
        CompoundTag settings = hull.gunSettings().copy();
        settings.putLong("Ready" + slot, sea.getGameTime() + COOLDOWN_TICKS);
        settings.putInt(Integer.toString(slot), gun(slot) & ~0x700);
        hull.setGunSettings(settings);
    }

    private void scrollPowder(Player player, int slot, int delta) {
        if (delta == 0) {
            return;
        }

        int current = this.powder(slot);
        if (delta > 0) {
            int room = 3 - current;
            int taken = room <= 0 ? 0 : takePowder(player, Math.min(delta, room));
            if (taken == 0 && room > 0) {
                player.displayClientMessage(Component.translatable("ship.yblk_ships.gun_need_powder"), true);
            } else if (taken > 0) {
                this.setPowder(slot, current + taken);
            }
        } else {
            int returned = Math.min(-delta, current);
            this.setPowder(slot, current - returned);
            if (returned > 0 && !player.getAbilities().instabuild) {
                ItemStack back = new ItemStack(Items.GUNPOWDER, returned);
                if (!player.getInventory().add(back)) {
                    player.drop(back, false);
                }
            }
        }
    }

    public static int takePowder(Player player, int amount) {
        if (amount <= 0) {
            return 0;
        }

        if (player.getAbilities().instabuild) {
            return amount;
        }

        int left = amount;
        var inventory = player.getInventory();

        for (int i = 0; i < inventory.getContainerSize() && left > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.is(Items.GUNPOWDER)) {
                continue;
            }

            int take = Math.min(left, stack.getCount());
            stack.shrink(take);
            left -= take;
        }

        return amount - left;
    }

    private Vec3 step(Vec3 velocity) {
        if (!(this.flight instanceof Entity)) {
            Entity created = ((EntityType)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannonball"))).create(this.ship.level());
            if (created instanceof HullImpact impact) {
                this.flight = impact;
            }
        }

        return this.flight == null ? velocity.scale(0.99).add(0.0, -0.03, 0.0) : this.flight.nextAirVelocity(velocity);
    }

    private void writeGun(int slot, int state) {
        WoodenShip hull = (WoodenShip)this.ship;
        CompoundTag tag = hull.gunSettings().copy();
        tag.putInt(Integer.toString(slot), state);
        hull.setGunSettings(tag);
    }

    private void gunState(int slot, int angle, boolean loaded) {
        this.writeGun(slot, this.gun(slot) & -512 | angle & 0xFF | (loaded ? 256 : 0));
    }

    public void save(CompoundTag tag) {
        CompoundTag fittings = new CompoundTag();

        for (int i = 0; i < this.slots.size(); i++) {
            if (this.installed(i)) {
                fittings.put("Slot" + i, ((ItemStack)this.ship.getEntityData().get(this.slots.get(i))).saveOptional(ship.registryAccess()));
            }
        }

        fittings.put("Equipment", equipment().copy());
        fittings.putInt("Cleat", ship.getEntityData().get(fairlead));
        tag.put("ShipHardware", fittings);
    }

    public void load(CompoundTag tag) {
        CompoundTag data = tag.getCompound("ShipHardware");

        for (int i = 0; i < this.slots.size(); i++) {
            ItemStack stack = com.yab1oko.yblkships.ShipStacks.read(ship.registryAccess(), data.getCompound("Slot" + i));
            if (!tag.contains("ShipHardware") && this.ship instanceof Drakkar
                    && (tag.getInt("BuildStage") >= 6 || tag.getInt("BuildStage") == 5 && i < tag.getInt("BuildCount"))) {
                stack = new ItemStack(Items.SHIELD);
            }
            this.ship.getEntityData().set(this.slots.get(i), stack);
        }

        int index = Mth.clamp(data.getInt("Cleat"), 0, Math.max(0, cleats().size()-1));
        ship.getEntityData().set(fairlead, index);
        update(data.getCompound("Equipment").copy());
        if (!data.contains("Equipment") && !cleats().isEmpty() && data.contains("Post", 4))
            attach(index, BlockPos.of(data.getLong("Post")), data.getDouble("Length"), false);
    }

    public void drop() {
        WreckChest.scatter(ship);
        var gear=new net.minecraft.world.SimpleContainer(27);
        // Keep fittings together. Installed slots, loaded rounds and lines can all be
        // present on the same vessel, so flush a full crate before accepting more.
        java.util.function.Consumer<ItemStack> pack = stack -> {
            if(stack.isEmpty())return;
            ItemStack extra=gear.addItem(stack.copy());
            if(!extra.isEmpty()) {
                WreckChest.salvageHold(ship,gear);
                gear.setItem(0,extra);
            }
        };
        for(Line line:lines()) {
            if(line.paid())pack.accept(new ItemStack(Items.LEAD));
            release(line,false);
        }
        Rigging.pack(this,pack);
        if(ship instanceof WoodenShip vessel) {
            pack.accept(vessel.flag(false));
            pack.accept(vessel.flag(true));
        }
        if(ship instanceof Coaster coaster)pack.accept(coaster.bed());
        if(ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat)pack.accept(boat.flag());
        for(int i=0;i<slots.size();i++) {
            if(loaded(i))pack.accept(new ItemStack(roundItem()));
            var slot=slots.get(i);
            pack.accept(ship.getEntityData().get(slot));
            ship.getEntityData().set(slot,ItemStack.EMPTY);
        }
        WreckChest.salvageHold(ship,gear);
    }

    public interface Owner {
        ShipHardware hardware();
    }
}
