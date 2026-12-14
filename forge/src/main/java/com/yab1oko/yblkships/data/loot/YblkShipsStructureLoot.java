package com.yab1oko.yblkships.data.loot;

import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.data.DataGenHelper;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.function.BiConsumer;
import net.minecraft.data.loot.LootTableSubProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.LootTable.Builder;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;

public class YblkShipsStructureLoot implements LootTableSubProvider {
    public static Builder rowboatStructureLoot(Item plankItem) {
        Builder lootTable = LootTable.lootTable();
        lootTable.withPool(DataGenHelper.lootPoolOf(plankItem, 0.0F, 16.0F).setRolls(ConstantValue.exactly(3.0F)));
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsBlocks.BOAT_FRAME_ANGLED.get(), 1.0F, 3.0F).setRolls(ConstantValue.exactly(3.0F)));
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsBlocks.OARLOCK.get(), 0.0F, 1.0F).setRolls(ConstantValue.exactly(2.0F)));
        lootTable.withPool(DataGenHelper.lootPoolOf(Items.SCAFFOLDING, 0.0F, 5.0F).setRolls(ConstantValue.exactly(2.0F)));
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsItems.OAR.get(), 0.0F, 1.0F).setRolls(ConstantValue.exactly(2.0F)));
        lootTable.withPool(DataGenHelper.lootPoolOf(Items.LEAD, 0.0F, 1.0F));
        return lootTable;
    }

    public static Builder sloopStructureLoot(Item plankItem) {
        Builder lootTable = LootTable.lootTable();
        lootTable.withPool(DataGenHelper.lootPoolOf(plankItem, 0.0F, 96.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsBlocks.BOAT_FRAME_ANGLED.get(), 1.0F, 3.0F).setRolls(ConstantValue.exactly(2.0F)));
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsBlocks.BOAT_FRAME_FLAT.get(), 3.0F, 7.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsBlocks.CLEAT.get(), 0.0F, 4.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf(Items.SCAFFOLDING, 0.0F, 5.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf(Items.SLIME_BALL, 8));
        lootTable.withPool(DataGenHelper.lootPoolOf(Items.LEAD));
        return lootTable;
    }

    public static Builder sloopHutStructureLoot(Item plankItem) {
        Builder lootTable = LootTable.lootTable();
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsBlocks.CLEAT.get(), 0.0F, 2.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsItems.ANCHOR.get()));
        lootTable.withPool(DataGenHelper.lootPoolOf(Items.SCAFFOLDING, 0.0F, 10.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf(Items.BREAD, 3.0F, 10.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf((ItemLike)YblkShipsItems.CANNONBALL.get(), 1.0F, 6.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf(Items.FLINT_AND_STEEL, 0.0F, 1.0F));
        lootTable.withPool(DataGenHelper.lootPoolOf(plankItem, 0.0F, 32.0F));
        return lootTable;
    }

    public void generate(BiConsumer<ResourceLocation, Builder> output) {
        for (VanillaWood wood : VanillaWood.values()) {
            output.accept(new ResourceLocation("yblk_ships", "structures/rowboat/" + wood.getSerializedName()), rowboatStructureLoot(wood.getDeckItem()));
            output.accept(new ResourceLocation("yblk_ships", "structures/sloop/" + wood.getSerializedName()), sloopStructureLoot(wood.getDeckItem()));
            output.accept(new ResourceLocation("yblk_ships", "structures/sloop_hut/" + wood.getSerializedName()), sloopHutStructureLoot(wood.getDeckItem()));
        }
    }
}
