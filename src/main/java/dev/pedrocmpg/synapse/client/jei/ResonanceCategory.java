package dev.pedrocmpg.synapse.client.jei;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.recipe.ResonanceRecipe;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;

/** As receitas da Resonance Chamber no JEI: ingredientes, Engram, FE, tempo e tier mínimo. */
public class ResonanceCategory implements IRecipeCategory<RecipeHolder<ResonanceRecipe>> {
    public static final RecipeType<RecipeHolder<ResonanceRecipe>> TYPE = RecipeType.createRecipeHolderType(
            ResourceLocation.fromNamespaceAndPath(Synapse.MODID, "resonance"));
    public static final String TITLE_KEY = "jei.synapse.resonance";
    public static final String COST_KEY = "jei.synapse.resonance.cost";
    public static final String TIER_KEY = "jei.synapse.resonance.tier";

    private final IDrawable icon;

    public ResonanceCategory(IGuiHelper guiHelper) {
        icon = guiHelper.createDrawableItemStack(new ItemStack(ModBlocks.RESONATOR_CORE.get()));
    }

    @Override
    public RecipeType<RecipeHolder<ResonanceRecipe>> getRecipeType() {
        return TYPE;
    }

    @Override
    public Component getTitle() {
        return Component.translatable(TITLE_KEY);
    }

    @Override
    public IDrawable getIcon() {
        return icon;
    }

    @Override
    public int getWidth() {
        return 150;
    }

    @Override
    public int getHeight() {
        return 48;
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ResonanceRecipe> holder, IFocusGroup focuses) {
        ResonanceRecipe recipe = holder.value();
        builder.addInputSlot(33, 3).setStandardSlotBackground().addIngredients(recipe.base());
        var catalyst = builder.addInputSlot(55, 3).setStandardSlotBackground();
        recipe.catalyst().ifPresent(catalyst::addIngredients);
        builder.addOutputSlot(101, 3).setStandardSlotBackground().addItemStack(recipe.result());
    }

    @Override
    public void draw(RecipeHolder<ResonanceRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics,
            double mouseX, double mouseY) {
        ResonanceRecipe recipe = holder.value();
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, "→", 82, 7, 0xFF404040, false);
        graphics.drawCenteredString(font,
                Component.translatable(COST_KEY, String.format("%,d", recipe.energy()), recipe.minTicks()),
                getWidth() / 2, 26, 0xFFFFFFFF);
        graphics.drawCenteredString(font,
                Component.translatable(TIER_KEY, Component.translatable(recipe.tier().translationKey())),
                getWidth() / 2, 37, recipe.tier().argb());
    }
}
