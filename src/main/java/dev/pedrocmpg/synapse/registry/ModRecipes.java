package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.recipe.ResonanceRecipe;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModRecipes {
    public static final DeferredRegister<RecipeType<?>> TYPES =
            DeferredRegister.create(Registries.RECIPE_TYPE, Synapse.MODID);
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, Synapse.MODID);

    public static final DeferredHolder<RecipeType<?>, RecipeType<ResonanceRecipe>> RESONANCE = TYPES.register(
            "resonance", () -> RecipeType.simple(ResourceLocation.fromNamespaceAndPath(Synapse.MODID, "resonance")));

    public static final DeferredHolder<RecipeSerializer<?>, ResonanceRecipe.Serializer> RESONANCE_SERIALIZER =
            SERIALIZERS.register("resonance", ResonanceRecipe.Serializer::new);

    private ModRecipes() {}
}
