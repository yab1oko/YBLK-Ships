package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.client.CabinDoorReach;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import com.yab1oko.yblkships.shipyard.DeckWork;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

public final class CabinEntrance extends Entity {
    public static final ResourceLocation ID = new ResourceLocation("yblk_ships", "cabin_entrance");
    private Coaster ship;
    private Entity deckOwner;

    public static CabinEntrance workSite(Entity owner, CabinEntrance old) {
        if (!(owner.level() instanceof ServerLevel world)) return null;
        Vec3 point = com.yab1oko.yblkships.shipyard.WorkPoint.offset(owner);
        if (point == null) {
            if (old != null) old.discard();
            return null;
        }
        boolean create = old == null || old.isRemoved();
        if (create) old = (CabinEntrance)BuiltInRegistries.ENTITY_TYPE.get(ID).create(world);
        if (old == null) return null;
        old.deckOwner = owner;
        old.entityData.set(ROLE, 180);
        old.attach(owner, point.add(0, -0.08, 0));
        return create && !world.addFreshEntity(old) ? null : old;
    }
    private WeatherDeck weather;
    private int deckSlot;
    private Brig brig;
    private ShipHardware hardware;
    private static final EntityDataAccessor<Integer> PARENT = SynchedEntityData.defineId(CabinEntrance.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Vector3f> OFFSET = SynchedEntityData.defineId(CabinEntrance.class, EntityDataSerializers.VECTOR3);
    private DeckSeats seats;
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(CabinEntrance.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> EMPTY = SynchedEntityData.defineId(CabinEntrance.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> CAN_BERTH = SynchedEntityData.defineId(CabinEntrance.class, EntityDataSerializers.BOOLEAN);

    void followHardware(Entity hull, ShipHardware fittings, int slot, Vec3 position) {
        this.deckOwner = hull;
        this.hardware = fittings;
        this.deckSlot = slot;
        this.entityData
            .set(
                ROLE,
                fittings.isLadder(slot)
                    ? (position.y > 1.0 ? 121 : 120)
                    : (slot >= fittings.size() ? 119 : (!(hull instanceof Brig) && !(hull instanceof Coaster) ? 100 + slot : 130 + slot))
            );
        this.entityData.set(EMPTY, slot < fittings.size() && !fittings.installed(slot));
        this.attach(hull, position);
    }

    private void attach(Entity parent, Vec3 offset) {
        if (entityData.get(PARENT) != parent.getId()) entityData.set(PARENT, parent.getId());
        Vector3f old = entityData.get(OFFSET);
        if (old.x != (float)offset.x || old.y != (float)offset.y || old.z != (float)offset.z)
            entityData.set(OFFSET, offset.toVector3f());
        align(parent, offset.x, offset.y, offset.z);
    }

    private void align(Entity parent, double x, double y, double z) {
        float angle = -parent.getYRot() * Mth.DEG_TO_RAD;
        double sin = Mth.sin(angle), cos = Mth.cos(angle);
        double px = parent.getX()+x*cos+z*sin, py = parent.getY()+y, pz = parent.getZ()+z*cos-x*sin;
        if (px != getX() || py != getY() || pz != getZ()) setPos(px, py, pz);
    }

    private void alignClient() {
        Entity parent = this.level().getEntity((Integer)this.entityData.get(PARENT));
        if (parent != null) {
            Vector3f offset = entityData.get(OFFSET);
            align(parent, offset.x, offset.y, offset.z);
            float angle = -parent.yRotO * Mth.DEG_TO_RAD;
            double sin = Mth.sin(angle), cos = Mth.cos(angle);
            this.xo = this.xOld = parent.xo + offset.x*cos + offset.z*sin;
            this.yo = this.yOld = parent.yo + offset.y;
            this.zo = this.zOld = parent.zo + offset.z*cos - offset.x*sin;
        }
    }

    public void lerpTo(double x, double y, double z, float yRot, float xRot, int lerpSteps, boolean teleport) {
        if (this.level().isClientSide && this.level().getEntity((Integer)this.entityData.get(PARENT)) != null) {
            this.alignClient();
        } else {
            super.lerpTo(x, y, z, yRot, xRot, lerpSteps, teleport);
        }
    }

    static CabinEntrance seat(ServerLevel level, Entity hull, DeckSeats seats, CabinEntrance current, int index, Vec3 local) {
        boolean create = current == null || current.isRemoved();
        if (create) {
            current = (CabinEntrance)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(ID)).create(level);
        }

        if (current == null) {
            return null;
        } else {
            current.deckOwner = hull;
            current.seats = seats;
            current.entityData.set(ROLE, 90 + index);
            if (hull instanceof Drakkar d && index >= 60 && index < 64) {
                current.entityData.set(EMPTY, d.fitting(index - 60).isEmpty());
            }

            current.attach(hull, local);
            return create && !level.addFreshEntity(current) ? null : current;
        }
    }

    public static CabinEntrance smallCraft(ServerLevel level, YblkRowboat hull, CabinEntrance current, int slot) {
        boolean create = current == null || current.isRemoved();
        if (create) {
            current = (CabinEntrance)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(ID)).create(level);
        }

        if (current == null) {
            return null;
        } else {
            current.deckOwner = hull;
            current.entityData.set(ROLE, 200 + slot);
            current.entityData.set(EMPTY, slot > 0 && slot < hull.bayCount() && hull.fitting(slot).isEmpty());
            current.attach(hull, hull.point(slot));
            return create && !level.addFreshEntity(current) ? null : current;
        }
    }

    static CabinEntrance keel(ServerLevel level, Coaster hull, CabinEntrance current, Vec3 local) {
        return seat(level, hull, null, current, 70, local);
    }

    // Keep vanilla's interaction range check local to the bow and stern.
    // These anchors never intercept ordinary clicks or attacks.
    public boolean paintAnchor() { return role() == 182 || role() == 183; }

    void followBrig(Brig b, int i) {
        this.brig = b;
        this.deckOwner = b;
        if (i != 0) {
            entityData.set(ROLE, 181 + i);
            attach(b, new Vec3(0, .6, i == 1 ? -8.65 : 8.8));
            return;
        }
        this.entityData.set(ROLE, 30);
        Vec3 p = new Vec3(b.doorOpen() ? 1.82 : 1.25, 1.75, b.doorOpen() ? -5.72 : -6.28);
        this.attach(b, p);
    }

    void followDeck(Entity owner, WeatherDeck deck, int slot) {
        this.deckOwner = owner;
        this.weather = deck;
        this.deckSlot = slot;
        this.entityData.set(ROLE, slot < 6 ? 16 + slot : 40 + slot);
        this.entityData.set(EMPTY, deck.fitting(slot).isEmpty());
        this.entityData.set(CAN_BERTH, slot == 19 && owner instanceof Brig b && !b.raider());
        this.attach(owner, deck.point(slot));
    }

    public boolean showsSlot(Player player) {
        if (this.role() != 0 && (Boolean)this.entityData.get(EMPTY)) {
            ItemStack held = player.getMainHandItem();
            if (this.role() >= 200) {
                return ShipFittings.supported(held);
            } else if (this.role() >= 150 && this.role() < 154) {
                return ShipStations.accepts(held);
            } else if (this.role() >= 130) {
                return held.is((Item)BuiltInRegistries.ITEM.get(new ResourceLocation("yblk_ships", "cannon")));
            } else if (this.role() >= 100) {
                return held.is(Items.SHIELD);
            } else {
                return held.getItem() instanceof BedItem ? (Boolean)this.entityData.get(CAN_BERTH) : held.isEmpty() || ShipStations.accepts(held);
            }
        } else {
            return false;
        }
    }

    public int hintIcon(Player player) {
        if (role() != ChartCourse.ROLE && role() != 180 && HullLivery.tool(player.getMainHandItem()))
            return HullLivery.hint(hull(), player);
        if (role() == 0 || role() == 30)
            return hull() instanceof Brig b && b.doorOpen() || hull() instanceof Coaster c && c.doorOpen() ? 33 : 32;
        if (role() == ChartCourse.ROLE) return 31;
        var held = player.getMainHandItem();
        if (player.isPassenger() && (role() == 90 || role() == 200)) return -1;
        if (role() >= 130 && role() < 150) return !entityData.get(EMPTY) || showsSlot(player) ? 12 : held.isEmpty() && !player.isPassenger() ? 4 : -1;
        if ((role() == 95 || role() == 99) && held.getItem() instanceof net.minecraft.world.item.BannerItem) return 10;
        if (role() == 120 || role() == 121) return 3;
        if (role() == 95 && held.isEmpty() && level().getEntity(entityData.get(PARENT)) instanceof FishingLaunch boat)
            return boat.fold(1) > .5F ? 15 : 18;
        if (role() >= 200 && level().getEntity(entityData.get(PARENT)) instanceof YblkRowboat craft) {
            int slot = role() - 200;
            if (slot == 0) return 0;
            if (slot == craft.bayCount()+2) return craft.anchored() ? 17 : 9;
            if (slot == craft.bayCount() && held.getItem() instanceof net.minecraft.world.item.BannerItem) return 10;
            if (slot >= craft.bayCount()) return SailOrder.icon(craft, slot > craft.bayCount());
            if (!craft.fitting(slot).isEmpty()) return 1;
            return player.getMainHandItem().isEmpty() || showsSlot(player) ? 1 : -1;
        }
        if (this.role() == 99) {
            return held.isEmpty() ? SailOrder.icon(hull(), true) : -1;
        } else if (this.role() == 98) {
            return 1;
        } else if (this.role() == 96) {
            return 11;
        } else if (this.role() == 97) {
            return anchorDown() ? 17 : 9;
        } else if (this.role() == 119) {
            return 14;
        } else if (this.role() >= 90 && this.role() <= 95 && player.getMainHandItem().isEmpty()) {
            return this.role() == 90 ? 0 : (this.role() == 95 ? SailOrder.icon(hull(), false) : 4);
        } else {
            return this.showsSlot(player) ? 1 : -1;
        }
    }

    public static CabinEntrance ladderAt(Player player) {
        return ladderAt(player, null);
    }

    public static CabinEntrance ladderAt(Player player, Entity deck) {
        if (!player.isPassenger() && !player.isSpectator() && !player.getAbilities().flying) {
            for (CabinEntrance part : player.level()
                .getEntitiesOfClass(
                    CabinEntrance.class,
                    player.getBoundingBox().inflate(0.34),
                    partx -> (partx.role() == 120 || partx.role() == 121) && (deck == null || partx.belongsTo(deck))
                )) {
                Vec3 top = part.ladderLanding();
                if (top != null && player.getY() < top.y + (part.role() == 120 ? 0.26 : -0.06)) {
                    return part;
                }
            }

            return null;
        } else {
            return null;
        }
    }

    private Vec3 ladderLanding() {
        Entity hull = this.level().isClientSide ? this.level().getEntity((Integer)this.entityData.get(PARENT)) : this.deckOwner;
        if (hull instanceof ShipHardware.Owner && hull.isAlive()) {
            Vec3 local = new Vec3((Vector3f)this.entityData.get(OFFSET));
            double floor = hull instanceof Brig b ? b.deckHeight(local.z) : ((Coaster)hull).floorHeight(local.z);
            double inward = Math.copySign(hull instanceof Brig ? 2.30 : 1.85, local.x);
            Vec3 landing = this.role() == 121 ? ShipHardware.upperLanding(hull,local) : new Vec3(inward, floor + 0.025, local.z);
            return hull.position().add(landing.yRot(-hull.getYRot() * (float) (Math.PI / 180.0)));
        } else {
            return null;
        }
    }

    public void continueBoarding(Player player, boolean forward) {
        if (player.zza < -.01F || player.isShiftKeyDown()) {
            boardingUntil=0;
            return;
        }
        if ((forward || boarding(player)) && !climb(player)) boardingUntil=0;
    }

    public boolean climb(Player player) {
        Vec3 top = this.ladderLanding();
        if (top != null && !player.isShiftKeyDown() && !(player.getY() >= top.y + (this.role() == 120 ? 0.26 : -0.06))) {
            Entity hull = this.level().isClientSide ? this.level().getEntity((Integer)this.entityData.get(PARENT)) : this.deckOwner;
            if (this.role() == 120) {
                Vec3 local = new Vec3((Vector3f)this.entityData.get(OFFSET));
                double dy = top.y - player.getY();
                Vec3 facing = player.getLookAngle().yRot(hull.getYRot() * (float) (Math.PI / 180.0));
                boolean descending = !boarding(player) && (hull instanceof Coaster || hull instanceof Brig) && dy < .35 && player.zza > 0.01 && Math.signum(local.x) * facing.x > 0.25;
                if (!boarding(player) && dy > .35 && Math.signum(local.x) * facing.x > .70 && player.zza > 0.0F) {
                    return false;
                } else {
                    Vec3 rung = hull.position().add(new Vec3(local.x, 0, local.z).yRot(-hull.getYRot() * Mth.DEG_TO_RAD));
                    Vec3 drift = hull.level().isClientSide() ? hull.position().subtract(hull.xo, hull.yo, hull.zo) : hull.getDeltaMovement();
                    // Step over the rail in small increments, including the final move inboard.
                    // Clear the bulwark before the horizontal step so gravity cannot pull us back outside.
                    Vec3 target = !descending && dy <= .06 ? top : rung;
                    Vec3 offset = target.subtract(player.position()).multiply(1, 0, 1);
                    if (!descending && dy <= .06) {
                        Vec3 feet = player.position().subtract(hull.position()).yRot(hull.getYRot() * Mth.DEG_TO_RAD);
                        if (hull instanceof Brig b ? b.onDeck(feet) : ((Coaster)hull).onWalkableDeck(feet)) return false;
                    }
                    Vec3 step = offset.scale(Math.min(1, .17 / Math.max(.001, offset.length())));
                    double rise = descending ? -.15 : Mth.clamp(dy, -.08, .18);
                    player.setDeltaMovement(step.x + drift.x, rise + drift.y, step.z + drift.z);
                    player.fallDistance = 0;
                    return true;
                }
            } else if (this.role() == 121 && player.getLookAngle().yRot(hull.getYRot() * (float) (Math.PI / 180.0)).z > -0.12) {
                return false;
            } else {
                if (player.getY() >= top.y - 0.3) {
                    player.setPos(top);
                    player.setDeltaMovement(Vec3.ZERO);
                } else if (player.getY() < top.y) {
                    Vec3 velocity = player.getDeltaMovement();
                    player.setDeltaMovement(hull.getDeltaMovement().x + velocity.x * 0.35, 0.23, hull.getDeltaMovement().z + velocity.z * 0.35);
                }

                player.fallDistance = 0.0F;
                return true;
            }
        } else {
            return false;
        }
    }

    public Entity workOwner() {
        return role() == 180 ? level().getEntity(entityData.get(PARENT)) : null;
    }

    public boolean belongsTo(Entity hull) {
        return hull != null && (Integer)this.entityData.get(PARENT) == hull.getId();
    }

    public boolean anchorDown() {
        Entity parent = this.level().getEntity((Integer)this.entityData.get(PARENT));
        return parent instanceof YblkRowboat boat && boat.anchored() || parent instanceof Coaster c && c.anchored() || parent instanceof Brig b && b.anchored() || parent instanceof Drakkar d && d.anchored();
    }

    public int role() {
        return (Integer)this.entityData.get(ROLE);
    }

    public Entity hull() {
        return this.level().getEntity((Integer)this.entityData.get(PARENT));
    }

    public EntityDimensions getDimensions(Pose pose) {
        int id = role();
        if (paintAnchor()) return EntityDimensions.fixed(4.6F, 2.2F);
        if (id == 0 || id == 30) return EntityDimensions.fixed(1.14F, 2.36F);
        if (hull() instanceof Drakkar) {
            if (id == 90) return EntityDimensions.fixed(.43F,.36F);
            if (id == 91) return EntityDimensions.fixed(.55F,.34F);
            if (id == 97) return EntityDimensions.fixed(.48F,.45F);
            if (id == ChartCourse.ROLE) return EntityDimensions.fixed(.35F,.09F);
        }
        if (id == 119) return EntityDimensions.fixed(.39F, .23F);
        if (id >= 130 && id < 140) return EntityDimensions.fixed(.89F, .81F);
        if (id >= 150 && id < 154) return EntityDimensions.fixed(.61F, .61F);
        if (id >= 200 && hull() instanceof YblkRowboat craft) {
            if (id-200 == craft.bayCount()+2) return EntityDimensions.fixed(.63F,.55F);
            if (id-200 >= craft.bayCount()) return EntityDimensions.fixed(.66F,1.08F);
            float side = craft.sloop() ? .844F : .656F;
            return EntityDimensions.fixed(side,side);
        }
        if (id > 0 && id <= 21 || id >= 46 && id <= 61) return EntityDimensions.fixed(.9F, .9F);
        if (id >= 90 && id <= 98 && hull() instanceof FishingLaunch) {
            if (id == 95) return EntityDimensions.fixed(.43F, .98F);
            if (id == 96) return EntityDimensions.fixed(.63F, .48F);
            if (id == 98) return EntityDimensions.fixed(.76F, .84F);
            if (id == 90 || id == 91) return EntityDimensions.fixed(.62F, .43F);
        }
        if (id == 95 || id == 99) return EntityDimensions.fixed(.72F, 1.32F);
        if (role() == ChartCourse.ROLE) return EntityDimensions.fixed(.82F, .88F);
        if (role() == 180) return EntityDimensions.fixed(1.15F, 1.15F);
        return switch (id) {
            case 160 -> EntityDimensions.fixed(1.75F,.63F);
            case 98 -> EntityDimensions.fixed(.94F,.875F);
            case 121 -> EntityDimensions.fixed(.55F,3F);
            case 120 -> EntityDimensions.fixed(1.48F,3F);
            case 31 -> EntityDimensions.fixed(.6F,.3F);
            default -> id >= 100 ? EntityDimensions.fixed(.55F,.5F) : EntityDimensions.fixed(.76F,.76F);
        };
    }

    public java.util.Optional<Vec3> pickPart(Vec3 eye, Vec3 end) {
        Entity parent = hull();
        boolean door = role() == 0 || role() == 30;
        boolean mount = role() >= 130 && role() < 140;
        if (parent == null) return getBoundingBox().clip(eye,end);
        if (paintAnchor()) {
            var surface = new HullSight.Patch(parent, position(), 4).trace(eye,end);
            return surface == null ? java.util.Optional.empty() : java.util.Optional.of(surface.point());
        }
        float angle = (float)Math.toRadians(parent.getYRot());
        Vec3 a = eye.subtract(position()).yRot(angle);
        Vec3 b = end.subtract(position()).yRot(angle);
        boolean open = parent instanceof Brig brig && brig.doorOpen() || parent instanceof Coaster c && c.doorOpen();
        double w = parent instanceof Coaster ? .625 : .57;
        double x = door ? (open ? .1 : w) : mount ? .46 : getBbWidth() * .5;
        double z = door ? (open ? w : .1) : mount ? .45 : x;
        var hit = new net.minecraft.world.phys.AABB(-x,role() == 95 || role() == 99 ? -.24 : 0,-z,x,mount ? .66 : getBbHeight(),z).clip(a,b);
        if (mount && !entityData.get(EMPTY)) {
            double sign = Math.signum(entityData.get(OFFSET).x());
            var tip = new net.minecraft.world.phys.AABB(0,.23,-.27,sign,.66,.27).clip(a,b);
            if (tip.isPresent() && (hit.isEmpty() || tip.get().distanceToSqr(a)<hit.get().distanceToSqr(a))) hit=tip;
        }
        return hit.map(point -> position().add(point.yRot(-angle)));
    }

    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key.equals(ROLE) || key.equals(PARENT)) {
            this.refreshDimensions();
        }
    }

    public CabinEntrance(EntityType<?> type, Level level) {
        super(type, level);
    }

    void follow(Coaster owner, int role) {
        this.ship = owner;
        this.entityData.set(ROLE, role);
        boolean lowerBerth = role > 0 && Coaster.berthSlot(role - 1);
        this.entityData.set(EMPTY, role > 0 && owner.fitting(role - 1).isEmpty() && (!lowerBerth || owner.bed().isEmpty()));
        this.entityData.set(CAN_BERTH, lowerBerth && owner.berthAvailable());
        Vec3 local = new Vec3(
            role == 0 ? (owner.doorOpen() ? 1.5 : 0.875) : Coaster.stationX(role - 1),
            1.05F + (role == 0 ? 22 : Coaster.stationFloor(role - 1)) / 16.0,
            role == 0 ? (owner.doorOpen() ? -2.36 : -2.93) : Coaster.stationZ(role - 1)
        );
        this.attach(owner, local);
    }

    public void tick() {
        // This is a pick target attached to the hull. It has no independent
        // motion, fluid, fire or portal state and must never travel on its own.
        this.firstTick = false;
        if (this.level().isClientSide) {
            this.alignClient();
        }

        if (!this.level().isClientSide && (this.ship == null || this.ship.isRemoved()) && (this.deckOwner == null || this.deckOwner.isRemoved())) {
            this.discard();
        }
    }

    private int boardingUntil;

    public boolean boarding(Player player) {
        return level().isClientSide && boardingUntil > player.tickCount;
    }

    public boolean visibleTo(Player player) {
        if (paintAnchor()) {
            if (!HullLivery.tool(player.getMainHandItem()) || !(hull() instanceof Brig b) || b.raider()) return false;
            Vec3 eye = player.getEyePosition();
            Vec3 end = player.pick(6,1,false).getLocation();
            return pickPart(eye,end).isPresent();
        }
        if (role() == 180 || role() == 120 || role() == 121 || role() == 160) return true;
        Entity parent = hull();
        if (parent == null) return false;
        Vec3 eye = player.getEyePosition();
        Vec3 point = pickPart(eye, eye.add(player.getLookAngle().scale(6))).orElse(getBoundingBox().getCenter());
        return HullSight.clear(parent, eye, point, role() == 0 || role() == 30);
    }

    public InteractionResult interact(Player player, InteractionHand hand) {
        if(ShipRepair.begin(hull(),player,hand))return InteractionResult.sidedSuccess(level().isClientSide);
        if (!visibleTo(player)) return InteractionResult.FAIL;
        if (HullEquipment.use(hull(),player,hand)) return InteractionResult.sidedSuccess(level().isClientSide);
        if (paintAnchor() && hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (role()!=ChartCourse.ROLE && role()!=180 && HullLivery.tool(player.getItemInHand(hand)) && hull() != null)
            return hull().interact(player,hand);
        if (player.getItemInHand(hand).is(Items.NAME_TAG) && hull() instanceof net.minecraft.world.entity.vehicle.Boat boat)
            return com.yab1oko.yblkships.commands.ShipNames.apply(boat,player,hand);
        if (role() == ChartCourse.ROLE) {
            if (hand != InteractionHand.MAIN_HAND || !ChartCourse.accessible(player, this)) return InteractionResult.PASS;
            if (!level().isClientSide) player.openMenu(new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory() {
                @Override public void writeScreenOpeningData(net.minecraft.server.level.ServerPlayer viewer,net.minecraft.network.FriendlyByteBuf buf) {
                    buf.writeVarInt(CabinEntrance.this.getId());
                }
                @Override public net.minecraft.network.chat.Component getDisplayName() {
                    return net.minecraft.network.chat.Component.translatable("ship.yblk_ships.hint.31");
                }
                @Override public SailMenu createMenu(int id,net.minecraft.world.entity.player.Inventory inventory,Player viewer) {
                    return new SailMenu(id,inventory,CabinEntrance.this);
                }
            });
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        if (role() == 120 && level().isClientSide && player.isLocalPlayer() && !player.isSpectator()
            && !player.isPassenger() && !player.isShiftKeyDown() && !player.getAbilities().flying) {
            boardingUntil = player.tickCount + 55;
            climb(player);
            return InteractionResult.SUCCESS;
        }
        if (role() == 180) {
            if (player.isSpectator()) return InteractionResult.PASS;
            if (level().isClientSide) return InteractionResult.SUCCESS;
            if (deckOwner == null || !deckOwner.isAlive() || com.yab1oko.yblkships.shipyard.WorkPoint.offset(deckOwner) == null)
                return InteractionResult.PASS;
            return deckOwner.interact(player, hand);
        }
        if (this.role() >= 200) {
            return (this.level().isClientSide ? this.level().getEntity((Integer)this.entityData.get(PARENT)) : this.deckOwner) instanceof YblkRowboat boat
                ? boat.useSlot(this.role() - 200, player, hand)
                : InteractionResult.PASS;
        } else if (this.role() == 160) {
            return InteractionResult.PASS;
        } else if (this.role() >= 150 && this.role() < 154) {
            return (this.level().isClientSide ? this.level().getEntity((Integer)this.entityData.get(PARENT)) : this.deckOwner) instanceof Drakkar d
                    && !player.isSpectator()
                    && d.ready()
                ? d.useStation(this.role() - 150, player, hand)
                : InteractionResult.PASS;
        } else if ((this.role() == 95 || this.role() == 99)
            && !player.isSpectator()
            && !player.getItemInHand(hand).isEmpty()
            && (this.level().isClientSide ? this.level().getEntity((Integer)this.entityData.get(PARENT)) : this.deckOwner) instanceof WoodenShip ship) {
            return ship.useFlag(this.role() == 99, player, hand);
        } else if (this.role() == 99) {
            if (!player.isSpectator() && player.getItemInHand(hand).isEmpty()) {
                DeckWork.haul(player, hand, this);
                if (this.deckOwner instanceof Coaster coaster && !this.level().isClientSide) {
                    coaster.toggleJib();
                }

                if (this.deckOwner instanceof Brig brig && !this.level().isClientSide) {
                    brig.toggleJib();
                }

                return InteractionResult.sidedSuccess(this.level().isClientSide);
            } else {
                return InteractionResult.PASS;
            }
        } else if (this.role() == 98) {
            return (this.level().isClientSide ? this.level().getEntity((Integer)this.entityData.get(PARENT)) : this.deckOwner) instanceof FishingLaunch launch
                ? launch.useBowStation(player, hand)
                : InteractionResult.PASS;
        } else if (this.role() < 95
            || this.role() > 97
            || player.getItemInHand(hand).isEmpty()
            || this.role() == 96 && player.getItemInHand(hand).is(Items.STRING)) {
            if (this.role() != 96 || player.isSpectator() || !player.getItemInHand(hand).isEmpty() && !player.getItemInHand(hand).is(Items.STRING)) {
                if (this.role() == 97 && !player.isSpectator() && player.getItemInHand(hand).isEmpty()) {
                    if (!this.level().isClientSide) {
                        if (this.deckOwner instanceof Coaster coaster) {
                            coaster.toggleAnchor(player);
                        }

                        if (this.deckOwner instanceof Brig brig) {
                            brig.toggleAnchor(player);
                        }

                        if (this.deckOwner instanceof Drakkar drakkar) {
                            drakkar.toggleAnchor(player);
                        }
                    }

                    return InteractionResult.sidedSuccess(this.level().isClientSide);
                } else if (this.role() == 95 && !player.isSpectator() && player.getItemInHand(hand).isEmpty()) {
                    if (!this.level().isClientSide) {
                        DeckWork.haul(player, hand, this);
                        if (this.deckOwner instanceof Coaster coaster) {
                            coaster.toggleSail();
                        } else if (this.deckOwner instanceof Brig brig) {
                            brig.toggleSail();
                        } else if (this.deckOwner instanceof FishingLaunch launch) {
                            launch.toggleMast();
                        } else if (this.deckOwner instanceof Drakkar drakkar) {
                            drakkar.toggleSail();
                        }
                    }

                    return InteractionResult.sidedSuccess(this.level().isClientSide);
                } else if (this.role() >= 90 && this.role() < 95) {
                    if (!player.isSpectator() && player.getItemInHand(hand).isEmpty()) {
                        return this.level().isClientSide || this.seats != null && this.seats.board(player, this.role() - 90)
                            ? InteractionResult.sidedSuccess(this.level().isClientSide)
                            : InteractionResult.FAIL;
                    } else {
                        return InteractionResult.PASS;
                    }
                } else if (player.isSpectator()) {
                    return InteractionResult.PASS;
                } else if (!this.level().isClientSide || this.role() != 0 && this.role() != 30) {
                    if (this.hardware != null && !this.level().isClientSide && !this.deckOwner.isRemoved()) {
                        return this.hardware.use(this.deckSlot, player, hand);
                    } else if (!this.level().isClientSide && this.brig != null && !this.brig.isRemoved()) {
                        return this.brig.toggleDoor();
                    } else if (!this.level().isClientSide && this.weather != null && this.deckOwner != null && !this.deckOwner.isRemoved()) {
                        return this.weather.use(this.deckSlot, player, hand);
                    } else {
                        return !this.level().isClientSide && this.ship != null && !this.ship.isRemoved()
                            ? this.ship.useTarget(this.role(), player, hand)
                            : InteractionResult.sidedSuccess(this.level().isClientSide);
                    }
                } else {
                    CabinDoorReach.begin(player, hand);
                    return Minecraft.getInstance().options.getCameraType().isFirstPerson() ? InteractionResult.CONSUME : InteractionResult.SUCCESS;
                }
            } else {
                if (this.deckOwner instanceof FishingLaunch launch && !this.level().isClientSide) {
                    launch.toggleNet(player);
                }

                return InteractionResult.sidedSuccess(this.level().isClientSide);
            }
        } else {
            return InteractionResult.PASS;
        }
    }

    public boolean hurt(DamageSource source, float amount) {
        if (paintAnchor()) return false;
        if (source.getDirectEntity() instanceof Player actor && actor.isShiftKeyDown() && actor.getMainHandItem().isEmpty()) {
            int id=role();
            if (id>0 && id<=21 || id>=46 && id<=61 || id==98 || id>=150 && id<154
                    || id>200 && hull() instanceof YblkRowboat craft && id-200<craft.bayCount()) {
                if (level().isClientSide || entityData.get(EMPTY) || actor.isSpectator() || !actor.mayBuild() || !visibleTo(actor)) return true;
                if (weather!=null) weather.liftStation(deckSlot);
                else if (ship!=null && id>0 && id<=15) ship.liftStation(id-1);
                else if (deckOwner instanceof Drakkar d && id>=150 && id<154) d.liftStation(id-150);
                else if (deckOwner instanceof FishingLaunch launch && id==98) launch.liftStation();
                else if (deckOwner instanceof YblkRowboat boat) boat.liftStation(id-200);
                return true;
            }
        }
        if (source.getDirectEntity() instanceof Player actor && !entityData.get(EMPTY)
                && (actor.getMainHandItem().is(net.minecraft.tags.ItemTags.PICKAXES) || actor.getMainHandItem().is(Items.SHEARS) || actor.getMainHandItem().getItem() instanceof net.minecraft.world.item.AxeItem)) {
            int id = role();
            boolean fitting = id > 0 && id <= 21 || id >= 46 && id <= 61 || id == 98
                || id >= 150 && id < 154 || id > 200 && hull() instanceof YblkRowboat craft && id-200 < craft.bayCount();
            if (fitting) {
                if (!level().isClientSide && actor.mayBuild() && !actor.isSpectator() && visibleTo(actor))
                    interact(actor, InteractionHand.MAIN_HAND);
                return true;
            }
        }
        if (role() >= 130 && role() < 140 && source.getDirectEntity() instanceof Player p)
            return level().isClientSide || hardware != null && visibleTo(p) && hardware.detach(deckSlot, p);
        Entity hull = (Entity)(this.level().isClientSide
            ? this.level().getEntity((Integer)this.entityData.get(PARENT))
            : (this.deckOwner != null ? this.deckOwner : this.ship));
        return source.getDirectEntity() instanceof LivingEntity
            && !source.is(DamageTypeTags.IS_EXPLOSION)
            && (hull instanceof WoodenShip || hull instanceof YblkRowboat)
            && hull.isAlive()
            && hull.hurt(source, amount);
    }

    // These are use targets, not solid geometry. In particular the helm overlaps
    // the pilot. HullStrike handles contacts with the ship independently.
    @Override
    public boolean canBeHitByProjectile() {
        return false;
    }

    public boolean isPickable() {
        return !paintAnchor();
    }

    public boolean shouldBeSaved() {
        return false;
    }

    protected void defineSynchedData() {
        this.entityData.define(PARENT, -1);
        this.entityData.define(OFFSET, new Vector3f());
        this.entityData.define(ROLE, 0);
        this.entityData.define(EMPTY, false);
        this.entityData.define(CAN_BERTH, false);
    }

    protected void readAdditionalSaveData(CompoundTag compound) {
    }

    protected void addAdditionalSaveData(CompoundTag compound) {
    }
}
