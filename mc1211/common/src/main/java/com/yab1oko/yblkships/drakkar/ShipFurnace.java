package com.yab1oko.yblkships.drakkar;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.Vec3;

public final class ShipFurnace extends SimpleContainer {
    public final SimpleContainerData progress = new SimpleContainerData(4);
    private final Entity owner;
    private float experience;
    private boolean detached;

    public ShipFurnace(Entity owner) {
        super(3);
        this.owner = owner;
    }

    void invalidate() {
        detached = true;
    }

    public boolean stillValid(Player player) {
        return !detached && player.level() == owner.level() && this.owner.isAlive() && player.distanceToSqr(this.owner) < 64.0;
    }

    public static boolean supported(ItemStack fitting) {
        return fitting.is(Items.FURNACE) || fitting.is(Items.BLAST_FURNACE) || fitting.is(Items.SMOKER);
    }

    private static RecipeType<? extends AbstractCookingRecipe> recipes(ItemStack fitting) {
        if (fitting.is(Items.SMOKER)) {
            return RecipeType.SMOKING;
        } else {
            return fitting.is(Items.BLAST_FURNACE) ? RecipeType.BLASTING : RecipeType.SMELTING;
        }
    }

    public void tick(Level level, ItemStack fitting) {
        int burn = Math.max(0, this.progress.get(0) - 1);
        ItemStack input = this.getItem(0);
        ItemStack fuel = this.getItem(1);
        ItemStack output = this.getItem(2);
        AbstractCookingRecipe recipe = input.isEmpty()
            ? null
            : (AbstractCookingRecipe)level.getRecipeManager().getRecipeFor(recipes(fitting), new net.minecraft.world.item.crafting.SingleRecipeInput(input), level).map(net.minecraft.world.item.crafting.RecipeHolder::value).orElse(null);
        ItemStack result = recipe == null ? ItemStack.EMPTY : recipe.getResultItem(level.registryAccess());
        boolean space = !result.isEmpty()
            && (output.isEmpty() || ItemStack.isSameItemSameComponents(output, result) && output.getCount() + result.getCount() <= output.getMaxStackSize());
        if (burn == 0 && space && !fuel.isEmpty()) {
            burn = AbstractFurnaceBlockEntity.getFuel().getOrDefault(fuel.getItem(), 0);
            if (!fitting.is(Items.FURNACE)) {
                burn /= 2;
            }

            if (burn > 0) {
                this.progress.set(1, burn);
                Item remainder = fuel.getItem().getCraftingRemainingItem();
                fuel.shrink(1);
                if (fuel.isEmpty() && remainder != null) {
                    this.setItem(1, new ItemStack(remainder));
                }
            }
        }

        this.progress.set(0, burn);
        if (burn > 0 && space) {
            this.progress.set(3, recipe.getCookingTime());
            int cooked = this.progress.get(2) + 1;
            if (cooked >= recipe.getCookingTime()) {
                if (input.is(Items.WET_SPONGE) && this.getItem(1).is(Items.BUCKET)) {
                    this.setItem(1, new ItemStack(Items.WATER_BUCKET));
                }

                if (output.isEmpty()) {
                    this.setItem(2, result.copy());
                } else {
                    output.grow(result.getCount());
                }

                input.shrink(1);
                this.experience = this.experience + recipe.getExperience();
                cooked = 0;
            }

            this.progress.set(2, cooked);
        } else {
            this.progress.set(2, burn > 0 ? 0 : Math.max(0, this.progress.get(2) - 2));
        }
    }

    public void setItem(int slot, ItemStack stack) {
        if (slot == 0 && !ItemStack.isSameItemSameComponents(this.getItem(0), stack)) {
            this.progress.set(2, 0);
        }

        super.setItem(slot, stack);
    }

    public void awardExperience() {
        this.awardExperience(this.owner.position());
    }

    public void awardExperience(Vec3 at) {
        if (this.owner.level() instanceof ServerLevel level && this.experience > 0.0F) {
            int xp = (int)this.experience;
            if (level.random.nextFloat() < this.experience - xp) {
                xp++;
            }

            ExperienceOrb.award(level, at, xp);
            this.experience = 0.0F;
        }
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        NonNullList<ItemStack> slots = NonNullList.withSize(3, ItemStack.EMPTY);

        for (int i = 0; i < 3; i++) {
            slots.set(i, this.getItem(i));
        }

        ContainerHelper.saveAllItems(tag, slots, owner.registryAccess());
        tag.putFloat("xp", this.experience);

        for (int i = 0; i < 4; i++) {
            tag.putInt("progress" + i, this.progress.get(i));
        }

        return tag;
    }

    public void load(CompoundTag tag) {
        NonNullList<ItemStack> slots = NonNullList.withSize(3, ItemStack.EMPTY);
        com.yab1oko.yblkships.ShipStacks.loadCargo(tag, slots, owner.registryAccess());

        for (int i = 0; i < 3; i++) {
            this.setItem(i, (ItemStack)slots.get(i));
        }

        for (int i = 0; i < 4; i++) {
            this.progress.set(i, Math.max(0, tag.getInt("progress" + i)));
        }

        this.experience = Math.max(0.0F, tag.getFloat("xp"));
    }
}
