package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.physics.HullCollision;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.Vec3;

public final class WreckChest extends Entity {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "wreck_chest");
    private static final EntityDataAccessor<ItemStack> DISPLAY = SynchedEntityData.defineId(WreckChest.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Long> DEBRIS_START = SynchedEntityData.defineId(WreckChest.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<String> TIMBER=SynchedEntityData.defineId(WreckChest.class,EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Integer> CLOTH=SynchedEntityData.defineId(WreckChest.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> PAINT=SynchedEntityData.defineId(WreckChest.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FRAGMENTS = SynchedEntityData.defineId(WreckChest.class, EntityDataSerializers.INT);
    private static final int LEGACY_COUNT = 96;
    private static final int MAX_COUNT = 180;

    public int fragments() { return entityData.get(FRAGMENTS); }

    // Scale with hull length, beam and freeboard. Six at a time keeps the three sinking waves even.
    private static int fragmentCount(Entity ship) {
        if (!(ship instanceof HullCollision.Vessel vessel)) return LEGACY_COUNT;
        var hull = vessel.hull();
        double size = 2 * hull.halfLength() + 1.5 * hull.halfWidth() + 3 * hull.height();
        return 6 * (int)Math.round(Math.max(6, Math.min(MAX_COUNT/6, size)));
    }

    public static boolean displacesWater(Entity actor) {
        return actor.isAlive() && !actor.isPassenger() && !actor.isSpectator()
            && (actor instanceof Player || actor instanceof HullCollision.Vessel || actor instanceof Boat);
    }

    public int paint() { return entityData.get(PAINT); }
    public String timber() { return entityData.get(TIMBER); }
    public int cloth() { return entityData.get(CLOTH); }

    public static final int MINUTE = 1200;
    public static final int WAVES = 3;
    private long expires;

    public ItemStack display() { return entityData.get(DISPLAY); }
    public long debrisStart() { return entityData.get(DEBRIS_START); }
    public boolean debris() { return debrisStart() >= 0; }

    // One networked marker per wreck. All fragments are visual and share its clock.
    public static void scatter(Entity ship) {
        if (!(ship.level() instanceof ServerLevel sea) || !sea.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) return;
        double y = surface(sea, ship.blockPosition());
        if (Double.isNaN(y) || !(BuiltInRegistries.ENTITY_TYPE.get(ID).create(sea) instanceof WreckChest field)) return;
        field.entityData.set(FRAGMENTS, fragmentCount(ship));
        field.entityData.set(DEBRIS_START, sea.getGameTime());
        if (ship instanceof WoodenShip hull) {
            field.entityData.set(PAINT,hull.livery());
            field.entityData.set(TIMBER,hull.wood().getSerializedName());
            if (hull instanceof FishingLaunch launch) field.entityData.set(CLOTH,launch.sail().getId()*0x111);
            else {
                var main=SailDesign.read(hull);
                int upper=main.motif()==0?SailDesign.read(hull,2).base():main.ink();
                field.entityData.set(CLOTH, main.base() | upper<<4 | SailDesign.read(hull,3).base()<<8);
            }
        } else if (ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat) {
            field.entityData.set(PAINT,boat.livery());
            field.entityData.set(TIMBER,boat.wood().getSerializedName());
            if (boat.sloop()) field.entityData.set(CLOTH,boat.color("trim_cloth","")*0x101 | boat.color("jib","")<<4);
        }
        field.expires = sea.getGameTime() + MINUTE * WAVES;
        field.setPos(ship.getX(), y, ship.getZ());
        sea.addFreshEntity(field);
    }
    private final SimpleContainer cargo = new SimpleContainer(27) {
        @Override public boolean stillValid(Player player) {
            return isAlive() && player.level() == level() && player.distanceToSqr(WreckChest.this) <= 64;
        }
        @Override public void startOpen(Player player) { playSound(SoundEvents.CHEST_OPEN, .6F, .95F); }
        @Override public void stopOpen(Player player) { playSound(SoundEvents.CHEST_CLOSE, .6F, .95F); }
    };

    public static EntityType.Builder<WreckChest> builder() {
        return EntityType.Builder.<WreckChest>of(WreckChest::new, MobCategory.MISC)
            .sized(.9F, .9F).clientTrackingRange(10).fireImmune().noSummon();
    }

    public WreckChest(EntityType<? extends WreckChest> type, Level level) {
        super(type, level);
        expires = level.getGameTime() + 2400 + random.nextInt(2401);
    }

    // Only consume the source after the server has accepted the replacement.
    public static boolean salvage(Entity ship, ItemStack fitting, Container source) {
        if (fitting.isEmpty() || (source.isEmpty() && !fitting.is(Items.CHEST) && !fitting.is(Items.BARREL)
                && !ShipFurnace.supported(fitting) && !fitting.is(Items.BREWING_STAND)
                && !fitting.is(Items.JUKEBOX) && !fitting.is(Items.ENDER_CHEST)
                && !(fitting.getItem() instanceof net.minecraft.world.item.BlockItem block
                    && block.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock))
                || !(ship.level() instanceof ServerLevel sea)
                || !sea.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)
                || source.getContainerSize() > 27) return false;
        if (!(BuiltInRegistries.ENTITY_TYPE.get(ID).create(sea) instanceof WreckChest chest)) return false;
        chest.entityData.set(DISPLAY, new ItemStack(fitting.getItem()));
        for (int i = 0; i < 64; i++) {
            double angle = ship.getYRot() * Math.PI / 180 + i * 2.4;
            double radius = Math.sqrt(i) * .68;
            double x = ship.getX() + radius * Math.cos(angle), z = ship.getZ() + radius * Math.sin(angle);
            double y = surface(sea, BlockPos.containing(x, ship.getY(), z));
            if (Double.isNaN(y)) continue;
            chest.moveTo(x, y - .32, z, chest.random.nextFloat() * 360, 0);
            if (sea.getBlockCollisions(chest, chest.getBoundingBox()).iterator().hasNext()) continue;
            if (!sea.getEntitiesOfClass(WreckChest.class, chest.getBoundingBox().inflate(.06),
                    other -> other.isAlive() && !other.debris()).isEmpty()) continue;
            for (int slot = 0; slot < source.getContainerSize(); slot++)
                chest.cargo.setItem(slot, source.getItem(slot).copy());
            if (!sea.addFreshEntity(chest)) return false;
            source.clearContent();
            return true;
        }
        return false;
    }

    private static double surface(Level level, BlockPos origin) {
        // Recover floating wreckage even when the hull is already below the waves.
        for (int dy = -3; dy <= 20; dy++) {
            BlockPos pos = origin.above(dy);
            if(dy>0 && !level.getBlockState(pos).getCollisionShape(level,pos).isEmpty()) break;
            var fluid = level.getFluidState(pos);
            if (fluid.is(FluidTags.WATER) && level.getFluidState(pos.above()).isEmpty()
                    && level.getBlockState(pos).getCollisionShape(level, pos).isEmpty())
                return pos.getY() + fluid.getHeight(level, pos);
        }
        return Double.NaN;
    }

    private Vec3 destination;
    private int steps;

    @Override public void lerpTo(double x, double y, double z, float yaw, float pitch, int ticks) {
        if (distanceToSqr(x,y,z) > 16 || debris()) {
            steps = 0;
            super.lerpTo(x,y,z,yaw,pitch,ticks);
            return;
        }
        destination = new Vec3(x,y,z);
        steps = Math.max(1, Math.min(5,ticks));
        setYRot(yaw);
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel sea)) {
            if (steps > 0) setPos(position().lerp(destination, 1.0 / steps--));
            return;
        }
        if (sea.getGameTime() >= expires) {
            sea.sendParticles(ParticleTypes.SPLASH, getX(), getY()+.3, getZ(), 16, .3, .1, .3, .05);
            discard();
            return;
        }
        if (debris()) return;
        drift(sea);
        if (tickCount % 10 != 0) return;
        double y = surface(sea, blockPosition());
        if (Double.isNaN(y)) {
            move(MoverType.SELF, new Vec3(0, -1, 0));
        } else {
            setPos(getX(), y - .32, getZ());
            if (random.nextInt(4) == 0) {
                sea.sendParticles(ParticleTypes.BUBBLE_POP, getX(), y, getZ(), 4, .36, .05, .36, .015);
                playSound(SoundEvents.GENERIC_SWIM, .12F, 1.3F);
            }
        }
    }

    private void drift(ServerLevel sea) {
        Vec3 motion = getDeltaMovement().multiply(.82, 0, .82);
        if (tickCount % 2 == 0) {
            for (Entity actor : sea.getEntities(this, getBoundingBox().inflate(12, 1, 12), WreckChest::displacesWater)) {
                Vec3 local = position().subtract(actor.position()).yRot((float)Math.toRadians(actor.getYRot()));
                double width = actor.getBbWidth() * .5, length = width;
                if (actor instanceof HullCollision.Vessel vessel) {
                    width = vessel.hull().halfWidth();
                    length = vessel.hull().halfLength();
                } else if (actor instanceof Boat) {
                    length = 1.0;
                }
                double dx = width + .85 - Math.abs(local.x), dz = length + .85 - Math.abs(local.z);
                if (dx <= 0 || dz <= 0) continue;
                Vec3 push = dx < dz ? new Vec3(Math.copySign(1, local.x),0,0) : new Vec3(0,0,Math.copySign(1, local.z));
                double pressure = Math.min(1, Math.min(dx,dz) / .7);
                motion = motion.add(push.yRot((float)-Math.toRadians(actor.getYRot())).scale(.036 * pressure));
            }
        }
        if (motion.lengthSqr() > .0144) motion = motion.normalize().scale(.12);
        setDeltaMovement(motion.lengthSqr() < .000001 ? Vec3.ZERO : motion);
        if (motion.lengthSqr() >= .000001) move(MoverType.SELF, motion);
    }

    @Override public boolean canBeHitByProjectile() { return false; }
    @Override public boolean isPickable() { return isAlive() && !debris(); }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) { return true; }
    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (debris() || !cargo.stillValid(player) || player.isSpectator()) return InteractionResult.PASS;
        if (!level().isClientSide)
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, cargo), display().getHoverName()));
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(DISPLAY, new ItemStack(Items.CHEST));
        builder.define(TIMBER,"oak");
        builder.define(CLOTH,-1);
        builder.define(PAINT,-1);
        builder.define(FRAGMENTS, LEGACY_COUNT);
        builder.define(DEBRIS_START, -1L);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Expires", expires);
        if (debris()) {
            tag.putLong("DebrisStart",debrisStart());
            tag.putInt("Fragments", fragments());
            tag.putString("Timber",timber());
            tag.putInt("Cloth",cloth());
            tag.putInt("HullPaint",paint());
        }
        else {
            tag.put("Display", display().saveOptional(registryAccess()));
            tag.put("Cargo", WeatherDeck.saveContainer(registryAccess(), cargo));
        }
    }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {
        expires = tag.getLong("Expires");
        int count = tag.getInt("Fragments");
        entityData.set(FRAGMENTS, count > 0 && count <= MAX_COUNT ? count : LEGACY_COUNT);
        if (tag.contains("Timber")) entityData.set(TIMBER,tag.getString("Timber"));
        if (tag.contains("HullPaint")) entityData.set(PAINT,HullLivery.readColor(tag.getInt("HullPaint")));
        if (tag.contains("Cloth")) entityData.set(CLOTH,tag.getInt("Cloth"));
        entityData.set(DEBRIS_START, tag.contains("DebrisStart") ? tag.getLong("DebrisStart") : -1L);
        if (!debris()) {
            ItemStack item = com.yab1oko.yblkships.ShipStacks.read(registryAccess(), tag.getCompound("Display"));
            entityData.set(DISPLAY, item.isEmpty() ? new ItemStack(Items.CHEST) : item);
            WeatherDeck.loadContainer(registryAccess(), cargo, tag.getCompound("Cargo"));
        }
    }
}
