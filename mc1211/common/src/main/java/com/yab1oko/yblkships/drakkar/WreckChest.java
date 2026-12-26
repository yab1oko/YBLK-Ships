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
    private static final EntityDataAccessor<Integer> HULL = SynchedEntityData.defineId(WreckChest.class, EntityDataSerializers.INT);
    private java.util.UUID casualty;
    private static final EntityDataAccessor<Boolean> NATURAL = SynchedEntityData.defineId(WreckChest.class, EntityDataSerializers.BOOLEAN);
    public boolean natural() { return entityData.get(NATURAL); }
    private double pendingY = Double.POSITIVE_INFINITY;
    private int pendingHull;
    private double seabed;
    public int hull() { return entityData.get(HULL); }

    private static final EntityDataAccessor<Long> RETIRING = SynchedEntityData.defineId(WreckChest.class,EntityDataSerializers.LONG);
    private static final int BURIAL=100;
    private static final int EMPTY_GRACE=20*10;
    private int emptyTicks;
    private boolean searched;
    // Once a loaded chest reaches its deadline, keep just the container at its last position.
    // No drift, entity scans or wreck geometry are needed until the cargo is collected.
    private boolean secured;
    private final java.util.Set<java.util.UUID> viewers=new java.util.HashSet<>();

    public boolean retiring() { return entityData.get(RETIRING)>=0; }
    public float burial(float partial) {
        if(!retiring())return 0;
        float t=net.minecraft.util.Mth.clamp((level().getGameTime()+BURIAL-entityData.get(RETIRING)+partial)/BURIAL,0,1);
        return t*t*(3-2*t);
    }

    private void retire(ServerLevel sea) {
        if(retiring()) return;
        if(!cargo.isEmpty())return;
        entityData.set(RETIRING,sea.getGameTime()+BURIAL);

        sea.sendParticles(ParticleTypes.BUBBLE,getX(),getY()+.4,getZ(),15,.4,.3,.4,.035);
    }

    private boolean retired(ServerLevel sea) {
        if(retiring()) {
            if(sea.getGameTime()>=entityData.get(RETIRING)) discard();
            else if(tickCount%6==0)
                sea.sendParticles(ParticleTypes.BUBBLE,getX(),getY()+.2,getZ(),4,.65,.25,.65,.02);
            return true;
        }
        if(natural()) {
            // Generated wrecks belong to their real, waterlogged chest. Looking inside is harmless.
            if((tickCount+getId())%20==0 && !sea.getBlockState(blockPosition()).is(net.minecraft.world.level.block.Blocks.CHEST))
                retire(sea);
            return true;
        }
        if(!viewers.isEmpty()) {
            viewers.removeIf(id -> {
                var user=sea.getPlayerByUUID(id);
                return user==null || !user.isAlive() || !cargo.stillValid(user);
            });
            if(!viewers.isEmpty()) {expires++;return true;}
        }
        boolean expired = sea.getGameTime() >= expires;
        if (!searched && !expired) return false;
        if (!cargo.isEmpty()) {
            emptyTicks=0;
            if(expired && !secured) {
                secured=true;
                setDeltaMovement(Vec3.ZERO);
                if(hull()>0)entityData.set(HULL,0);
            }
            return secured;
        }
        if (searched ? ++emptyTicks >= EMPTY_GRACE : expired) {
            retire(sea);
            return true;
        }
        return secured;
    }

    private static int length(int type) {
        return switch(type){case 5 -> 19; case 4 -> 13; case 2,3 -> 10; case 6 -> 5; default -> 3;};
    }

    // Large hulls need a navigable water column at both ends. Don't load chunks to place debris.
    private boolean fits(ServerLevel sea,int type,BlockPos floor) {
        double heading=Math.toRadians(getYRot());
        int reach=length(type)/2;
        if(type!=1) for(int side:new int[]{-1,1}) {
            BlockPos end=BlockPos.containing(getX()-side*Math.sin(heading)*reach,getY()-2,
                getZ()+side*Math.cos(heading)*reach);
            if(!sea.hasChunkAt(end)||!sea.getFluidState(end).is(FluidTags.WATER))return false;
            BlockPos keel=new BlockPos(end.getX(),floor.getY()+3,end.getZ());
            if(!sea.getFluidState(keel).is(FluidTags.WATER))return false;
        }
        for(var hull:sea.getEntitiesOfClass(WreckChest.class,getBoundingBox().inflate(21,sea.getHeight(),21),
                e -> e.isAlive()&&e.hull()>0&&!e.retiring())) {
            Vec3 delta=position().subtract(hull.position()).yRot((float)heading);
            double distance=.5*(length(type)+length(hull.hull()));
            if(Math.abs(delta.z)<distance && Math.abs(delta.x)<Math.max(2,distance*.36))return false;
        }
        return true;
    }
    private static int hullType(Entity ship) {
        if(ship instanceof com.yab1oko.yblkships.shipyard.ShipAssembly.Hull staged && !staged.assembly().ready())return 0;
        if(ship instanceof Drakkar d&&!d.ready())return 0;
        if (ship instanceof Brig) return 5;
        if (ship instanceof Coaster) return 4;
        if (ship instanceof Drakkar) return 3;
        if (ship instanceof FishingLaunch) return 6;
        if (ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat) return boat.sloop()?2:1;
        return 2;
    }

    // Wait for all bays, including those released after the hardware. Never change terrain.
    private void settle(ServerLevel sea) {
        int type = pendingHull;
        pendingHull = 0;
        var floor = blockPosition().below();
        while (floor.getY()>sea.getMinBuildHeight() && sea.getFluidState(floor).is(FluidTags.WATER)
                && sea.getBlockState(floor).getCollisionShape(sea,floor).isEmpty()) floor=floor.below();
        double depth=getY()-floor.getY()-1;
        if(depth<(type==5?7:type==4?6:4) || sea.getBlockState(floor).getCollisionShape(sea,floor).isEmpty()) return;
        if(!fits(sea,type,floor))return;
        if (!(BuiltInRegistries.ENTITY_TYPE.get(ID).create(sea) instanceof WreckChest hull)) return;
        hull.entityData.set(HULL,type);
        hull.entityData.set(TIMBER,timber());
        hull.entityData.set(PAINT,paint());
        hull.casualty=casualty;
        // Keep the deck and the salvage hitbox just above the sand, even on deep hulls.
        hull.seabed=floor.getY()+1.05+switch (type) { case 2,4,5 -> 1; default -> 0; };
        hull.expires=sea.getGameTime()+72000L;
        // Keep the salvage hitbox in the same water column as the depth probe.
        hull.moveTo(floor.getX()+.5,Math.max(hull.seabed,Math.min(pendingY,getY()-.95)),floor.getZ()+.5,getYRot(),0);
        if (!sea.addFreshEntity(hull)) return;
        int slot=0;
        for (var bay:sea.getEntitiesOfClass(WreckChest.class,getBoundingBox().inflate(7),
                e -> e.hull()==0 && e.isAlive() && !e.debris() && casualty!=null && casualty.equals(e.casualty))) {
            for(int i=0;i<bay.cargo.getContainerSize() && slot<hull.cargo.getContainerSize();i++) {
                int count=bay.cargo.getItem(i).getCount();
                if(count>0) hull.cargo.setItem(slot++,bay.cargo.removeItem(i,(count+1)/2));
            }
            bay.casualty=null;
        }
    }

    private void descend(ServerLevel sea) {
        if (getY()<=seabed) return;
        double next=Math.max(seabed,getY()-.095);
        if (sea.getBlockCollisions(this,getBoundingBox().move(0,next-getY(),0)).iterator().hasNext()) { seabed=getY(); return; }
        setPos(getX(),next,getZ());

    }

    public ItemStack display() { return entityData.get(DISPLAY); }
    public long debrisStart() { return entityData.get(DEBRIS_START); }
    public boolean debris() { return debrisStart() >= 0; }

    // One networked marker per wreck. All fragments are visual and share its clock.
    public static void scatter(Entity ship) {
        if (!(ship.level() instanceof ServerLevel sea) || !sea.getGameRules().getBoolean(GameRules.RULE_DOENTITYDROPS)) return;
        if(!sea.getEntitiesOfClass(WreckChest.class,ship.getBoundingBox().inflate(4,sea.getHeight(),4),
                e -> e.isAlive() && (e.debris()||e.hull()>0) && ship.getUUID().equals(e.casualty)).isEmpty())return;
        sea.playSound(null,ship.getX(),ship.getY(),ship.getZ(),ShotEffects.BREAK,
            net.minecraft.sounds.SoundSource.NEUTRAL,2.4F,.96F+sea.random.nextFloat()*.08F);
        double y = surface(sea, ship.blockPosition());
        if (Double.isNaN(y) || !(BuiltInRegistries.ENTITY_TYPE.get(ID).create(sea) instanceof WreckChest field)) return;
        field.entityData.set(FRAGMENTS, fragmentCount(ship));
        field.casualty=ship.getUUID();
        field.pendingHull=hullType(ship);
        field.pendingY=ship.getY();
        field.setYRot(ship.getYRot());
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
        @Override public void startOpen(Player player) {
            viewers.add(player.getUUID());searched=true;emptyTicks=0;
            playSound(SoundEvents.CHEST_OPEN, .6F, .95F); }
        @Override public void stopOpen(Player player) {
            viewers.remove(player.getUUID());
            playSound(SoundEvents.CHEST_CLOSE, .6F, .95F); }
    };

    public static EntityType.Builder<WreckChest> builder() {
        return EntityType.Builder.<WreckChest>of(WreckChest::new, MobCategory.MISC)
            .sized(.9F, .9F).clientTrackingRange(10).fireImmune().noSummon();
    }

    public WreckChest(EntityType<? extends WreckChest> type, Level level) {
        super(type, level);
        expires = level.getGameTime() + 2400 + random.nextInt(2401);
    }

    /** Built-in holds and net bags have no removable fitting. Keep their contents together at sea. */
    public static void salvageHold(Entity ship, Container storage) {
        if (!storage.isEmpty() && !salvage(ship, new ItemStack(Items.CHEST), storage))
            net.minecraft.world.Containers.dropContents(ship.level(), ship, storage);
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
        chest.casualty=ship.getUUID();
        Vec3 spare=null;
        for (int i = 0; i < 64; i++) {
            double angle = ship.getYRot() * Math.PI / 180 + i * 2.4;
            // Leave room for the corners of rotating stations and their planks.
            // Keep every candidate within the transfer radius used by settle().
            double radius = Math.sqrt(i) * (i<30 ? 1.24 : .68);
            double x = ship.getX() + radius * Math.cos(angle), z = ship.getZ() + radius * Math.sin(angle);
            // The ship's origin can lie on the boundary of a one-block channel.
            if(i==0){x=Math.floor(x)+.5;z=Math.floor(z)+.5;}
            double y = surface(sea, BlockPos.containing(x, ship.getY(), z));
            if (Double.isNaN(y)) continue;
            chest.moveTo(x, y - .32, z, chest.random.nextFloat() * 360, 0);
            if (sea.getBlockCollisions(chest, chest.getBoundingBox()).iterator().hasNext()) continue;
            if (spare == null) spare=chest.position();
            if (sea.getEntitiesOfClass(WreckChest.class, chest.getBoundingBox().inflate(.87),
                    other -> other.isAlive() && !other.debris()).isEmpty()) {
                spare=chest.position();
                break;
            }
        }
        // In a narrow channel a second bay may have to share the only open water column.
        if (spare==null) return false;
        chest.setPos(spare.x,spare.y,spare.z);
        for (int slot = 0; slot < source.getContainerSize(); slot++)
            chest.cargo.setItem(slot, source.getItem(slot).copy());
        if (!sea.addFreshEntity(chest)) return false;
        source.clearContent();
        return true;
    }

    private static double surface(Level level, BlockPos origin) {
        // Recover floating wreckage even when the hull is already below the waves.
        for (int dy = -3; dy <= 128; dy++) {
            BlockPos pos = origin.above(dy);
            if(dy>0 && level.getFluidState(pos).isEmpty())break;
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
            // One bubble at a time. No bubble-column blocks or currents.
            if (hull()>0 && !retiring() && (tickCount+getId())%7==0 && isInWater()) {
                // Alternate air pockets along the keel, rotating the offsets with the wreck.
                int vent=(tickCount/7+getId())%5;
                double along=(vent-2)*switch(hull()){case 5 -> 2.85; case 4 -> 2.15; case 2,3 -> 1.25; default -> .46;};
                double across=(vent%2==0?1:-1)*(hull()==5||hull()==4?1.32:.47);
                Vec3 offset=new Vec3(across,0,along).yRot((float)-Math.toRadians(getYRot()));
                double x=getX()+offset.x+.1*random.nextDouble(), z=getZ()+offset.z+.1*random.nextDouble();
                level().addParticle(ParticleTypes.BUBBLE_COLUMN_UP,x,getY()+.65,z,0,.065,0);
            }
            if (steps > 0) setPos(position().lerp(destination, 1.0 / steps--));
            return;
        }
        if (debris()) {
            if(pendingHull>0)settle(sea);
            if(sea.getGameTime()>=expires)discard();
            return;
        }
        if(retired(sea))return;
        if(hull()>0){descend(sea);return;}
        drift(sea);
        if (tickCount % 10 != 0) return;
        double y = surface(sea, blockPosition());
        if (Double.isNaN(y)) {
            move(MoverType.SELF, new Vec3(0, -1, 0));
        } else {
            setPos(getX(), y - .32, getZ());
        }
    }

    private void drift(ServerLevel sea) {
        Vec3 motion = getDeltaMovement().multiply(.82, 0, .82);
        if (Math.floorMod(tickCount + getId(), motion.lengthSqr() < .000001 ? 8 : 2)==0) {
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
    @Override public boolean isPickable() { return isAlive() && !debris() && !natural() && !retiring(); }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) { return true; }
    @Override public InteractionResult interact(Player player, InteractionHand hand) {
        if (retiring() || natural() || debris() || !cargo.stillValid(player) || player.isSpectator()) return InteractionResult.PASS;
        if (!level().isClientSide)
            player.openMenu(new SimpleMenuProvider((id, inv, p) -> ChestMenu.threeRows(id, inv, cargo), display().getHoverName()));
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder builder) {
        builder.define(DISPLAY, new ItemStack(Items.CHEST));
        builder.define(HULL,0);
        builder.define(NATURAL,false);
        builder.define(RETIRING,-1L);
        builder.define(TIMBER,"oak");
        builder.define(CLOTH,-1);
        builder.define(PAINT,-1);
        builder.define(FRAGMENTS, LEGACY_COUNT);
        builder.define(DEBRIS_START, -1L);
    }
    @Override protected void addAdditionalSaveData(CompoundTag tag) {
        tag.putLong("Expires",expires);
        tag.putLong("SavedAt",level().getGameTime());
        if(secured)tag.putBoolean("Secured",true);
        if(searched)tag.putBoolean("Searched",true);
        if(emptyTicks>0)tag.putInt("EmptyTicks",emptyTicks);
        if(retiring())tag.putInt("BurialTicks",(int)(level().getGameTime()+BURIAL-entityData.get(RETIRING)));
        if (casualty!=null) tag.putUUID("Casualty",casualty);
        if (pendingHull>0) {
            tag.putInt("PendingHull",pendingHull);
            if (Double.isFinite(pendingY)) tag.putDouble("PendingY",pendingY);
        }
        if (natural()) tag.putBoolean("Natural",true);
        if (hull()>0) {
            tag.putInt("SunkenHull",hull());
            tag.putString("Timber",timber());
            tag.putDouble("Seabed",seabed);
            tag.putInt("HullPaint",paint());
        }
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
        expires=tag.getLong("Expires");
        // Preserve the remaining recovery window while a casualty is unloaded.
        if(tag.contains("SavedAt")&&!tag.getBoolean("Natural")&&!tag.contains("DebrisStart"))
            expires+=Math.max(0,level().getGameTime()-tag.getLong("SavedAt"));
        secured=tag.getBoolean("Secured");
        searched=tag.getBoolean("Searched");
        emptyTicks=tag.getInt("EmptyTicks");
        entityData.set(RETIRING,tag.contains("BurialTicks") ?
            level().getGameTime()+BURIAL-net.minecraft.util.Mth.clamp(tag.getInt("BurialTicks"),0,BURIAL):-1L);
        casualty=tag.hasUUID("Casualty")?tag.getUUID("Casualty"):null;
        pendingHull=tag.getInt("PendingHull");
        pendingY=tag.contains("PendingY") ? tag.getDouble("PendingY") : Double.POSITIVE_INFINITY;
        entityData.set(NATURAL,tag.getBoolean("Natural"));
        entityData.set(HULL,net.minecraft.util.Mth.clamp(tag.getInt("SunkenHull"),0,6));
        seabed=tag.getDouble("Seabed");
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
