package com.yab1oko.yblkships.shipyard;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.util.VanillaWood;
import com.yab1oko.yblkships.shipyard.ShipyardPlan.Piece;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.builder.IRecipeSlotBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;

@JeiPlugin
public final class ShipyardJei implements IModPlugin {
    private static final RecipeType<ShipyardPlan> TYPE = RecipeType.create("yblk_ships", "shipyard", ShipyardPlan.class);

    private static Item item(String name) {
        return (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", name));
    }

    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath("yblk_ships", "shipyard_jei");
    }

    public void registerCategories(IRecipeCategoryRegistration reg) {
        reg.addRecipeCategories(new IRecipeCategory[]{new ShipyardJei.Category(reg.getJeiHelpers().getGuiHelper())});
    }

    public void registerRecipeCatalysts(IRecipeCatalystRegistration reg) {
        reg.addRecipeCatalyst(new ItemStack(item("watercraft_frame_angled")), new RecipeType[]{TYPE});
        reg.addRecipeCatalyst(new ItemStack(item("watercraft_frame_full")), new RecipeType[]{TYPE});
        reg.addRecipeCatalyst(new ItemStack(item("watercraft_frame_flat")), new RecipeType[]{TYPE});
    }

    public void registerRecipes(IRecipeRegistration reg) {
        reg.addRecipes(
            TYPE,
            ShipyardPlan.GUIDES
        );
    }

    private static final class Category implements IRecipeCategory<ShipyardPlan> {
        private final IDrawable background;
        private final IDrawable icon;
        private final Map<ShipyardPlan, List<Piece>> previews = new HashMap<>();

        private enum Layer {
            ALL, FRAMES, FITTINGS;

            boolean shows(Piece piece) {
                return this == ALL || (this == FRAMES) == (piece.y() == 0);
            }

            Component label() {
                return Component.translatable("jei.yblk_ships.layer." + name().toLowerCase(Locale.ROOT));
            }
        }

        private final Map<ShipyardPlan, Layer> layers = new HashMap<>();

        Category(IGuiHelper gui) {
            this.background = gui.createBlankDrawable(178, 152);
            this.icon = gui.createDrawableItemStack(new ItemStack(ShipyardJei.item("watercraft_frame_angled")));
        }

        public RecipeType<ShipyardPlan> getRecipeType() {
            return ShipyardJei.TYPE;
        }

        public IDrawable getIcon() {
            return this.icon;
        }

        public IDrawable getBackground() {
            return this.background;
        }

        public Component getTitle() {
            return Component.translatable("jei.yblk_ships.shipyard");
        }

        private boolean cabin(ShipyardPlan p) {
            return p.large() == LargeShipPlan.BRIG || p.large() == LargeShipPlan.COASTER;
        }

        private Item[] supplies(ShipyardPlan p) {
            if (p.large() == LargeShipPlan.FISHING_LAUNCH) {
                return new Item[]{
                    ShipyardJei.item("watercraft_frame_flat"),
                    ShipyardJei.item("watercraft_frame_angled"),
                    p.wood().getDeckItem(),
                    p.wood().getStrippedLog(),
                    ShipyardJei.item("oarlock"),
                    Items.WHITE_WOOL,
                    ShipyardJei.item("oar"), ShipyardJei.item("cleat")
                };
            } else if (p.large() != null) {
                return new Item[]{
                    ShipyardJei.item("watercraft_frame_flat"),
                    ShipyardJei.item("watercraft_frame_angled"),
                    p.wood().getDeckItem(),
                    p.wood().getStrippedLog(),
                    ShipyardJei.item("watercraft_frame_full"),
                    Items.WHITE_WOOL,
                    Items.LEAD,
                    ShipyardJei.item("anchor"),
                    ShipyardJei.item("ship_wheel"), ShipyardJei.item("cleat")
                };
            } else if (p.drakkar()) {
                return new Item[]{
                    ShipyardJei.item("watercraft_frame_flat"),
                    ShipyardJei.item("watercraft_frame_angled"),
                    ShipyardJei.item("oarlock"),
                    p.wood().getDeckItem(),
                    p.wood().getStrippedLog(),
                    ShipyardJei.item("oar"),
                    Items.WHITE_WOOL,
                    Items.LEAD,
                    ShipyardJei.item("anchor")
                };
            } else {
                return p.sloop()
                    ? new Item[]{
                        ShipyardJei.item("watercraft_frame_angled"),
                        ShipyardJei.item("watercraft_frame_flat"),
                        ShipyardJei.item("cleat"),
                        p.wood().getDeckItem(),
                        p.wood().getStrippedLog(),
                        Items.WHITE_WOOL,
                        p.wood().getRailing(),
                        ShipyardJei.item("anchor"),
                        Items.LEAD
                    }
                    : new Item[]{ShipyardJei.item("watercraft_frame_angled"), ShipyardJei.item("watercraft_frame_flat"), ShipyardJei.item("oarlock"), p.wood().getDeckItem(), ShipyardJei.item("oar")};
            }
        }

        public void setRecipe(IRecipeLayoutBuilder layout, ShipyardPlan p, IFocusGroup focuses) {
            Item[] items = this.supplies(p);

            for (int i = 0; i < items.length; i++) {
                IRecipeSlotBuilder slot = layout.addSlot(RecipeIngredientRole.INPUT, 2 + 35 * (i % 5), 99 + 19 * (i / 5));
                final int index = i;
                slot.addTooltipCallback((view, lines) -> view.getDisplayedItemStack().ifPresent(stack -> {
                    if (index == 4 && cabin(p)) lines.add(Component.translatable("jei.yblk_ships.cabin_detail"));
                    int need = quantities(p)[index];
                    int have = Minecraft.getInstance().player.getInventory().countItem(stack.getItem());
                    lines.add(Component.translatable("chart.yblk_ships.stock", have, need, Math.max(0,need-have))
                        .withStyle(have>=need ? net.minecraft.ChatFormatting.GREEN : net.minecraft.ChatFormatting.RED));
                }));
                if (items[i] == ShipyardJei.item("cleat")) {
                    int quantity = quantities(p)[index];
                    slot.addItemStack(new ItemStack(items[i], quantity));
                } else if (items[i] == Items.WHITE_WOOL) {
                    for (DyeColor color : DyeColor.values()) {
                        slot.addItemStack(new ItemStack(SailWool.item(color)));
                    }
                } else if (items[i] != p.wood().getDeckItem() && items[i] != p.wood().getStrippedLog() && items[i] != p.wood().getRailing()) {
                    slot.addItemStack(new ItemStack(items[i]));
                } else {
                    for (VanillaWood wood : VanillaWood.values()) {
                        if (p.large() != null || !wood.withstandsLava()) {
                            Item alternative = items[i] == p.wood().getDeckItem()
                                ? wood.getDeckItem()
                                : (items[i] == p.wood().getRailing() ? wood.getRailing() : wood.getStrippedLog());
                            slot.addItemStack(new ItemStack(alternative));
                        }
                    }
                }
            }
        }

        private int cost(int stage) {
            return BuildCosts.count(Minecraft.getInstance().level, stage);
        }

        public void draw(ShipyardPlan p, IRecipeSlotsView slots, GuiGraphics g, double mx, double my) {
            Font font = Minecraft.getInstance().font;
            g.drawString(
                font,
                Component.translatable(
                    p.large() != null
                        ? "entity.yblk_ships." + p.large().name().toLowerCase(Locale.ROOT)
                        : (p.drakkar() ? "entity.yblk_ships.drakkar" : (p.sloop() ? "jei.yblk_ships.sloop" : "jei.yblk_ships.rowboat"))
                ),
                2,
                2,
                -13355980,
                false
            );
            this.drawHull(p, g);
            if (cabin(p) && ((mx >= 141 && mx < 176 && my >= 98 && my < 116)
                    || (mx >= 85 && my >= 138 && my < 151))) {
                // Project the same second-stage work point used by the assembly hammer.
                int[] point = (p.large() == LargeShipPlan.BRIG ? WorkPoint.BRIG : WorkPoint.COASTER).point(2);
                float span = p.width()+p.length();
                float size = Math.min(24F, Math.min(210F/span,75F/(.354F*span+1.74F)));
                int x = 89 - Math.round(size*.7071F*point[2]/16F);
                int y = 56 + Math.round(size*(.35355F*point[2]-.866F*point[1])/16F);
                g.pose().pushPose();
                g.pose().translate(0,0,180);
                // Connect the elevated work point to its footprint on the frame.
                int base = 56 + Math.round(size*.35355F*point[2]/16F);
                for (int dy=-3;dy<=3;dy++) {
                    int half = 7-2*Math.abs(dy);
                    g.fill(x-half,base+dy,x+half+1,base+dy+1,0xCFFFAD24);
                }
                g.fill(x-2,y-8,x+3,base-3,0xff48311d);
                g.fill(x-1,y-7,x+2,base-3,0xffffcd4c);
                for (int i=0;i<5;i++)
                    g.fill(x-4+i,base-5+i,x+5-i,base-4+i,0xffffdf69);
                g.renderItem(new ItemStack(ShipyardJei.item("watercraft_frame_full")),x-8,y-23);
                g.pose().popPose();
            }
            g.fill(2, 138, 82, 150, 0xff594630);
            g.drawCenteredString(font, layers.getOrDefault(p, Layer.ALL).label(), 42, 140, 0xffffffff);
            if (cabin(p)) g.drawString(font, Component.translatable("jei.yblk_ships.cabin"), 86, 140, 0xff34302b, false);
            int[] counts = quantities(p);
            var inputs = slots.getSlotViews(RecipeIngredientRole.INPUT);
            for (int i=0; i<Math.min(counts.length,inputs.size()); i++) {
                var stack = inputs.get(i).getDisplayedItemStack().orElse(ItemStack.EMPTY);
                int have = Minecraft.getInstance().player.getInventory().countItem(stack.getItem());
                int color = have >= counts[i] ? 0xff326831 : 0xffa23320;
                int x = 19 + 35*(i%5), y = 103 + 19*(i/5);
                if (stack.is(ShipyardJei.item("cleat"))) g.fill(x-17,y+12,x-1,y+14,color);
                else g.drawString(font,Integer.toString(counts[i]),x,y,color,false);
            }
        }

        private int[] quantities(ShipyardPlan p) {
            LayoutCounts layout = layoutCounts.computeIfAbsent(p, plan -> {
                int flat = 0, sides = 0, fittings = 0;
                for (Piece part : previews.computeIfAbsent(plan, ShipyardPlan::pieces)) {
                    if (part.y() != 0) fittings++;
                    else if (part.state().hasProperty(com.yab1oko.yblkships.common.block.AngledBoatFrameBlock.FACING)) sides++;
                    else flat++;
                }
                return new LayoutCounts(flat, sides, fittings);
            });
            int planks = 4 * (layout.flat * cost(12) + layout.sides * cost(11));
            if (p.drakkar()) {
                return new int[]{layout.flat, layout.sides, layout.fittings, planks + cost(13),
                    cost(15), cost(14), cost(16), cost(17), cost(19)};
            }
            if (p.sloop()) {
                return new int[]{layout.sides, layout.flat, layout.fittings, planks + cost(1),
                    cost(0) + cost(2) + cost(3) + cost(4), cost(5) + cost(6), cost(7) + cost(8), cost(9), cost(10)};
            }
            if (p.large() == null) return new int[]{layout.sides, layout.flat, layout.fittings, planks, 2};
            if (p.large() == LargeShipPlan.FISHING_LAUNCH) {
                return new int[]{layout.flat, layout.sides, planks + cost(30), cost(32), cost(31), cost(33), cost(34), layout.fittings};
            }
            int start = p.large() == LargeShipPlan.BRIG ? 25 : 20;
            return new int[]{layout.flat, layout.sides, planks + cost(start), Math.max(2, cost(start+2)),
                cost(start+1), cost(start+3), cost(start+4), cost(35), cost(36), layout.fittings};
        }

        private record LayoutCounts(int flat, int sides, int fittings) {}
        private final Map<ShipyardPlan, LayoutCounts> layoutCounts = new HashMap<>();

        private void drawHull(ShipyardPlan plan, GuiGraphics graphics) {
            PoseStack pose = graphics.pose();
            BlockRenderDispatcher renderer = Minecraft.getInstance().getBlockRenderer();
            graphics.flush();
            pose.pushPose();

            try {
                pose.translate(89.0F, 56.0F, 90.0F);
                float span = plan.width() + plan.length();
                float scale = Math.min(24F, Math.min(210F / span, 75F / (.354F * span + 1.74F)));
                pose.last().pose().scale(scale, -scale, scale);
                Lighting.setupFor3DItems();
                pose.mulPose(Axis.XP.rotationDegrees(30.0F));
                pose.mulPose(Axis.YP.rotationDegrees(-45.0F));
                if (plan.large() == null) {
                    pose.translate(
                        -plan.width() * .5, -.5, -plan.length() * .5
                    );
                }

                if (plan.large() != null) {
                    pose.translate(plan.large().offsetX() - 0.5, -0.5, plan.large().offsetZ() - 0.5);
                }

                for (Piece piece : this.previews.computeIfAbsent(plan, ShipyardPlan::pieces)) {
                    if (!layers.getOrDefault(plan, Layer.ALL).shows(piece)) continue;
                    pose.pushPose();
                    pose.translate(piece.x(), piece.y(), piece.z());
                    renderer.renderSingleBlock(piece.state(), pose, graphics.bufferSource(), 15728880, OverlayTexture.NO_OVERLAY);
                    pose.popPose();
                }

                graphics.flush();
            } finally {
                pose.popPose();
            }
        }

        private boolean overLayer(double x, double y) {
            return x >= 2 && x < 82 && y >= 138 && y < 150;
        }

        @Override
        public boolean handleInput(ShipyardPlan p, double x, double y, InputConstants.Key key) {
            if (!overLayer(x, y) || key.getType() != InputConstants.Type.MOUSE || key.getValue() != 0) return false;
            Layer current = layers.getOrDefault(p, Layer.ALL);
            layers.put(p, Layer.values()[(current.ordinal() + 1) % Layer.values().length]);
            return true;
        }

        @Override
        public List<Component> getTooltipStrings(ShipyardPlan p, IRecipeSlotsView slots, double x, double y) {
            if (cabin(p) && x >= 85 && y >= 138 && y < 151) return List.of(Component.translatable("jei.yblk_ships.cabin_detail"));
            if (overLayer(x, y)) return List.of(Component.translatable("jei.yblk_ships.layer_hint"));
            if (x < 2 || x >= 176 || y < 13 || y >= 95) return List.of();
            List<Component> result = new ArrayList<>();
            result.add(Component.literal(p.width() + " × " + p.length()));
            if (cabin(p)) result.add(Component.translatable("jei.yblk_ships.cabin_detail"));
            return result;
        }

    }
}
