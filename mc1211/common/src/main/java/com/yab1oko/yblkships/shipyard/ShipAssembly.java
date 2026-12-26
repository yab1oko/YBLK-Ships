package com.yab1oko.yblkships.shipyard;

import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.function.Predicate;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class ShipAssembly {
    public static final int LARGE_COMPLETE = 8;
    private static final String[] LARGE_PARTS = new String[]{"deck", "cabin", "foremast", "mainmast", "canvas", "rigging", "anchor", "helm"};
    private static final String[] LAUNCH_PARTS = new String[]{"deck", "oarlocks", "mainmast", "canvas", "oars"};
    private final Entity ship;
    private final ShipAssembly.Hull hull;
    private final EntityDataAccessor<Integer> key;
    private final int costs;

    public boolean twoMasts() {
        return this.costs == 20 || this.costs == 25;
    }

    public int stages() {
        return this.twoMasts() ? 8 : 5;
    }

    private int materialStep(int stage) {
        return this.twoMasts() && stage >= 3 ? stage - 1 : stage;
    }

    private int cost(int stage) {
        if (this.twoMasts() && stage >= 6) {
            return BuildCosts.count(this.ship.level(), stage == 6 ? 35 : 36);
        } else {
            int count = BuildCosts.count(this.ship.level(), this.costs + this.materialStep(stage));
            return this.twoMasts() && (stage == 2 || stage == 3) ? Math.max(1, stage == 2 ? (count + 1) / 2 : count / 2) : count;
        }
    }

    public String workName() {
        String[] parts = this.twoMasts() ? LARGE_PARTS : LAUNCH_PARTS;
        return parts[Math.min(this.stage(), parts.length - 1)];
    }

    public ShipAssembly(Entity ship, ShipAssembly.Hull hull, EntityDataAccessor<Integer> key, int costs) {
        this.ship = ship;
        this.hull = hull;
        this.key = key;
        this.costs = costs;
    }

    public int stage() {
        return (Integer)this.ship.getEntityData().get(this.key) & 15;
    }

    public void begin() {
        this.ship.getEntityData().set(this.key, 0);
    }

    private int paid() {
        return (Integer)this.ship.getEntityData().get(this.key) >>> 4;
    }

    public ItemStack requirement() {
        return this.ready() ? ItemStack.EMPTY : new ItemStack(this.nextMaterial(this.stage()), this.cost(this.stage()) - this.paid());
    }

    public boolean ready() {
        return this.stage() == this.stages();
    }

    public static ItemStack buildingStack(Player player, InteractionHand hand, Item material, boolean anySailColor) {
        return buildingStack(player, hand, stack -> stack.is(material) || anySailColor && SailWool.accepts(stack.getItem(), material, true));
    }

    public static boolean hasHammer(Player player) {
        return player.getMainHandItem().is(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "shipwright_hammer")));
    }

    /** Only the main-hand action can pay for a step. Callers must never interpret
     * an invalid payment as an empty-hand request to dismantle a frame. */
    public static ItemStack buildingStack(Player player, InteractionHand hand, Predicate<ItemStack> accepts) {
        if (hand != InteractionHand.MAIN_HAND || !player.mayBuild() || player.isSpectator() || !hasHammer(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack supplies = player.getOffhandItem();
        if (supplies.isEmpty() || !accepts.test(supplies)) return ItemStack.EMPTY;
        if (!player.level().isClientSide) {
            player.swing(hand, true);
            player.level().playSound(null, player.blockPosition(), SoundEvents.WOOD_HIT, SoundSource.PLAYERS, 0.8F, 0.9F);
        }
        return supplies;
    }

    public static InteractionResult missingTools(Player player) {
        if (!player.level().isClientSide) {
            player.displayClientMessage(Component.translatable("ship.yblk_ships.build_hands"), true);
        }
        // Consume the click on both sides so a rejected plank cannot be placed as a block.
        return InteractionResult.sidedSuccess(player.level().isClientSide);
    }

    /** Planking works directly from the hand. Fittings and manual launch supplies
     * still follow the shipwright's hammer rules. Never search the inventory. */
    public static ItemStack frameStack(Player player, InteractionHand hand, Predicate<ItemStack> accepts) {
        if (hand != InteractionHand.MAIN_HAND || !player.mayBuild() || player.isSpectator()) return ItemStack.EMPTY;
        ItemStack main = player.getMainHandItem();
        if (hasHammer(player)) return buildingStack(player, hand, accepts);
        ItemStack boards = main.isEmpty() ? player.getOffhandItem() : main;
        return boards.is(net.minecraft.tags.ItemTags.PLANKS) && accepts.test(boards) ? boards : ItemStack.EMPTY;
    }

    public static InteractionResult rejectedFrame(Player player) {
        if (hasHammer(player) || player.getMainHandItem().is(net.minecraft.tags.ItemTags.PLANKS)
                || player.getOffhandItem().is(net.minecraft.tags.ItemTags.PLANKS)) {
            if (!player.level().isClientSide) {
                player.displayClientMessage(Component.translatable("ship.yblk_ships.frame_boards"), true);
            }
            return InteractionResult.sidedSuccess(player.level().isClientSide);
        }
        return InteractionResult.PASS;
    }

    public InteractionResult build(Player player, InteractionHand hand) {
        if (this.ready() || !player.mayBuild()) {
            return InteractionResult.PASS;
        }
        if (this.ship.level().isClientSide) {
            return InteractionResult.SUCCESS;
        } else {
            int stage = this.stage();
            int paid = this.paid();
            Item material = this.nextMaterial(stage);
            ItemStack held = buildingStack(player, hand, material, this.materialStep(stage) == 3 && paid == 0);
            if (held.isEmpty()) return missingTools(player);
            int cost = this.cost(stage);
            if (this.materialStep(stage) == 3 ? SailWool.accepts(held.getItem(), material, paid == 0) : held.is(material)) {
                if (this.materialStep(stage) == 3 && paid == 0) {
                    this.hull.setSail(SailWool.color(held.getItem()));
                }

                if (!player.getAbilities().instabuild) {
                    held.shrink(1);
                }

                paid++;
                this.ship.playSound(SoundEvents.WOOD_PLACE, 0.8F, 1.0F);
                this.ship.getEntityData().set(this.key, paid >= cost ? stage + 1 : stage | paid << 4);
            }

            this.hint(player);
            return InteractionResult.CONSUME;
        }
    }

    private Item nextMaterial(int stage) {
        Item material = switch (this.materialStep(stage)) {
            case 0 -> this.hull.wood().getDeckItem();
            case 1 -> BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "watercraft_frame_full"));
            case 2 -> this.hull.wood().getStrippedLog();
            case 3 -> SailWool.item(this.hull.sail());
            default -> Items.LEAD;
            case 5 -> (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor"));
            case 6 -> (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "ship_wheel"));
        };
        if (this.ship instanceof FishingLaunch && (stage == 1 || stage == 4)) {
            material = (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", stage == 1 ? "oarlock" : "oar"));
        }

        return material;
    }

    public void hint(Player player) {
        if (!this.ready()) {
            player.displayClientMessage(
                Component.translatable(
                    "ship.yblk_ships.assembly_step",
                    new Object[]{
                        this.ship.getType().getDescription(),
                        this.stage() + 1,
                        this.stages(),
                        this.nextMaterial(this.stage()).getDescription(),
                        this.cost(this.stage()) - this.paid()
                    }
                ),
                true
            );
        }
    }

    public void save(CompoundTag tag) {
        tag.putInt("ShipyardFormat", 2);
        tag.putInt("ShipyardStage", this.stage());
        tag.putInt("ShipyardPaid", this.paid());
    }

    public void load(CompoundTag tag) {
        int stage = tag.contains("ShipyardStage") ? Mth.clamp(tag.getInt("ShipyardStage"), 0, this.stages()) : this.stages();
        int savedPaid = tag.getInt("ShipyardPaid");
        if (this.twoMasts() && tag.contains("ShipyardStage") && !tag.contains("ShipyardFormat")) {
            if (stage == 2 && savedPaid >= this.cost(2)) {
                savedPaid -= this.cost(2);
                stage = 3;
            } else if (stage >= 3) {
                stage = stage >= 5 ? this.stages() : stage + 1;
            }
        }

        int paid = stage == this.stages() ? 0 : Mth.clamp(savedPaid, 0, this.cost(stage) - 1);
        this.ship.getEntityData().set(this.key, stage | paid << 4);
    }

    public interface Hull {
        ShipAssembly assembly();

        VanillaWood wood();

        DyeColor sail();

        void setSail(DyeColor var1);
    }
}
