package com.yab1oko.yblkships.data.providers;

import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.data.DataGenHelper;
import com.yab1oko.yblkships.data.SmartLanguageProvider;
import java.util.Locale;
import net.minecraft.data.PackOutput;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.RegistryObject;

public class YblkShipsLanguageProvider extends SmartLanguageProvider {
    public YblkShipsLanguageProvider(PackOutput output) {
        super(output, "yblk_ships", "en_us");
    }

    @Override
    protected void addTranslations() {
        this.addTranslationsForBlocks();
        this.addTranslationsForItems();
        this.addTranslationsForEntities();
        this.add("creativetab.yblk_ships_tab", "YBLK Ships");
        this.add("block.yblk_ships.boat_frame", "Boat Frame");
        this.add("block.yblk_ships.thatch_roofing", "Thatch Roofing");
        this.add("entity.yblk_ships.kayak", "Kayak");
        this.add("entity.yblk_ships.vehicle_part_boat", "Boat Part");
        this.add("itemGroup.yblk_ships", "YBLK Ships");
        this.add("yblk_ships.failed_multiblock_detection", "No Valid Hull Structure Found");
        this.add("yblk_ships.config.server.windAffectsBoatsWithNoAnchor", "Wind Affects Boats With No Anchor");
        this.add("press_button", "Press");
        this.add("eject_passengers", "to eject");
        this.addTranslationsForJade();
    }

    private void addTranslationsForBlocks() {
        YblkShipsBlocks.WOODEN_BOAT_FRAME_FLAT
            .forEach(
                (wood, registryObject) -> this.addBlock(
                    registryObject, String.format(Locale.ROOT, "%s Flat Shipwright's Scaffolding", DataGenHelper.langify(wood.getSerializedName()))
                )
            );
        YblkShipsBlocks.WOODEN_BOAT_FRAME_ANGLED
            .forEach(
                (wood, registryObject) -> this.addBlock(
                    registryObject, String.format(Locale.ROOT, "%s Sloped Shipwright's Scaffolding", DataGenHelper.langify(wood.getSerializedName()))
                )
            );
        this.addBlock(YblkShipsBlocks.BOAT_FRAME_ANGLED, "Sloped Shipwright's Scaffolding");
        this.addBlock(YblkShipsBlocks.BOAT_FRAME_FLAT, "Flat Shipwright's Scaffolding");
        this.addBlock(YblkShipsBlocks.OARLOCK, "Oarlock");
        this.addBlock(YblkShipsBlocks.CLEAT, "Cleat");
    }

    private void addTranslationsForItems() {
        this.addItem(YblkShipsItems.CANNON, "Cannon");
        this.addItem(YblkShipsItems.CANNONBALL, "Cannonball");
        this.addItem(YblkShipsItems.ANCHOR, "Anchor");
        this.addEntityType(YblkShipsEntities.DINGHY, "Rowing Dinghy");
        this.addItem(YblkShipsItems.OAR, "Oar");
    }

    private void addTranslationsForEntities() {
        YblkShipsEntities.ROWBOATS
            .forEach(
                (wood, registryObject) -> this.addEntityType(
                    registryObject, String.format(Locale.ROOT, "%s Rowboat", DataGenHelper.langify(wood.getSerializedName()))
                )
            );
        YblkShipsEntities.SLOOPS
            .forEach(
                (wood, registryObject) -> this.addEntityType(
                    registryObject, String.format(Locale.ROOT, "%s Sloop", DataGenHelper.langify(wood.getSerializedName()))
                )
            );
        YblkShipsEntities.SLOOPS_UNDER_CONSTRUCTION
            .forEach(
                (wood, registryObject) -> this.addEntityType(
                    registryObject, String.format(Locale.ROOT, "%s Sloop", DataGenHelper.langify(wood.getSerializedName()))
                )
            );
        this.addEntityType(YblkShipsEntities.VEHICLE_PART, "Vehicle Part");
        this.addEntityType(YblkShipsEntities.VEHICLE_CLEAT_ENTITY, "Cleat");
        this.addEntityType(YblkShipsEntities.WINDLASS_SWITCH_ENTITY, "Windlass");
        this.addEntityType(YblkShipsEntities.SAIL_SWITCH_ENTITY, "Sail");
        this.addEntityType(YblkShipsEntities.VEHICLE_COLLIDER_ENTITY, "Vehicle");
        this.addEntityType(YblkShipsEntities.CONSTRUCTION_ENTITY, "Construction Entity");
        this.addEntityType(YblkShipsEntities.MAST_ENTITY, "Mast");
        this.addEntityType(YblkShipsEntities.ANCHOR_ENTITY, "Anchor");
        this.addEntityType(YblkShipsEntities.CANNONBALL_ENTITY, "Cannonball");
        this.addEntityType(YblkShipsEntities.CANNON_ENTITY, "Cannon");
        this.addEntityType(YblkShipsEntities.EMPTY_COMPARTMENT_ENTITY, "Empty Compartment");
        this.addEntityType(YblkShipsEntities.BLOCK_COMPARTMENT_ENTITY, "Block Compartment");
        this.addEntityType(YblkShipsEntities.BARREL_COMPARTMENT_ENTITY, "Barrel Compartment");
        this.addEntityType(YblkShipsEntities.CHEST_COMPARTMENT_ENTITY, "Chest Compartment");
        this.addEntityType(YblkShipsEntities.ENDER_CHEST_COMPARTMENT_ENTITY, "Ender Chest Compartment");
        this.addEntityType(YblkShipsEntities.SHULKER_BOX_COMPARTMENT_ENTITY, "Shulker Box Compartment");
        this.addEntityType(YblkShipsEntities.FURNACE_COMPARTMENT_ENTITY, "Furnace Compartment");
        this.addEntityType(YblkShipsEntities.BLAST_FURNACE_COMPARTMENT_ENTITY, "Blast Furnace Compartment");
        this.addEntityType(YblkShipsEntities.SMOKER_COMPARTMENT_ENTITY, "Smoker Compartment");
        this.addEntityType(YblkShipsEntities.BREWING_STAND_COMPARTMENT_ENTITY, "Brewing Stand Compartment");
        this.addEntityType(YblkShipsEntities.WORKBENCH_COMPARTMENT_ENTITY, "Workbench Compartment");
        this.addEntityType(YblkShipsEntities.STONECUTTER_COMPARTMENT_ENTITY, "Stonecutter Compartment");
        this.addEntityType(YblkShipsEntities.CARTOGRAPHY_TABLE_COMPARTMENT_ENTITY, "Cartography Table Compartment");
        this.addEntityType(YblkShipsEntities.SMITHING_TABLE_COMPARTMENT_ENTITY, "Smithing Table Compartment");
        this.addEntityType(YblkShipsEntities.GRINDSTONE_COMPARTMENT_ENTITY, "Grindstone Compartment");
        this.addEntityType(YblkShipsEntities.LOOM_COMPARTMENT_ENTITY, "Loom Compartment");
        this.addEntityType(YblkShipsEntities.NOTE_BLOCK_COMPARTMENT_ENTITY, "Note Block Compartment");
        this.addEntityType(YblkShipsEntities.JUKEBOX_COMPARTMENT_ENTITY, "Jukebox Compartment");
    }

    private void addTranslationsForJade() {
        this.add("config.jade.plugin_yblk_ships.jukebox", "Jukebox Compartment");
        this.add("config.jade.plugin_yblk_ships.note_block", "Note Block Compartment");
        this.add("config.jade.plugin_yblk_ships.furnace", "Furnace Compartment");
        this.add("config.jade.plugin_yblk_ships.brewing_stand", "Brewing Stand Compartment");
        this.add("config.jade.plugin_yblk_ships.block", "Block Compartment");
        this.add("yblk_ships.jade.compartment_block", "%s Compartment");
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return YblkShipsBlocks.BLOCKS.getEntries().stream().map(RegistryObject::get)::iterator;
    }

    @Override
    protected Iterable<Item> getKnownItems() {
        return YblkShipsItems.ITEMS.getEntries().stream().map(RegistryObject::get)::iterator;
    }

    @Override
    protected Iterable<EntityType<?>> getKnownEntityTypes() {
        return YblkShipsEntities.ENTITY_TYPES.getEntries().stream().map(RegistryObject::get)::iterator;
    }

    public interface TranslationWriter {
        void add(String var1, String var2);
    }
}
