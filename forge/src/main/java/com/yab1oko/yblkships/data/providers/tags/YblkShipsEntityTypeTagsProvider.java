package com.yab1oko.yblkships.data.providers.tags;

import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.util.YblkShipsTags;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.HolderLookup.Provider;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.EntityTypeTagsProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.common.data.ExistingFileHelper;
import net.minecraftforge.registries.RegistryObject;
import org.jetbrains.annotations.Nullable;

public class YblkShipsEntityTypeTagsProvider extends EntityTypeTagsProvider {
    public YblkShipsEntityTypeTagsProvider(PackOutput packOutput, CompletableFuture<Provider> lookupProvider, @Nullable ExistingFileHelper existingFileHelper) {
        super(packOutput, lookupProvider, "yblk_ships", existingFileHelper);
    }

    protected void addTags(Provider provider) {
        this.tag(YblkShipsTags.Entities.SLOOPS).add((EntityType)YblkShipsEntities.SAILING_SLOOP.get());
        this.tag(YblkShipsTags.Entities.ROWBOATS).add((EntityType)YblkShipsEntities.DINGHY.get());
        this.tag(YblkShipsTags.Entities.VEHICLE_HELPERS)
            .add(
                new EntityType[]{
                    (EntityType)YblkShipsEntities.VEHICLE_PART.get(),
                    (EntityType)YblkShipsEntities.VEHICLE_CLEAT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.VEHICLE_COLLIDER_ENTITY.get(),
                    (EntityType)YblkShipsEntities.SAIL_SWITCH_ENTITY.get(),
                    (EntityType)YblkShipsEntities.ANCHOR_ENTITY.get(),
                    (EntityType)YblkShipsEntities.CONSTRUCTION_ENTITY.get(),
                    (EntityType)YblkShipsEntities.WINDLASS_SWITCH_ENTITY.get(),
                    (EntityType)YblkShipsEntities.MAST_ENTITY.get()
                }
            );
        this.tag(YblkShipsTags.Entities.COMPARTMENTS)
            .add(
                new EntityType[]{
                    (EntityType)YblkShipsEntities.EMPTY_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.BLOCK_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.BARREL_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.CHEST_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.ENDER_CHEST_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.SHULKER_BOX_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.FURNACE_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.BLAST_FURNACE_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.SMOKER_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.BREWING_STAND_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.WORKBENCH_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.STONECUTTER_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.CARTOGRAPHY_TABLE_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.SMITHING_TABLE_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.NOTE_BLOCK_COMPARTMENT_ENTITY.get(),
                    (EntityType)YblkShipsEntities.JUKEBOX_COMPARTMENT_ENTITY.get()
                }
            );
        this.tag(TagKey.create(Registries.ENTITY_TYPE, new ResourceLocation("carryon", "entity_blacklist")))
            .add((EntityType)YblkShipsEntities.CANNONBALL_ENTITY.get())
            .addTag(YblkShipsTags.Entities.SLOOPS)
            .addTag(YblkShipsTags.Entities.ROWBOATS)
            .addTag(YblkShipsTags.Entities.VEHICLE_HELPERS)
            .addTag(YblkShipsTags.Entities.COMPARTMENTS)
            .add(YblkShipsEntities.SLOOPS_UNDER_CONSTRUCTION.values().stream().map(RegistryObject::get).toArray(EntityType[]::new));
    }
}
