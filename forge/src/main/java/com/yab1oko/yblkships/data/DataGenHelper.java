package com.yab1oko.yblkships.data;

import java.util.Arrays;
import java.util.stream.Collectors;
import net.minecraft.advancements.critereon.StatePropertiesPredicate.Builder;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.FunctionUserBuilder;
import net.minecraft.world.level.storage.loot.functions.SetItemCountFunction;
import net.minecraft.world.level.storage.loot.predicates.ConditionUserBuilder;
import net.minecraft.world.level.storage.loot.predicates.LootItemBlockStatePropertyCondition;
import net.minecraft.world.level.storage.loot.providers.number.ConstantValue;
import net.minecraft.world.level.storage.loot.providers.number.UniformGenerator;

public final class DataGenHelper {
    private DataGenHelper() {
    }

    public static String langify(String serializedName) {
        return Arrays.stream(serializedName.split("_")).map(s -> Character.toUpperCase(s.charAt(0)) + s.substring(1)).collect(Collectors.joining(" "));
    }

    public static <T extends Comparable<T> & StringRepresentable, C extends ConditionUserBuilder<? extends C>> C matchProperty(
        C conditionBuilder, Block block, Property<T> property, T propertyValue
    ) {
        conditionBuilder.when(
            LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(Builder.properties().hasProperty(property, propertyValue))
        );
        return conditionBuilder;
    }

    public static <C extends ConditionUserBuilder<? extends C>> C matchProperty(C conditionBuilder, Block block, Property<Integer> property, int propertyValue) {
        conditionBuilder.when(
            LootItemBlockStatePropertyCondition.hasBlockStateProperties(block).setProperties(Builder.properties().hasProperty(property, propertyValue))
        );
        return conditionBuilder;
    }

    public static <F extends FunctionUserBuilder<? extends F>> F setCount(F functionBuilder, int count) {
        functionBuilder.apply(SetItemCountFunction.setCount(ConstantValue.exactly(count)));
        return functionBuilder;
    }

    public static <F extends FunctionUserBuilder<? extends F>> F setCount(F functionBuilder, int count, boolean add) {
        functionBuilder.apply(SetItemCountFunction.setCount(ConstantValue.exactly(count), add));
        return functionBuilder;
    }

    public static <F extends FunctionUserBuilder<? extends F>> F setCountBetween(F functionBuilder, float min, float max) {
        functionBuilder.apply(SetItemCountFunction.setCount(UniformGenerator.between(min, max)));
        return functionBuilder;
    }

    public static <F extends FunctionUserBuilder<? extends F>> F setCountBetween(F functionBuilder, float min, float max, boolean add) {
        functionBuilder.apply(SetItemCountFunction.setCount(UniformGenerator.between(min, max), add));
        return functionBuilder;
    }

    public static net.minecraft.world.level.storage.loot.LootPool.Builder lootPoolOf(ItemLike item) {
        return lootPoolOf(LootItem.lootTableItem(item));
    }

    public static net.minecraft.world.level.storage.loot.LootPool.Builder lootPoolOf(ItemLike item, int count) {
        return lootPoolOf(LootItem.lootTableItem(item), count);
    }

    public static net.minecraft.world.level.storage.loot.LootPool.Builder lootPoolOf(ItemLike item, float min, float max) {
        return lootPoolOf(LootItem.lootTableItem(item), min, max);
    }

    public static <E extends net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<? extends E>> net.minecraft.world.level.storage.loot.LootPool.Builder lootPoolOf(
        E entry
    ) {
        return LootPool.lootPool().add(entry);
    }

    public static <E extends net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<? extends E>> net.minecraft.world.level.storage.loot.LootPool.Builder lootPoolOf(
        E entry, int count
    ) {
        return setCount(LootPool.lootPool().add(entry), count);
    }

    public static <E extends net.minecraft.world.level.storage.loot.entries.LootPoolEntryContainer.Builder<? extends E>> net.minecraft.world.level.storage.loot.LootPool.Builder lootPoolOf(
        E entry, float min, float max
    ) {
        return setCountBetween(LootPool.lootPool().add(entry), min, max);
    }
}
