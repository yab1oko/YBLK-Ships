package com.yab1oko.yblkships.fabric.mixins;

import com.yab1oko.yblkships.fabric.DeckWalking;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({ServerGamePacketListenerImpl.class})
abstract class DeckMovement {
    @Shadow
    public ServerPlayer player;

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
