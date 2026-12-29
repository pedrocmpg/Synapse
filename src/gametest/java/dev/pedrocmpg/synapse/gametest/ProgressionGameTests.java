package dev.pedrocmpg.synapse.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.recipe.ProcessingRecipe;
import dev.pedrocmpg.synapse.recipe.ResonanceRecipe;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A cadeia inteira de receitas, só com o vanilla e os brutos do mod: tudo precisa ser alcançável. */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class ProgressionGameTests {
    @GameTest(template = "empty_9x4x9")
    public static void everythingCanBeMade(GameTestHelper helper) {
        Set<Item> owned = new HashSet<>();
        BuiltInRegistries.ITEM.stream().filter(item -> namespace(item).equals("minecraft")).forEach(owned::add);
        ModItems.RAW_MATERIALS.values().forEach(raw -> owned.add(raw.get()));

        var registries = helper.getLevel().registryAccess();
        List<RecipeHolder<?>> pending = new ArrayList<>(helper.getLevel().getRecipeManager().getRecipes());
        boolean progress = true;
        while (progress) {
            progress = pending.removeIf(holder -> {
                ItemStack result = holder.value().getResultItem(registries);
                if (result == null || result.isEmpty() || !namespace(result.getItem()).equals(Synapse.MODID)
                        || !canMake(holder.value(), owned)) {
                    return false;
                }
                owned.add(result.getItem());
                return true;
            });
        }

        List<Item> goals = new ArrayList<>();
        ModItems.ENGRAMS.values().forEach(item -> goals.add(item.get()));
        ModItems.PYLONS.values().forEach(item -> goals.add(item.get()));
        ModItems.ALLOY_INGOTS.values().forEach(item -> goals.add(item.get()));
        ModItems.DUSTS.values().forEach(item -> goals.add(item.get()));
        for (SynapseTier tier : SynapseTier.CRAFTABLE) {
            goals.add(ModItems.ENERGY_AXONS.get(tier).get());
            goals.add(ModItems.ITEM_AXONS.get(tier).get());
            ModItems.GENERATORS.values().forEach(byTier -> goals.add(byTier.get(tier).get()));
            ModItems.PROCESSING.values().forEach(byTier -> goals.add(byTier.get(tier).get()));
        }
        goals.removeAll(owned);
        helper.assertTrue(goals.isEmpty(), "cannot be made: " + goals);
        helper.succeed();
    }

    private static boolean canMake(Recipe<?> recipe, Set<Item> owned) {
        if (recipe instanceof ResonanceRecipe resonance && (!owned.contains(ModItems.RESONATOR_CORE.get())
                || !owned.contains(ModItems.PYLONS.get(resonance.tier()).get()))) {
            return false;
        }
        if (recipe instanceof ProcessingRecipe processing && !owned.contains(
                ModItems.PROCESSING.get(processing.machine()).get(SynapseTier.SPARKING).get())) {
            return false;
        }
        return !recipe.getIngredients().isEmpty() && recipe.getIngredients().stream().allMatch(ingredient ->
                ingredient.isEmpty() || Arrays.stream(ingredient.getItems()).anyMatch(s -> owned.contains(s.getItem())));
    }

    private static String namespace(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getNamespace();
    }
}
