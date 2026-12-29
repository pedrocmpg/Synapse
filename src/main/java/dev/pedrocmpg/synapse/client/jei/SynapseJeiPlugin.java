package dev.pedrocmpg.synapse.client.jei;

import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModRecipes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;

/** Integração opcional: só o JEI carrega esta classe, então o mod funciona sem ele. */
@JeiPlugin
public class SynapseJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.fromNamespaceAndPath(Synapse.MODID, "jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        registration.addRecipeCategories(new ResonanceCategory(registration.getJeiHelpers().getGuiHelper()));
        for (ProcessingMachine machine : ProcessingMachine.values()) {
            if (machine.hasOwnRecipes()) {
                registration.addRecipeCategories(
                        new ProcessingCategory(machine, registration.getJeiHelpers().getGuiHelper()));
            }
        }
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        RecipeManager recipes = Minecraft.getInstance().level.getRecipeManager();
        registration.addRecipes(ResonanceCategory.TYPE, recipes.getAllRecipesFor(ModRecipes.RESONANCE.get()));
        ModRecipes.PROCESSING.forEach((machine, type) ->
                registration.addRecipes(ProcessingCategory.type(machine), recipes.getAllRecipesFor(type.get())));
    }

    /** A aba de faces fica fora da GUI das máquinas: o JEI precisa desviar dela. */
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGenericGuiContainerHandler(MachineScreen.class, new IGuiContainerHandler<MachineScreen<?>>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(MachineScreen<?> screen) {
                return screen.sideTabAreas();
            }
        });
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(new ItemStack(ModBlocks.RESONATOR_CORE.get()), ResonanceCategory.TYPE);
        ModBlocks.PROCESSING.forEach((machine, byTier) -> byTier.values().forEach(block ->
                registration.addRecipeCatalyst(new ItemStack(block.get()),
                        machine.hasOwnRecipes() ? ProcessingCategory.type(machine) : RecipeTypes.SMELTING)));
    }
}
