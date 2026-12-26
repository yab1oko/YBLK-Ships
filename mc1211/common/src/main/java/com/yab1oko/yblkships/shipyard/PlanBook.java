package com.yab1oko.yblkships.shipyard;

import com.yab1oko.yblkships.common.block.AngledBoatFrameBlock;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

public final class PlanBook extends Item {
    public PlanBook() { super(new Properties().stacksTo(1)); }

    // Drafts live on the client. Only the confirmed footprint can affect placement.
    public record Guide(BlockPos center, int page, Map<BlockPos, BlockState> cells) {}
    private static final class Session {
        final net.minecraft.resources.ResourceKey<Level> world;
        Session(Player player) { world=player.level().dimension(); }
        BlockPos origin;
        Guide guide;
    }

    // Integrated servers can have a client player with the same entity ID.
    private static final Map<Player,Session> client = new WeakHashMap<>();
    private static final Map<Player,Session> server = new WeakHashMap<>();
    private static Session session(Player player) {
        var sessions=player.level().isClientSide ? client : server;
        var current=sessions.get(player);
        if(current==null || current.world!=player.level().dimension()) {
            current=new Session(player);
            sessions.put(player,current);
        }
        return current;
    }
    public static Guide guide(Player player) { return session(player).guide; }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        Player player = ctx.getPlayer();
        if (player == null) return InteractionResult.PASS;
        session(player).origin=ctx.getClickedPos().relative(ctx.getClickedFace());
        if (ctx.getLevel().isClientSide) com.yab1oko.yblkships.client.PlanScreen.useBook(true);
        return InteractionResult.sidedSuccess(ctx.getLevel().isClientSide);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        session(player).origin=null;
        if (level.isClientSide) com.yab1oko.yblkships.client.PlanScreen.useBook(false);
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand),level.isClientSide);
    }

    public static int select(Player player, int page) {
        if (page == -1) { session(player).guide=null; return 1; }
        BlockPos center = session(player).origin;
        return pin(player,page,center);
    }

    public static int pin(Player player,int page,BlockPos center) {
        if (page<0 || page>=ShipyardPlan.GUIDES.size()*4 || center==null
                || !player.level().isInWorldBounds(center)
                || !center.closerToCenterThan(player.getEyePosition(), 19)
                || !player.isHolding(s -> s.getItem() instanceof PlanBook)) return 0;
        session(player).guide=layout(center,page);
        return 1;
    }

    public static Guide layout(BlockPos center, int page) {
        var plan = ShipyardPlan.GUIDES.get(page/4);
        var rotation = Rotation.values()[page%4];
        Map<BlockPos,BlockState> cells = new LinkedHashMap<>();
        for (var piece : plan.pieces()) {
            int x = piece.x(), z = piece.z();
            if (plan.large() == null) { x -= plan.width()/2; z -= plan.length()/2; }
            var pos = center.offset(new BlockPos(x,piece.y(),z).rotate(rotation));
            BlockState state = piece.state();
            if (state.hasProperty(AngledBoatFrameBlock.FACING))
                state = state.setValue(AngledBoatFrameBlock.FACING,rotation.rotate(state.getValue(AngledBoatFrameBlock.FACING)));
            cells.put(pos,state);
        }
        return new Guide(center,page,Collections.unmodifiableMap(cells));
    }

    public static BlockState snap(BlockPlaceContext ctx, BlockState normal) {
        var player = ctx.getPlayer();
        if (player == null || player.isShiftKeyDown()) return normal;
        var guide = guide(player);
        var pos = ctx.getClickedPos();
        if (guide == null || !guide.center.closerThan(pos,13)) return normal;
        var goal = guide.cells.get(pos);
        var facing = AngledBoatFrameBlock.FACING;
        if (goal == null || pos.getY()!=guide.center.getY() || goal.hasProperty(facing)!=normal.hasProperty(facing)) {
            if (player.level().isClientSide) player.displayClientMessage(Component.translatable("plan.yblk_ships.miss"),true);
            return null;
        }
        if (!normal.hasProperty(facing)) return normal;
        return normal.setValue(facing,goal.getValue(facing))
            .setValue(AngledBoatFrameBlock.SHAPE,goal.getValue(AngledBoatFrameBlock.SHAPE));
    }
}
