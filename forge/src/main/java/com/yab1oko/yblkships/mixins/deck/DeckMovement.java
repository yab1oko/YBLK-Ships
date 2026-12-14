package com.yab1oko.yblkships.mixins.deck;

import com.yab1oko.yblkships.physics.DeckWalking;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ServerGamePacketListenerImpl.class})
abstract class DeckMovement {
    @Shadow
    public ServerPlayer f_9743_;
    @Shadow
    private boolean f_9736_;

    @Inject(
        method = {"tick"},
        at = {@At("HEAD")}
    )
    private void onSupportedDeck(CallbackInfo info) {
        if (DeckWalking.attached(this.f_9743_)) {
            this.f_9736_ = false;
        }
    }

    @Inject(
        method = {"tick"},
        at = {@At("TAIL")}
    )
    private void finishDeckMovement(CallbackInfo info) {
        if (DeckWalking.attached(this.f_9743_)) {
            this.f_9743_.setOnGround(true);
            this.f_9743_.fallDistance = 0.0F;
            this.f_9743_.setDeltaMovement(this.f_9743_.getDeltaMovement().multiply(1.0, 0.0, 1.0));
        }
    }

    @ModifyVariable(
        method = {"handleMovePlayer"},
        at = @At("HEAD"),
        argsOnly = true
    )
    private ServerboundMovePlayerPacket deckRelativeMovement(ServerboundMovePlayerPacket packet) {
        return (ServerboundMovePlayerPacket)(this.f_9743_.serverLevel().getServer().isSameThread() && DeckWalking.attached(this.f_9743_)
            ? new Rot(packet.getYRot(this.f_9743_.getYRot()), packet.getXRot(this.f_9743_.getXRot()), true)
            : packet);
    }
}
