package com.yab1oko.yblkships.common.block;

import com.yab1oko.yblkships.shipyard.BuildCosts;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** Only unfinished payments need storage. The frame block state owns completed steps. */
final class FrameProgress extends SavedData {
    private record Payment(Item wood, int count, int refundable) {}
    private final Map<Long, Payment> partial = new HashMap<>();

    private static FrameProgress get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(FrameProgress::new,(tag,provider)->FrameProgress.load(tag),null), "yblk_frame_payments");
    }

    private static FrameProgress load(CompoundTag root) {
        FrameProgress data = new FrameProgress();
        for (Tag entry : root.getList("payments", Tag.TAG_COMPOUND)) {
            CompoundTag tag = (CompoundTag)entry;
            ResourceLocation id = ResourceLocation.tryParse(tag.getString("wood"));
            int count = tag.getInt("count");
            if (id != null && count > 0 && count < 64) {
                BuiltInRegistries.ITEM.getOptional(id).ifPresent(item ->
                    data.partial.put(tag.getLong("pos"), new Payment(item, count, Math.min(count, tag.getInt("refundable")))));
            }
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag root, net.minecraft.core.HolderLookup.Provider provider) {
        ListTag entries = new ListTag();
        partial.forEach((pos, payment) -> {
            CompoundTag tag = new CompoundTag();
            tag.putLong("pos", pos);
            tag.putString("wood", BuiltInRegistries.ITEM.getKey(payment.wood()).toString());
            tag.putInt("count", payment.count());
            tag.putInt("refundable", payment.refundable());
            entries.add(tag);
        });
        root.put("payments", entries);
        return root;
    }

    static void clear(Level level, BlockPos pos) {
        if (level instanceof ServerLevel server) {
            FrameProgress data = get(server);
            if (data.partial.remove(pos.asLong()) != null) data.setDirty();
        }
    }

    static Item pending(Level level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) return null;
        Payment payment = get(server).partial.get(pos.asLong());
        return payment == null ? null : payment.wood();
    }

    static boolean undo(Level level, BlockPos pos, Player player) {
        if (!(level instanceof ServerLevel server)) return false;
        FrameProgress data = get(server);
        Payment payment = data.partial.get(pos.asLong());
        if (payment == null) return false;
        if (payment.refundable() > 0 && !player.getAbilities().instabuild) {
            player.getInventory().placeItemBackInInventory(new ItemStack(payment.wood()));
        }
        if (payment.count() == 1) clear(level, pos);
        else data.partial.put(pos.asLong(), new Payment(payment.wood(), payment.count() - 1, Math.max(0, payment.refundable() - 1)));
        data.setDirty();
        return true;
    }

    static boolean advance(Level level, BlockPos pos, Player player, ItemStack stack, boolean angled) {
        if (!(level instanceof ServerLevel server)) return false;
        int price = BuildCosts.count(level, angled ? 11 : 12);
        FrameProgress data = get(server);
        Payment prior = data.partial.get(pos.asLong());
        if (prior != null && !stack.is(prior.wood())) {
            player.displayClientMessage(prior.wood().getDescription(), true);
            return false;
        }
        Item wood = stack.getItem();
        int paid = prior == null ? 1 : prior.count() + 1;
        if (!player.getAbilities().instabuild) stack.shrink(1);
        if (paid >= price) {
            clear(level, pos);
            return true;
        }
        int refundable = (prior == null ? 0 : prior.refundable()) + (player.getAbilities().instabuild ? 0 : 1);
        data.partial.put(pos.asLong(), new Payment(wood, paid, refundable));
        data.setDirty();
        player.displayClientMessage(wood.getDescription().copy().append(" " + paid + "/" + price), true);
        return false;
    }
}
