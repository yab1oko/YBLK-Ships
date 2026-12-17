package com.yab1oko.yblkships.shipyard;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public final class BuildCosts implements Recipe<RecipeInput> {
    public static final ResourceLocation TYPE_ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "construction_costs");
    public static final ResourceLocation RECIPE_ID = ResourceLocation.fromNamespaceAndPath("yblk_ships", "shipyard");
    public static final RecipeType<BuildCosts> TYPE = new RecipeType<BuildCosts>() {};
    private static final String[] KEYS = new String[]{
        "keel",
        "deck",
        "bowsprit",
        "mast",
        "boom",
        "mainsail",
        "jib",
        "stern_rails",
        "bow_rails",
        "anchor",
        "rigging",
        "angled_planks_per_step",
        "flat_planks_per_step",
        "drakkar_planks",
        "drakkar_oars",
        "drakkar_mast",
        "drakkar_sail",
        "drakkar_rigging",
        "drakkar_shields",
        "drakkar_anchor",
        "coaster_deck",
        "coaster_rails",
        "coaster_masts",
        "coaster_sails",
        "coaster_rigging",
        "brig_deck",
        "brig_rails",
        "brig_masts",
        "brig_sails",
        "brig_rigging",
        "launch_deck",
        "launch_oarlocks",
        "launch_mast",
        "launch_sail",
        "launch_oars",
        "large_anchor",
        "large_helm"
    };
    private static final int[] DEFAULTS = new int[]{
        8, 20, 6, 12, 8, 16, 8, 8, 8, 1, 8, 1, 1, 24, 8, 3, 12, 2, 10, 1, 24, 6, 4, 12, 3, 48, 10, 6, 24, 6, 8, 2, 1, 4, 2, 1, 1
    };
    public static final RecipeSerializer<BuildCosts> SERIALIZER = new RecipeSerializer<BuildCosts>() {
        public com.mojang.serialization.MapCodec<BuildCosts> codec() {
            var count=com.mojang.serialization.Codec.intRange(1,64);
            return new com.mojang.serialization.MapCodec<>() {
                @Override public <T> java.util.stream.Stream<T> keys(com.mojang.serialization.DynamicOps<T> ops) {
                    return java.util.Arrays.stream(KEYS).map(ops::createString);
                }
                @Override public <T> com.mojang.serialization.DataResult<BuildCosts> decode(com.mojang.serialization.DynamicOps<T> ops,com.mojang.serialization.MapLike<T> input) {
                    int[] counts=DEFAULTS.clone();
                    for(int i=0;i<KEYS.length;i++) {
                        T value=input.get(KEYS[i]);
                        if(value==null) continue;
                        var result=count.parse(ops,value);
                        if(result.error().isPresent()) return com.mojang.serialization.DataResult.error(()->result.error().orElseThrow().message());
                        counts[i]=result.getOrThrow();
                    }
                    return com.mojang.serialization.DataResult.success(new BuildCosts(RECIPE_ID,counts));
                }
                @Override public <T> com.mojang.serialization.RecordBuilder<T> encode(BuildCosts value,com.mojang.serialization.DynamicOps<T> ops,com.mojang.serialization.RecordBuilder<T> prefix) {
                    for(int i=0;i<KEYS.length;i++) prefix.add(KEYS[i],ops.createInt(value.counts[i]));
                    return prefix;
                }
            };
        }

        public net.minecraft.network.codec.StreamCodec<net.minecraft.network.RegistryFriendlyByteBuf,BuildCosts> streamCodec() {
            return net.minecraft.network.codec.StreamCodec.of((buf,recipe)->{
                for (int count:recipe.counts) buf.writeVarInt(count);
            }, buf->{
                int[] counts = new int[KEYS.length];
                for(int i=0;i<counts.length;i++) counts[i]=buf.readVarInt();
                return new BuildCosts(RECIPE_ID,counts);
            });
        }
    };
    private final ResourceLocation id;
    private final int[] counts;

    private BuildCosts(ResourceLocation id, int[] counts) {
        this.id = id;
        this.counts = counts;
    }

    public static int count(Level level, int stage) {
        return level != null && level.getRecipeManager().byKey(RECIPE_ID).map(net.minecraft.world.item.crafting.RecipeHolder::value).orElse(null) instanceof BuildCosts costs ? costs.counts[stage] : DEFAULTS[stage];
    }

    public boolean matches(RecipeInput container, Level level) {
        return false;
    }

    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    public ItemStack assemble(RecipeInput container, net.minecraft.core.HolderLookup.Provider registryAccess) {
        return ItemStack.EMPTY;
    }

    public ItemStack getResultItem(net.minecraft.core.HolderLookup.Provider registryAccess) {
        return ItemStack.EMPTY;
    }

    public boolean isSpecial() {
        return true;
    }

    public ResourceLocation getId() {
        return this.id;
    }

    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER;
    }

    public RecipeType<?> getType() {
        return TYPE;
    }
}
