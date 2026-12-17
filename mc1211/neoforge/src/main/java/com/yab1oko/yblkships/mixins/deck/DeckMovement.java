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
    public ServerPlayer player;
    @Shadow
    private boolean clientIsFloating;

    @Inject(
        method = {"tick"},
        at = {@At("HEAD")}
    )
    private void onSupportedDeck(CallbackInfo info) {
        if (DeckWalking.attached(this.player)) {
            this.clientIsFloating = false;
        }
    }

    @Inject(
        method = {"tick"},
        at = {@At("TAIL")}
    )
    private void finishDeckMovement(CallbackInfo info) {
        if (DeckWalking.attached(this.player)) {
            this.player.setOnGround(true);
            this.player.fallDistance = 0.0F;
            this.player.setDeltaMovement(this.player.getDeltaMovement().multiply(1.0, 0.0, 1.0));
        }
    }

    @ModifyVariable(
        method = {"handleMovePlayer"},
        at = @At("HEAD"),
        argsOnly = true
    )
    private ServerboundMovePlayerPacket deckRelativeMovement(ServerboundMovePlayerPacket packet) {
        return (ServerboundMovePlayerPacket)(this.player.serverLevel().getServer().isSameThread() && DeckWalking.attached(this.player)
            ? new Rot(packet.getYRot(this.player.getYRot()), packet.getXRot(this.player.getXRot()), true)
            : packet);
    }
}
