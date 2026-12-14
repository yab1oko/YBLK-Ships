package com.yab1oko.yblkships.common.entity.vehiclehelper;

import com.google.common.collect.ImmutableSet;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.AbstractCompartmentEntity;
import com.yab1oko.yblkships.util.YblkShipsTags;
import java.util.ArrayList;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.function.ToIntFunction;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.flag.FeatureFlag;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.network.PlayMessages.SpawnEntity;
import oshi.util.tuples.Pair;

public class CompartmentType<T extends AbstractCompartmentEntity> extends EntityType<T> {
    private static final ArrayList<Pair<Supplier<? extends CompartmentType<? extends AbstractCompartmentEntity>>, Predicate<ItemStack>>> COMPARTMENT_TYPES = new ArrayList<>();
    @Nullable
    private final CompartmentType.StackCompartmentFactory<T> stackCompartmentFactory;
    private final CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory;

    public CompartmentType(
        CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory,
        MobCategory mobCategory,
        boolean serialize,
        boolean summon,
        boolean fireImmune,
        boolean canSpawnFarFromPlayer,
        ImmutableSet<Block> immuneTo,
        EntityDimensions dimensions,
        int clientTrackingRange,
        int updateInterval,
        FeatureFlagSet requiredFeatures,
        @Nullable CompartmentType.StackCompartmentFactory<T> stackCompartmentFactory
    ) {
        super(
            (entityType, level) -> null,
            mobCategory,
            serialize,
            summon,
            fireImmune,
            canSpawnFarFromPlayer,
            immuneTo,
            dimensions,
            clientTrackingRange,
            updateInterval,
            requiredFeatures
        );
        this.basicCompartmentFactory = basicCompartmentFactory;
        this.stackCompartmentFactory = stackCompartmentFactory;
    }

    public CompartmentType(
        CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory,
        MobCategory mobCategory,
        boolean serialize,
        boolean summon,
        boolean fireImmune,
        boolean canSpawnFarFromPlayer,
        ImmutableSet<Block> immuneTo,
        EntityDimensions dimensions,
        int clientTrackingRange,
        int updateInterval,
        FeatureFlagSet requiredFeatures,
        Predicate<EntityType<?>> velocityUpdateSupplier,
        ToIntFunction<EntityType<?>> trackingRangeSupplier,
        ToIntFunction<EntityType<?>> updateIntervalSupplier,
        @Nullable BiFunction<SpawnEntity, Level, T> customClientFactory,
        @Nullable CompartmentType.StackCompartmentFactory<T> stackCompartmentFactory
    ) {
        super(
            (entityType, level) -> null,
            mobCategory,
            serialize,
            summon,
            fireImmune,
            canSpawnFarFromPlayer,
            immuneTo,
            dimensions,
            clientTrackingRange,
            updateInterval,
            requiredFeatures,
            velocityUpdateSupplier,
            trackingRangeSupplier,
            updateIntervalSupplier,
            customClientFactory
        );
        this.basicCompartmentFactory = basicCompartmentFactory;
        this.stackCompartmentFactory = stackCompartmentFactory;
    }

    public static <S extends Supplier<? extends CompartmentType<?>>> S register(S compartmentTypeSupplier, Predicate<ItemStack> predicate) {
        COMPARTMENT_TYPES.add(new Pair(Objects.requireNonNull(compartmentTypeSupplier), Objects.requireNonNull(predicate)));
        return compartmentTypeSupplier;
    }

    public static Optional<CompartmentType<?>> fromStack(ItemStack itemStack) {
        if (!itemStack.is(YblkShipsTags.Items.CAN_PLACE_IN_COMPARTMENTS)) {
            return Optional.empty();
        } else {
            for (Pair<Supplier<? extends CompartmentType<? extends AbstractCompartmentEntity>>, Predicate<ItemStack>> predicatePair : COMPARTMENT_TYPES) {
                if (((Predicate)predicatePair.getB()).test(itemStack)) {
                    return Optional.of((CompartmentType<?>)((Supplier)predicatePair.getA()).get());
                }
            }

            return itemStack.getItem() instanceof BlockItem
                ? Optional.of((CompartmentType<?>)YblkShipsEntities.BLOCK_COMPARTMENT_ENTITY.get())
                : Optional.empty();
        }
    }

    @Nullable
    public T create(Level level) {
        return !this.isEnabled(level.enabledFeatures()) ? null : this.basicCompartmentFactory.create(this, level);
    }

    @Nullable
    public T create(Level level, ItemStack itemStack) {
        if (!this.isEnabled(level.enabledFeatures())) {
            return null;
        } else {
            return this.stackCompartmentFactory != null
                ? this.stackCompartmentFactory.create(this, level, itemStack)
                : this.basicCompartmentFactory.create(this, level);
        }
    }

    @FunctionalInterface
    public interface BasicCompartmentFactory<T extends AbstractCompartmentEntity> {
        @Nullable
        T create(CompartmentType<T> var1, Level var2);
    }

    public static class Builder<T extends AbstractCompartmentEntity> extends net.minecraft.world.entity.EntityType.Builder<T> {
        private final CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory;
        @Nullable
        private final CompartmentType.StackCompartmentFactory<T> stackCompartmentFactory;
        private Predicate<EntityType<?>> velocityUpdateSupplier = entityType -> true;
        private ToIntFunction<EntityType<?>> trackingRangeSupplier = entityType -> entityType.clientTrackingRange;
        private ToIntFunction<EntityType<?>> updateIntervalSupplier = entityType -> entityType.updateInterval;
        @Nullable
        private BiFunction<SpawnEntity, Level, T> customClientFactory;

        private Builder(
            CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory,
            @Nullable CompartmentType.StackCompartmentFactory<T> stackCompartmentFactory,
            MobCategory mobCategory
        ) {
            super(null, mobCategory);
            this.basicCompartmentFactory = basicCompartmentFactory;
            this.stackCompartmentFactory = stackCompartmentFactory;
        }

        public static <T extends AbstractCompartmentEntity> CompartmentType.Builder<T> of(
            CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory, CompartmentType.StackCompartmentFactory<T> stackCompartmentFactory
        ) {
            return new CompartmentType.Builder<>(basicCompartmentFactory, stackCompartmentFactory, MobCategory.MISC);
        }

        public static <T extends AbstractCompartmentEntity> CompartmentType.Builder<T> of(
            CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory,
            @Nullable CompartmentType.StackCompartmentFactory<T> stackCompartmentFactory,
            MobCategory mobCategory
        ) {
            return new CompartmentType.Builder<>(basicCompartmentFactory, stackCompartmentFactory, mobCategory);
        }

        public static <T extends AbstractCompartmentEntity> CompartmentType.Builder<T> createBasic(
            CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory
        ) {
            return createBasic(basicCompartmentFactory, MobCategory.MISC);
        }

        public static <T extends AbstractCompartmentEntity> CompartmentType.Builder<T> createBasic(
            CompartmentType.BasicCompartmentFactory<T> basicCompartmentFactory, MobCategory mobCategory
        ) {
            return of(basicCompartmentFactory, null, mobCategory);
        }

        public static <T extends AbstractCompartmentEntity> CompartmentType.Builder<T> createNothing2(MobCategory mobCategory) {
            return of((entityType, level) -> null, null, mobCategory);
        }

        public CompartmentType.Builder<T> sized(float pWidth, float pHeight) {
            return (CompartmentType.Builder<T>)super.sized(pWidth, pHeight);
        }

        public CompartmentType.Builder<T> noSummon() {
            return (CompartmentType.Builder<T>)super.noSummon();
        }

        public CompartmentType.Builder<T> noSave() {
            return (CompartmentType.Builder<T>)super.noSave();
        }

        public CompartmentType.Builder<T> fireImmune() {
            return (CompartmentType.Builder<T>)super.fireImmune();
        }

        public CompartmentType.Builder<T> immuneTo(Block... pBlocks) {
            return (CompartmentType.Builder<T>)super.immuneTo(pBlocks);
        }

        public CompartmentType.Builder<T> canSpawnFarFromPlayer() {
            return (CompartmentType.Builder<T>)super.canSpawnFarFromPlayer();
        }

        public CompartmentType.Builder<T> clientTrackingRange(int pClientTrackingRange) {
            return (CompartmentType.Builder<T>)super.clientTrackingRange(pClientTrackingRange);
        }

        public CompartmentType.Builder<T> updateInterval(int pUpdateInterval) {
            return (CompartmentType.Builder<T>)super.updateInterval(pUpdateInterval);
        }

        public CompartmentType.Builder<T> requiredFeatures(FeatureFlag... pRequiredFeatures) {
            return (CompartmentType.Builder<T>)super.requiredFeatures(pRequiredFeatures);
        }

        public CompartmentType.Builder<T> setUpdateInterval(int interval) {
            this.updateIntervalSupplier = t -> interval;
            return this;
        }

        public CompartmentType.Builder<T> setTrackingRange(int range) {
            this.trackingRangeSupplier = t -> range;
            return this;
        }

        public CompartmentType.Builder<T> setShouldReceiveVelocityUpdates(boolean value) {
            this.velocityUpdateSupplier = t -> value;
            return this;
        }

        public CompartmentType.Builder<T> setCustomClientFactory(BiFunction<SpawnEntity, Level, T> customClientFactory) {
            this.customClientFactory = customClientFactory;
            return this;
        }

        public CompartmentType<T> build(String key) {
            if (this.serialize) {
                Util.fetchChoiceType(References.ENTITY_TREE, key);
            }

            return new CompartmentType<>(
                this.basicCompartmentFactory,
                this.category,
                this.serialize,
                this.summon,
                this.fireImmune,
                this.canSpawnFarFromPlayer,
                this.immuneTo,
                this.dimensions,
                this.clientTrackingRange,
                this.updateInterval,
                this.requiredFeatures,
                this.velocityUpdateSupplier,
                this.trackingRangeSupplier,
                this.updateIntervalSupplier,
                this.customClientFactory,
                this.stackCompartmentFactory
            );
        }
    }

    @FunctionalInterface
    public interface StackCompartmentFactory<T extends AbstractCompartmentEntity> {
        @Nullable
        T create(CompartmentType<T> var1, Level var2, ItemStack var3);
    }
}
