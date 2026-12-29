package dev.pedrocmpg.synapse.client.jei;

import java.util.Arrays;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.recipe.ProcessingRecipe;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.tier.SynapseTier;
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

/** As receitas de uma máquina de processamento no JEI, com o custo e o tempo do tier Sparking. */
public class ProcessingCategory implements IRecipeCategory<RecipeHolder<ProcessingRecipe>> {
    public static final String COST_KEY = "jei.synapse.processing.cost";
    private static final String TITLE_KEY = "jei.synapse.processing.";

    private final ProcessingMachine machine;
    private final IDrawable icon;

    public ProcessingCategory(ProcessingMachine machine, IGuiHelper guiHelper) {
        this.machine = machine;
        icon = guiHelper.createDrawableItemStack(
                new ItemStack(ModBlocks.PROCESSING.get(machine).get(SynapseTier.SPARKING).get()));
    }

    public static RecipeType<RecipeHolder<ProcessingRecipe>> type(ProcessingMachine machine) {
        return RecipeType.createRecipeHolderType(ResourceLocation.fromNamespaceAndPath(Synapse.MODID, machine.id()));
    }

    public static String titleKey(ProcessingMachine machine) {
        return TITLE_KEY + machine.id();
    }

    @Override
    public RecipeType<RecipeHolder<ProcessingRecipe>> getRecipeType() {
        return type(machine);
    }

    @Override
    public Component getTitle() {
        return Component.translatable(titleKey(machine));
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
        return 38;
    }

    /** As entradas encostam na seta, qualquer que seja o número delas. */
    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, RecipeHolder<ProcessingRecipe> holder, IFocusGroup focuses) {
        ProcessingRecipe recipe = holder.value();
        int x = 77 - recipe.ingredients().size() * 20;
        for (var ingredient : recipe.ingredients()) {
            builder.addInputSlot(x, 3).setStandardSlotBackground()
                    .addItemStacks(Arrays.asList(ingredient.getItems()));
            x += 20;
        }
        builder.addOutputSlot(101, 3).setStandardSlotBackground().addItemStack(recipe.result().stack());
    }

    @Override
    public void draw(RecipeHolder<ProcessingRecipe> holder, IRecipeSlotsView slots, GuiGraphics graphics,
            double mouseX, double mouseY) {
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, "→", 82, 7, 0xFF404040, false);
        graphics.drawCenteredString(font, Component.translatable(COST_KEY,
                String.format("%,d", SynapseConfig.processingEnergy(machine)), SynapseConfig.processingTicks(machine)),
                getWidth() / 2, 26, 0xFFFFFFFF);
    }
}
