package com.yab1oko.yblkships.shipyard;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public final class BuildCosts implements Recipe<Container> {
    public static final ResourceLocation TYPE_ID = new ResourceLocation("yblk_ships", "construction_costs");
    public static final ResourceLocation RECIPE_ID = new ResourceLocation("yblk_ships", "shipyard");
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
        public BuildCosts fromJson(ResourceLocation id, JsonObject json) {
            int[] counts = (int[])BuildCosts.DEFAULTS.clone();

            for (int i = 0; i < BuildCosts.KEYS.length; i++) {
                if (json.has(BuildCosts.KEYS[i])) {
                    try {
                        counts[i] = json.get(BuildCosts.KEYS[i]).getAsBigDecimal().intValueExact();
                    } catch (RuntimeException var6) {
                        throw new JsonParseException(BuildCosts.KEYS[i] + " must be an integer", var6);
                    }

                    if (counts[i] < 1 || counts[i] > 64) {
                        throw new JsonParseException(BuildCosts.KEYS[i] + " must be between 1 and 64");
                    }
                }
            }

            return new BuildCosts(id, counts);
        }

        public BuildCosts fromNetwork(ResourceLocation id, FriendlyByteBuf buf) {
            int[] counts = new int[BuildCosts.KEYS.length];

            for (int i = 0; i < counts.length; i++) {
                counts[i] = buf.readVarInt();
            }

            return new BuildCosts(id, counts);
        }

        public void toNetwork(FriendlyByteBuf buf, BuildCosts recipe) {
            for (int count : recipe.counts) {
                buf.writeVarInt(count);
            }
        }
    };
    private final ResourceLocation id;
    private final int[] counts;

    private BuildCosts(ResourceLocation id, int[] counts) {
        this.id = id;
        this.counts = counts;
    }

    public static int count(Level level, int stage) {
        return level != null && level.getRecipeManager().byKey(RECIPE_ID).orElse(null) instanceof BuildCosts costs ? costs.counts[stage] : DEFAULTS[stage];
    }

    public boolean matches(Container container, Level level) {
        return false;
    }

    public boolean canCraftInDimensions(int width, int height) {
        return false;
    }

    public ItemStack assemble(Container container, RegistryAccess registryAccess) {
        return ItemStack.EMPTY;
    }

    public ItemStack getResultItem(RegistryAccess registryAccess) {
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
