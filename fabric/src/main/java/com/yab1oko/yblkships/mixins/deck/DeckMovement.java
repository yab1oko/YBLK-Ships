package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.physics.DeckWalking;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ServerGamePacketListenerImpl.class})
abstract class DeckMovement implements DeckWalking.BoardingTeleport {
    @Shadow
    public ServerPlayer field_14140;
    @Shadow
    private boolean field_14131;

    @Shadow
    private Vec3 field_14119;

    @Override
    public Vec3 yblkShips$carryLanding(Vec3 previous, Vec3 current) {
        // A missing or replaced target ends tracking. Leave vanilla's teleport ID,
        // timeout and acknowledgement checks intact.
        if (field_14119 == null || !field_14119.equals(previous)) return null;
        field_14119 = current;
        return current;
    }

    @Inject(
        method = {"tick"},
        at = {@At("HEAD")}
    )
    private void onSupportedDeck(CallbackInfo info) {
        if (DeckWalking.attached(this.field_14140)) {
            this.field_14131 = false;
        }
    }

    @Inject(
        method = {"tick"},
        at = {@At("TAIL")}
    )
    private void finishDeckMovement(CallbackInfo info) {
        if (DeckWalking.attached(this.field_14140)) {
            this.field_14140.setOnGround(true);
            this.field_14140.fallDistance = 0.0F;
            this.field_14140.setDeltaMovement(this.field_14140.getDeltaMovement().multiply(1.0, 0.0, 1.0));
        }
    }

    @ModifyVariable(
        method = {"handleMovePlayer"},
        at = @At("HEAD"),
        argsOnly = true
    )
    private ServerboundMovePlayerPacket deckRelativeMovement(ServerboundMovePlayerPacket packet) {
        return (ServerboundMovePlayerPacket)(this.field_14140.serverLevel().getServer().isSameThread() && DeckWalking.attached(this.field_14140)
            ? new Rot(packet.getYRot(this.field_14140.getYRot()), packet.getXRot(this.field_14140.getXRot()), true)
            : packet);
    }
}
