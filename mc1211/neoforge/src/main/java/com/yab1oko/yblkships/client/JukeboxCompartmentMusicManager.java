package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.JukeboxCompartmentEntity;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.EntityBoundSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.JukeboxSong;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public final class JukeboxCompartmentMusicManager {
    private static final Int2ObjectMap<SoundInstance> PLAYING_RECORDS = new Int2ObjectOpenHashMap();

    public static void playMusic(JukeboxCompartmentEntity entity, JukeboxSong recorditem) {
        Minecraft.getInstance().gui.setNowPlaying(recorditem.description());
        EntityBoundSoundInstance soundInstance = new EntityBoundSoundInstance(
            recorditem.soundEvent().value(), SoundSource.RECORDS, 2.0F, 1.0F, entity, entity.level().random.nextLong()
        );
        PLAYING_RECORDS.put(entity.getId(), soundInstance);
        Minecraft.getInstance().getSoundManager().play(soundInstance);
    }

    public static void stopMusic(JukeboxCompartmentEntity entity) {
        SoundInstance soundInstance = (SoundInstance)PLAYING_RECORDS.get(entity.getId());
        if (soundInstance != null) {
            Minecraft.getInstance().getSoundManager().stop(soundInstance);
            PLAYING_RECORDS.remove(entity.getId());
        }
    }
}
