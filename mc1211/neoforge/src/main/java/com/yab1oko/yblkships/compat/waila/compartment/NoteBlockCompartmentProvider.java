package com.yab1oko.yblkships.compat.waila.compartment;

import com.google.common.base.Joiner;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.NoteBlockCompartmentEntity;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import org.apache.commons.lang3.StringUtils;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;

public enum NoteBlockCompartmentProvider implements IEntityComponentProvider {
    INSTANCE;

    private static final String[] PITCH = new String[]{"F♯/G♭", "G", "G♯/A♭", "A", "A♯/B♭", "B", "C", "C♯/D♭", "D", "D♯/E♭", "E", "F"};
    private static final ChatFormatting[] OCTAVE = new ChatFormatting[]{ChatFormatting.WHITE, ChatFormatting.YELLOW, ChatFormatting.GOLD};
    private static final ResourceLocation NAME = ResourceLocation.fromNamespaceAndPath("yblk_ships", "note_block");

    public void appendTooltip(ITooltip tooltip, EntityAccessor entityAccessor, IPluginConfig iPluginConfig) {
        BlockState blockState = ((NoteBlockCompartmentEntity)entityAccessor.getEntity()).getDisplayBlockState();
        NoteBlockInstrument instrument = (NoteBlockInstrument)blockState.getValue(NoteBlock.INSTRUMENT);
        String key = "jade.instrument." + instrument.getSerializedName();
        String name;
        if (I18n.exists(key)) {
            name = I18n.get(key, new Object[0]);
        } else {
            name = Joiner.on(' ').join(Stream.of(instrument.getSerializedName().replace('_', ' ').split(" ")).map(StringUtils::capitalize).toList());
        }

        int note = (Integer)blockState.getValue(NoteBlock.NOTE);
        tooltip.add(Component.literal(name + " " + OCTAVE[note / PITCH.length] + PITCH[note % PITCH.length]));
    }

    public ResourceLocation getUid() {
        return NAME;
    }
}
