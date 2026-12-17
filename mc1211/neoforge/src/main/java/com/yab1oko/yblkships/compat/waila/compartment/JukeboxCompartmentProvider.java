package com.yab1oko.yblkships.compat.waila.compartment;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.JukeboxCompartmentEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Component.Serializer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.level.block.JukeboxBlock;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IDisplayHelper;

public enum JukeboxCompartmentProvider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
    INSTANCE;

    private static final String TRACK_NAME_KEY = "TrackName";
    private static final ResourceLocation NAME = ResourceLocation.fromNamespaceAndPath("yblk_ships", "jukebox");

    public void appendTooltip(ITooltip tooltip, EntityAccessor entityAccessor, IPluginConfig iPluginConfig) {
        if (!(Boolean)((JukeboxCompartmentEntity)entityAccessor.getEntity()).getDisplayBlockState().getValue(JukeboxBlock.HAS_RECORD)) {
            tooltip.add(Component.translatable("tooltip.jade.empty"));
        } else {
            CompoundTag serverData = entityAccessor.getServerData();
            if (serverData.contains("TrackName", 8)) {
                Component trackName = Serializer.fromJson(serverData.getString("TrackName"),entityAccessor.getEntity().registryAccess());
                tooltip.add(Component.translatable("record.nowPlaying", new Object[]{IDisplayHelper.get().stripColor(trackName)}));
            }
        }
    }

    public void appendServerData(CompoundTag compoundTag, EntityAccessor entityAccessor) {
        ItemStack itemStack = ((JukeboxCompartmentEntity)entityAccessor.getEntity()).getTheItem();
        var access=entityAccessor.getEntity().registryAccess();
        var title=JukeboxSong.fromStack(access,itemStack).map(song->song.value().description()).orElse(itemStack.getHoverName());
        compoundTag.putString("TrackName",Serializer.toJson(title,access));
    }

    public ResourceLocation getUid() {
        return NAME;
    }
}
