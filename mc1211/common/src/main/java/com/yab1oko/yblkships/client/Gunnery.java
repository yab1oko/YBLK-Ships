package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import com.yab1oko.yblkships.physics.HullStrike;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public final class Gunnery {
    @FunctionalInterface
    public interface Sender {
        void send(int shipId, int slot, int action, int elevation, int traverse, int powder);
    }

    private static HullStrike.Hit target;
    private static final List<Vec3> ARC = new ArrayList<>();
    private static final ResourceLocation FIELD_CANNON = ResourceLocation.fromNamespaceAndPath("yblk_ships", "cannon");
    private static final float FIELD_PITCH_UP = -40.0F;
    private static final float FIELD_PITCH_DOWN = 18.0F;
    private static Sender sender = (shipId, slot, action, elevation, traverse, powder) -> {};
    private static Predicate<Entity> fieldLoaded = entity -> false;
    private static int shipId = -1;
    private static int slot = -1;
    private static int lockedSlot;
    private static int sentElevation = Integer.MIN_VALUE;
    private static int sentTraverse = Integer.MIN_VALUE;
    private static int powderShown;
    private static int powderHold;
    private static boolean showLine = true;
    private static boolean attackDown;
    private static boolean seated;
    private static float entryYaw, entryPitch;
    private static int boardingTicks;

    private static int cooldown(Minecraft mc) {
        if (slot < 0) return fieldCannon(mc) instanceof ShipHardware.FieldCharge charge ? charge.cooldown() : 0;
        ShipHardware gear = hardware(mc);
        return gear == null ? 0 : gear.cooldown(slot);
    }

    private static void restoreView(Minecraft mc) {
        mc.player.setYRot(entryYaw);
        mc.player.setYHeadRot(entryYaw);
        mc.player.setXRot(entryPitch);
        mc.player.xRotO = entryPitch;
        mc.player.yRotO = mc.player.yHeadRotO = entryYaw;
    }
    private static int litTicks;

    private Gunnery() {
    }

    public static void bind(Sender command) {
        sender = command;
    }

    public static void bindField(Predicate<Entity> loaded) {
        fieldLoaded = loaded;
    }

    public static final class Eye {
        public final double x;
        public final double y;
        public final double z;
        public final float yaw;
        public final float pitch;

        private Eye(Vec3 at, float yaw, float pitch) {
            this.x = at.x;
            this.y = at.y;
            this.z = at.z;
            this.yaw = yaw;
            this.pitch = pitch;
        }
    }

    public static Eye view(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.player == null || !mc.options.getCameraType().isFirstPerson()) {
            return null;
        }

        if (slot < 0) {
            Entity cannon = fieldCannon(mc);
            if (cannon == null) {
                return null;
            }

            float pitch = Mth.clamp(mc.player.getViewXRot(partial), FIELD_PITCH_UP, FIELD_PITCH_DOWN);
            float yaw = mc.player.getViewYRot(partial);
            Vec3 direction = Vec3.directionFromRotation(pitch, yaw);
            Vec3 muzzle = cannon.getPosition(partial).add(0.0, 0.48, 0.0).add(direction.scale(1.05));
            return flightView(mc, muzzle, direction, yaw, pitch);
        }

        ShipHardware hardware = hardware(mc);
        if (hardware == null) {
            return null;
        }

        Entity ship = hardware.vessel();
        float shipYaw = Mth.rotLerp(partial, ship.yRotO, ship.getYRot());
        float side = hardware.point(slot).x < 0.0 ? 90.0F : -90.0F;
        float traverse = Mth.clamp(Mth.wrapDegrees(mc.player.getYRot() - shipYaw - side), -ShipHardware.TRAVERSE_LIMIT, ShipHardware.TRAVERSE_LIMIT);
        float elevation = smoothElevation();
        float yaw = shipYaw + side + traverse;
        float pitch = -elevation;
        Vec3 direction = Vec3.directionFromRotation(pitch, yaw);
        Vec3 muzzle = hardware.muzzleAt(slot, direction, ship.getPosition(partial), shipYaw);
        return flightView(mc, muzzle, direction, yaw, pitch);
    }

    private static Eye flightView(Minecraft mc, Vec3 muzzle, Vec3 direction, float yaw, float pitch) {
        Vec3 start = muzzle.add(direction.scale(.06));
        if (!showLine || mc.level == null) return new Eye(start, yaw, pitch);
        Vec3 left = Vec3.directionFromRotation(0, yaw - 90);
        Vec3 offset = left.scale(3.2).add(0, 1.35, 0).subtract(Vec3.directionFromRotation(0,yaw).scale(.65));
        var hit = mc.level.clip(new ClipContext(start, start.add(offset), Block.VISUAL, Fluid.NONE, mc.player));
        double fraction = hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS ? 1 :
            Math.max(0, (start.distanceTo(hit.getLocation())-.25)/offset.length());
        Vec3 eye = start.add(offset.scale(fraction));
        double focus=8.5+powderShown;
        Vec3 look = start.add(direction.scale(focus)).add(0,-1.3,0).subtract(eye);
        return new Eye(eye, (float)Math.toDegrees(Math.atan2(-look.x, look.z)),
            (float)-Math.toDegrees(Math.atan2(look.y, look.horizontalDistance())));
    }

    static boolean scoped(Entity vessel) {
        return slot>=0 && vessel.getId()==shipId && Minecraft.getInstance().options.getCameraType().isFirstPerson();
    }

    public static boolean active() {
        return shipId >= 0;
    }

    public static void stop() {
        var mc = Minecraft.getInstance();
        if (shipId >= 0 && mc.player != null && mc.getConnection() != null)
            sender.send(shipId, slot, ShipHardware.LEAVE_SEAT, 0, 0, 0);
        ARC.clear();
        shipId = -1;
        slot = -1;
        sentElevation = Integer.MIN_VALUE;
        sentTraverse = Integer.MIN_VALUE;
        attackDown = false;
        powderHold = 0;
        seated = false;
        litTicks = 0;
    }

    public static boolean aiming(ShipHardware hardware, int gun) {
        return hardware != null && hardware.vessel().getId() == shipId && gun == slot;
    }

    public static float smoothElevation() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return 0.0F;
        }

        return Mth.clamp(-mc.player.getXRot(), ShipHardware.ELEVATION_MIN, ShipHardware.ELEVATION_MAX);
    }

    public static float smoothTraverse(ShipHardware hardware) {
        Minecraft mc = Minecraft.getInstance();
        Entity ship = hardware.vessel();
        if (mc.player == null) {
            return hardware.traverse(slot);
        }

        float yaw = Mth.rotLerp(mc.getTimer().getGameTimeDeltaPartialTick(true), ship.yRotO, ship.getYRot());
        float rest = yaw + (hardware.point(slot).x < 0.0 ? 90.0F : -90.0F);
        return Mth.clamp(Mth.wrapDegrees(mc.player.getYRot() - rest), -ShipHardware.TRAVERSE_LIMIT, ShipHardware.TRAVERSE_LIMIT);
    }

    public static boolean blockUse() {
        Minecraft mc = Minecraft.getInstance();
        if (active()) {
            if (mc.player == null || !mc.player.isShiftKeyDown()) {
                showLine = !showLine;
            }

            return true;
        }

        tryBegin(mc);
        if (!active()) {
            tryField(mc);
        }

        return false;
    }

    public static boolean blockAttack() {
        if (!active()) {
            attackDown = false;
            return false;
        }

        Minecraft mc = Minecraft.getInstance();
        boolean down = mc.options.keyAttack.isDown();
        if (down && !attackDown && cooldown(mc) == 0) {
            if (litTicks <= 0 && ready(mc)) {
                litTicks = ShipHardware.FUSE_TICKS;
            }

            if (slot < 0 && seated) syncField(mc);
            sender.send(shipId, slot, ShipHardware.GUN_FIRE, 0, 0, 0);
        }

        attackDown = down;
        return true;
    }

    public static boolean blockScroll(double vertical) {
        if (!active() || Minecraft.getInstance().screen != null) {
            return false;
        }

        if (litTicks > 0) return true;
        int step = (int)Math.signum(vertical);
        if (step != 0) {
            powderShown = Mth.clamp(powderShown + step, 0, 3);
            powderHold = 10;
            sender.send(shipId, slot, ShipHardware.GUN_POWDER, 0, 0, step);
        }

        return true;
    }

    public static void tick(Minecraft mc) {
        if (!active()) {
            return;
        }

        if (litTicks > 0) {
            litTicks--;
        }

        if (slot < 0) {
            tickField(mc);
            return;
        }

        ShipHardware hardware = hardware(mc);
        if (hardware == null
            || mc.player == null
            || mc.screen != null
            || mc.player.isShiftKeyDown()
            || !mc.player.isAlive()
            || mc.player.distanceToSqr(hardware.worldPoint(slot)) > 100.0) {
            stop();
            return;
        }

        if (mc.player.getInventory().selected != lockedSlot) {
            stop();
            return;
        }

        if (mc.player.getVehicle() == hardware.vessel()) {
            if (!seated) {
                entryYaw = hardware.restYaw(slot) + hardware.traverse(slot);
                entryPitch = -hardware.elevation(slot);
                restoreView(mc);
                seated = true;
            }
        } else {
            // Never send the pre-mount player pose back as the saved station angle.
            if (seated || ++boardingTicks > 40) stop();
            return;
        }

        if (!mc.options.keyAttack.isDown()) {
            attackDown = false;
        }

        if (powderHold > 0) {
            powderHold--;
        } else {
            powderShown = hardware.powder(slot);
        }
        // Discard excess mouse travel at the stops so reversing responds immediately.
        float rest = hardware.restYaw(slot);
        float offset = Mth.wrapDegrees(mc.player.getYRot()-rest);
        float correction = Mth.clamp(offset,-ShipHardware.TRAVERSE_LIMIT,ShipHardware.TRAVERSE_LIMIT)-offset;
        mc.player.setYRot(mc.player.getYRot()+correction);
        mc.player.yRotO += correction;
        float oldPitch=mc.player.getXRot();
        mc.player.setXRot(-smoothElevation());
        mc.player.xRotO+=mc.player.getXRot()-oldPitch;
        int elevation = Math.round(smoothElevation());
        int traverse = Math.round(Mth.wrapDegrees(mc.player.getYRot() - hardware.restYaw(slot)));
        traverse = Mth.clamp(traverse, -ShipHardware.TRAVERSE_LIMIT, ShipHardware.TRAVERSE_LIMIT);
        if (elevation != sentElevation || traverse != sentTraverse) {
            sender.send(shipId, slot, ShipHardware.GUN_AIM, elevation, traverse, 0);
            sentElevation = elevation;
            sentTraverse = traverse;
        }

    }

    public static void draw(GuiGraphics gui) {
        Minecraft mc = Minecraft.getInstance();
        if (!active() || mc.player == null) {
            return;
        }

        if (!mc.options.hideGui && mc.options.getCameraType().isFirstPerson()) {
            drawBore(gui);
            if (!showLine) drawReticle(gui);
        }

        if (mc.options.hideGui) {
            return;
        }

        int wait = cooldown(mc);
        if (wait > 0) {
            paintHud(gui, mc, Component.translatable("ship.yblk_ships.gun_wait", (wait+19)/20),
                Component.translatable("ship.yblk_ships.gun_help"));
            return;
        }
        if (slot < 0) {
            Entity cannon = fieldCannon(mc);
            if (cannon == null) {
                return;
            }

            Component status = litTicks > 0
                ? Component.translatable("ship.yblk_ships.gun_fuse")
                : Component.translatable(
                    "ship.yblk_ships.gun_field",
                    Math.round(-Mth.clamp(mc.player.getXRot(), FIELD_PITCH_UP, FIELD_PITCH_DOWN)),
                    powderShown, Component.translatable(fieldLoaded.test(cannon) ? "ship.yblk_ships.gun_loaded" : "ship.yblk_ships.gun_empty")
                );
            paintHud(gui, mc, status, Component.translatable("ship.yblk_ships.gun_help"));
            return;
        }

        ShipHardware hardware = hardware(mc);
        if (hardware == null) {
            return;
        }

        int elevation = Math.round(smoothElevation());
        int traverse = Math.round(smoothTraverse(hardware));
        Component status = litTicks > 0
            ? Component.translatable("ship.yblk_ships.gun_fuse")
            : Component.translatable(
                "ship.yblk_ships.gun_aim",
                elevation,
                traverse,
                powderShown,
                Component.translatable(hardware.loaded(slot) ? "ship.yblk_ships.gun_loaded" : "ship.yblk_ships.gun_empty")
            );
        paintHud(gui, mc, status, Component.translatable("ship.yblk_ships.gun_help"));
    }

    public static void render(PoseStack pose, float partial) {
        target = null;
        Minecraft mc = Minecraft.getInstance();
        if (!active() || !showLine || mc.player == null) {
            return;
        }

        boolean loaded;
        boolean limited;
        if (slot < 0) {
            Entity cannon = fieldCannon(mc);
            if (cannon == null) {
                return;
            }

            sampleField(mc, cannon, partial);
            loaded = fieldLoaded.test(cannon);
            float pitch = mc.player.getXRot();
            limited = pitch < FIELD_PITCH_UP - 0.5F || pitch > FIELD_PITCH_DOWN + 0.5F;
        } else {
            ShipHardware hardware = hardware(mc);
            if (hardware == null) {
                return;
            }

            sampleShip(mc, hardware, partial);
            loaded = hardware.loaded(slot);
            float rest = Mth.rotLerp(partial, hardware.vessel().yRotO, hardware.vessel().getYRot())
                + (hardware.point(slot).x < 0.0 ? 90.0F : -90.0F);
            limited = Math.abs(Mth.wrapDegrees(mc.player.getYRot() - rest)) > ShipHardware.TRAVERSE_LIMIT + 0.5F
                || -mc.player.getXRot() < ShipHardware.ELEVATION_MIN - 0.5F
                || -mc.player.getXRot() > ShipHardware.ELEVATION_MAX + 0.5F;
        }

        if (ARC.size() < 2) {
            return;
        }

        Vec3 normal = target == null ? null : target.normal();
        // The visible preview ends at the first surface, even over deep water.
        for (int i=1; i<ARC.size(); i++) {
            Vec3 from = ARC.get(i-1), to = ARC.get(i);
            if (to.y > from.y && i < ARC.size()-1) continue;
            if (i == ARC.size()-1 && target == null) to = to.add(to.subtract(from).normalize().scale(.005));
            var surface = mc.level.clip(new ClipContext(from, to, Block.COLLIDER, to.y > from.y ? Fluid.NONE : Fluid.ANY, mc.player));
            if (surface.getType() != Type.MISS) {
                target = null;
                normal = Vec3.atLowerCornerOf(surface.getDirection().getNormal());
                ARC.set(i, surface.getLocation());
                ARC.subList(i+1,ARC.size()).clear();
                break;
            }
        }

        float time = (mc.level == null ? 0.0F : mc.level.getGameTime()) + partial;
        Vec3 camera = mc.gameRenderer.getMainCamera().getPosition();
        pose.pushPose();
        pose.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        var last=pose.last();
        var body=RenderType.entityTranslucent(ShipyardHammer.TEXTURE);
        var halo=RenderType.entityTranslucentEmissive(ShipyardHammer.TEXTURE);
        var tiles = project(mc,normal);
        hatch(buffers.getBuffer(body),last,time,false,limited,loaded,tiles);
        buffers.endBatch(body);
        hatch(buffers.getBuffer(halo),last,time,true,limited,loaded,tiles);
        buffers.endBatch(halo);
        pose.popPose();
    }

    private static void paintHud(GuiGraphics gui, Minecraft mc, Component status, Component help) {
        // Keep the action bar, trajectory, and vanilla toast column unobstructed.
        int available=Math.max(130,gui.guiWidth()-186);
        float scale=Math.min(1F,available/(float)Math.max(1,mc.font.width(status)));
        var lines=mc.font.split(help,(int)(available/scale));
        int width=mc.font.width(status);
        for (var line:lines) width=Math.max(width,mc.font.width(line));
        gui.pose().pushPose();
        gui.pose().translate(13+width*scale/2,14,0);
        gui.pose().scale(scale,scale,1);
        int edge=width/2+7;
        gui.fill(-edge,-6,edge,13+lines.size()*11,0xCE101C24);
        gui.fill(-edge,-6,edge,-5,0xE2D6AE65);
        gui.drawCenteredString(mc.font,status,0,0,0xFFFFE6AC);
        int y=12;
        for (var line:lines) {
            gui.drawString(mc.font,line,-mc.font.width(line)/2,y,0xFFD4DDE0);
            y+=11;
        }
        gui.pose().popPose();
    }

    private static void tickField(Minecraft mc) {
        Entity cannon = fieldCannon(mc);
        if (cannon == null
            || mc.player == null
            || mc.screen != null
            || mc.player.isShiftKeyDown()
            || !mc.player.isAlive()
            || mc.player.getInventory().selected != lockedSlot) {
            stop();
            return;
        }

        if (powderHold > 0) powderHold--;
        else if (cannon instanceof ShipHardware.FieldCharge charge) powderShown = charge.powder();
        if (mc.player.getVehicle() == cannon) {
            if (!seated) restoreView(mc);
            seated = true;
            syncField(mc);
        } else if (seated || ++boardingTicks > 40 || mc.player.distanceToSqr(cannon) > 36.0) {
            stop();
            return;
        }

        if (!mc.options.keyAttack.isDown()) {
            attackDown = false;
        }

    }

    private static void syncField(Minecraft mc) {
        int elevation = Math.round(-Mth.clamp(mc.player.getXRot(), FIELD_PITCH_UP, FIELD_PITCH_DOWN));
        int bearing = Math.round(Mth.wrapDegrees(mc.player.getYRot()) * 100F);
        if (elevation == sentElevation && bearing == sentTraverse) return;
        // Stationary aim uses the two free bytes for an absolute signed bearing.
        sender.send(shipId, slot, ShipHardware.GUN_AIM, elevation, bearing >> 8, bearing & 255);
        sentElevation = elevation;
        sentTraverse = bearing;
    }

    private static void tryField(Minecraft mc) {
        if (mc.player == null
            || mc.screen != null
            || mc.player.isShiftKeyDown()
            || mc.player.isSpectator()
            || !mc.player.mayBuild()
            || !mc.player.getMainHandItem().isEmpty()
            || mc.player.isPassenger()
            || !(mc.hitResult instanceof EntityHitResult hit)
            || !FIELD_CANNON.equals(BuiltInRegistries.ENTITY_TYPE.getKey(hit.getEntity().getType()))) {
            return;
        }

        Entity cannon = hit.getEntity();
        if (!cannon.getPassengers().isEmpty()) {
            return;
        }

        entryYaw = cannon instanceof ShipHardware.FieldCharge saved ? saved.savedYaw() : cannon.getYRot();
        entryPitch = Mth.clamp(cannon.getXRot(), FIELD_PITCH_UP, FIELD_PITCH_DOWN);
        boardingTicks = 0;
        restoreView(mc);
        shipId = cannon.getId();
        slot = -1;
        lockedSlot = mc.player.getInventory().selected;
        powderShown = cannon instanceof ShipHardware.FieldCharge charge ? charge.powder() : 0;
        powderHold = 0;
        showLine = true;
        seated = false;
        sentElevation = Integer.MIN_VALUE;
        sentTraverse = Integer.MIN_VALUE;
        attackDown = false;
    }

    private static Entity fieldCannon(Minecraft mc) {
        if (mc.level == null || slot >= 0) {
            return null;
        }

        Entity entity = mc.level.getEntity(shipId);
        return entity != null && FIELD_CANNON.equals(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType())) ? entity : null;
    }

    private static void sampleShip(Minecraft mc, ShipHardware hardware, float partial) {
        Entity ship = hardware.vessel();
        float yaw = Mth.rotLerp(partial, ship.yRotO, ship.getYRot());
        Vec3 direction = hardware.aimDirection(slot, yaw, smoothElevation(), smoothTraverse(hardware));
        target = hardware.sampleFlight(hardware.muzzleAt(slot, direction, ship.getPosition(partial), yaw), direction.scale(ShipHardware.launchSpeed(powderShown)), ARC, true);
    }

    private static void sampleField(Minecraft mc, Entity cannon, float partial) {
        float pitch = Mth.clamp(mc.player.getViewXRot(partial), FIELD_PITCH_UP, FIELD_PITCH_DOWN);
        float yaw = mc.player.getViewYRot(partial);
        Vec3 direction = Vec3.directionFromRotation(pitch, yaw);
        Vec3 muzzle = cannon.getPosition(partial).add(0.0, 0.48, 0.0).add(direction.scale(1.05));
        Vec3 motion = cannon.getDeltaMovement();
        Vec3 velocity = direction.scale(ShipHardware.launchSpeed(powderShown)).add(motion.x, cannon.onGround() ? 0.0 : motion.y, motion.z);
        if (cannon.isPassenger()) {
            velocity = velocity.add(cannon.getRootVehicle().getDeltaMovement());
        }

        fly(mc, muzzle, velocity, cannon, speed -> speed.add(0.0, -0.1, 0.0).scale(0.98));
    }

    private static void fly(Minecraft mc, Vec3 start, Vec3 velocity, Entity ignore, java.util.function.UnaryOperator<Vec3> drag) {
        ARC.clear();
        ARC.add(start);
        if (mc.level == null) {
            return;
        }

        Vec3 point = start;
        Vec3 speed = velocity;
        for (int tick = 0; tick < 90 && speed.lengthSqr() > 1.0E-4; tick++) {
            Vec3 next = point.add(speed);
            var block = mc.level.clip(new ClipContext(point, next, Block.COLLIDER, Fluid.NONE, ignore));
            boolean blocked = block.getType() != Type.MISS && !(tick == 0 && block.getLocation().distanceToSqr(start) < 0.05);
            Vec3 limit = blocked ? block.getLocation() : next;
            HullStrike.Hit struck = HullStrike.clip(mc.level, point, limit, ignore);
            if (struck != null) {
                target = struck;
                ARC.add(struck.point());
                return;
            }

            if (blocked) {
                ARC.add(block.getLocation());
                return;
            }

            ARC.add(next);
            point = next;
            speed = drag.apply(speed);
        }
    }

    private static void tryBegin(Minecraft mc) {
        if (mc.player == null
            || mc.screen != null
            || mc.player.isShiftKeyDown()
            || mc.player.isSpectator()
            || !mc.player.mayBuild()
            || !mc.player.getMainHandItem().isEmpty()
            || !(mc.hitResult instanceof EntityHitResult hit)
            || !(hit.getEntity() instanceof CabinEntrance entrance)) {
            return;
        }

        int role = entrance.role();
        Entity hull = entrance.hull();
        int gun = role - 130;
        if (role < 130
            || role > 139
            || !(hull instanceof ShipHardware.Owner owner)
            || !owner.hardware().cannonSlot(gun)
            || hull.getControllingPassenger() == mc.player) {
            return;
        }

        ShipHardware hardware = owner.hardware();
        float yaw = hardware.restYaw(gun) + hardware.traverse(gun);
        entryYaw = yaw;
        entryPitch = -hardware.elevation(gun);
        boardingTicks = 0;
        restoreView(mc);
        shipId = hull.getId();
        slot = gun;
        lockedSlot = mc.player.getInventory().selected;
        powderShown = hardware.powder(gun);
        powderHold = 0;
        showLine = true;
        seated = mc.player.getVehicle() == hull;
        sentElevation = Integer.MIN_VALUE;
        sentTraverse = Integer.MIN_VALUE;
        attackDown = false;
    }

    private static ShipHardware hardware(Minecraft mc) {
        if (!active() || mc.level == null) {
            return null;
        }

        Entity entity = mc.level.getEntity(shipId);
        if (entity instanceof ShipHardware.Owner owner && owner.hardware().cannonSlot(slot)) {
            return owner.hardware();
        }

        return null;
    }

    private static boolean ready(Minecraft mc) {
        if (slot < 0) {
            Entity cannon = fieldCannon(mc);
            return cannon != null && fieldLoaded.test(cannon);
        }

        ShipHardware hardware = hardware(mc);
        return hardware != null && hardware.loaded(slot);
    }

    private static void drawBore(GuiGraphics gui) {
        int w = gui.guiWidth(), h = gui.guiHeight();
        int radius = Math.max(1, Math.min(w,h)*46/100);
        for (int y=0; y<h; y+=2) {
            int dy = y-h/2;
            int edge = w/2 - (int)Math.sqrt(Math.max(0, radius*radius-dy*dy));
            int bottom = Math.min(h,y+2);
            gui.fill(0,y,edge,bottom,0xF306080C);
            gui.fill(w-edge,y,w,bottom,0xF306080C);
            if (Math.abs(dy) >= radius) continue;
            int rim = dy > 0 ? 0xEB60564B : 0xEB302E30;
            gui.fill(edge,y,edge+3,bottom,rim);
            gui.fill(w-edge-3,y,w-edge,bottom,rim);
            gui.fill(edge+3,y,edge+7,bottom,0x8714181F);
            gui.fill(w-edge-7,y,w-edge-3,bottom,0x8714181F);
        }
    }

    private static void drawReticle(GuiGraphics gui) {
        int width = gui.guiWidth();
        int height = gui.guiHeight();
        int cx = width / 2;
        int cy = height / 2;
        int mark = 0xFFF6E2A8;
        gui.fill(cx - 6, cy, cx - 2, cy + 1, mark);
        gui.fill(cx + 2, cy, cx + 6, cy + 1, mark);
        gui.fill(cx, cy - 6, cx + 1, cy - 2, mark);
        gui.fill(cx, cy + 2, cx + 1, cy + 6, mark);
    }

    private static void hatch(VertexConsumer out, PoseStack.Pose pose, float time, boolean glow, boolean limited, boolean loaded, List<Tile> tiles) {
        int rgb=target!=null?0xFF527B:limited?0xFF6048:loaded?0x65F4EB:0x96B7C2;
        double spacing=.56;
        double next=.18+(time*.055)%spacing;
        Vec3 eye=Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        int alpha=glow?36+(int)(10*Math.sin(time*.14)):loaded?185:112;
        double scale=glow?1.12+.025*Math.cos(time*.32):1;
        for (Tile tile:tiles) {
            face(out,pose,tile.point,tile.normal.scale(glow?.021:.017),tile.u,tile.v,1,tile.bright?alpha:alpha/5,rgb);
        }
        for (int i=1;i<ARC.size();i++) {
            Vec3 from=ARC.get(i-1), to=ARC.get(i);
            double length=from.distanceTo(to);
            if(length<1E-6) continue;
            Vec3 forward=to.subtract(from).scale(1/length);
            Vec3 right=new Vec3(forward.z,0,-forward.x).normalize();
            if (right.lengthSqr()<.1) right=new Vec3(1,0,0);
            Vec3 up=forward.cross(right);
            while (next<length) {
                Vec3 center=from.add(forward.scale(next));
                double r=Mth.clamp(center.distanceTo(eye)*.0023,.043,.082);
                Vec3 a=forward.scale(.169*scale), b=right.scale(r*scale), c=up.scale(r*scale);
                for (int sign=-1;sign<=1;sign+=2) {
                    face(out,pose,center,a,b,c,sign,alpha,rgb);
                    face(out,pose,center,b,c,a,sign,alpha,rgb);
                    face(out,pose,center,c,a,b,sign,alpha,rgb);
                }
                next+=spacing;
            }
            next-=length;
        }
    }

    private static void face(VertexConsumer out,PoseStack.Pose pose,Vec3 center,Vec3 axis,Vec3 u,Vec3 v,
                             int sign,int alpha,int rgb) {
        Vec3 normal=axis.normalize().scale(sign);
        Vec3 mid=center.add(axis.scale(sign));
        for (int i=0;i<4;i++) {
            Vec3 p=mid.add(u.scale(i==0||i==3?-sign:sign)).add(v.scale(i<2?-1:1));
            out.addVertex(pose.pose(),(float)p.x,(float)p.y,(float)p.z)
                .setColor(rgb>>16,(rgb>>8)&255,rgb&255,alpha).setUv(.5F,.5F)
                .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(0xf000f0)
                .setNormal(pose,(float)normal.x,(float)normal.y,(float)normal.z);
        }
    }

    private record Tile(Vec3 point, Vec3 normal, Vec3 u, Vec3 v, boolean bright) {}

    // Project the same pixel grid once for both hologram passes. Leave unsupported cells empty.
    private static List<Tile> project(Minecraft mc, Vec3 normal) {
        if (normal == null) return List.of();
        Vec3 center = ARC.get(ARC.size()-1);
        var patch = target == null ? null :
            new com.yab1oko.yblkships.drakkar.HullSight.Patch(target.hull(),center,1.6);
        Vec3 up = Math.abs(normal.y)>.95 ? new Vec3(0,0,1) : new Vec3(0,1,0);
        Vec3 right = up.cross(normal).normalize();
        up = normal.cross(right);
        List<Tile> tiles = new ArrayList<>();
        for (int x=0;x<16;x++) for (int y=0;y<16;y++) {
            Vec3 pixel = center.add(right.scale((x-7.5)*.075)).add(up.scale((y-7.5)*.075));
            Vec3 point, n = normal;
            if (patch != null) {
                var contact = patch.trace(pixel.add(normal.scale(.45)),pixel.subtract(normal.scale(.65)));
                if (contact == null) continue;
                point = contact.point();
                n = contact.normal();
            } else {
                var hit = mc.level.clip(new ClipContext(pixel.add(normal.scale(1.05)),pixel.subtract(normal.scale(1.05)),
                    Block.COLLIDER,Fluid.ANY,mc.player));
                if (hit.getType()==Type.MISS || hit.isInside()) continue;
                point = hit.getLocation();
            }
            boolean bright = x==0 || y==0 || x==15 || y==15 || (Math.abs(x-7.5)<1 && Math.abs(y-7.5)<1);
            Vec3 u = up.cross(n).normalize().scale(.0376);
            tiles.add(new Tile(point,n,u,n.cross(u),bright));
        }
        return tiles;
    }
}
