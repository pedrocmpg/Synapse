package dev.pedrocmpg.synapse.recipe;

import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.pedrocmpg.synapse.machine.processing.Operation;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.registry.ModRecipes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/**
 * Receita de uma máquina de processamento: os ingredientes, em qualquer ordem, e o resultado. FE e tempo saem
 * da config, pela máquina. Cada máquina tem o próprio {@code RecipeType} e serializer.
 *
 * @param reversible outra receita desfaz esta sem perda (bloco e pó, por exemplo): o Reuptake a ignora
 */
public record ProcessingRecipe(ProcessingMachine machine, List<SizedIngredient> ingredients, ProcessingResult result,
        boolean reversible) implements Recipe<ProcessingInput> {
    @Override
    public boolean matches(ProcessingInput input, Level level) {
        return Operation.match(ingredients, input.stacks()) != null;
    }

    @Override
    public ItemStack assemble(ProcessingInput input, HolderLookup.Provider registries) {
        return result.stack();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result.stack();
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> list = NonNullList.create();
        ingredients.forEach(sized -> list.add(sized.ingredient()));
        return list;
    }

    /** Fora do livro de receitas do vanilla, que não tem categoria para ela. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.PROCESSING_SERIALIZERS.get(machine).get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.PROCESSING.get(machine).get();
    }

    public static final class Serializer implements RecipeSerializer<ProcessingRecipe> {
        private final MapCodec<ProcessingRecipe> codec;
        private final StreamCodec<RegistryFriendlyByteBuf, ProcessingRecipe> streamCodec;

        public Serializer(ProcessingMachine machine) {
            codec = RecordCodecBuilder.mapCodec(instance -> instance.group(
                    SizedIngredient.FLAT_CODEC.listOf(1, machine.inputs()).fieldOf("ingredients")
                            .forGetter(ProcessingRecipe::ingredients),
                    ProcessingResult.CODEC.fieldOf("result").forGetter(ProcessingRecipe::result),
                    Codec.BOOL.optionalFieldOf("reversible", false).forGetter(ProcessingRecipe::reversible)
            ).apply(instance, (ingredients, result, reversible) ->
                    new ProcessingRecipe(machine, ingredients, result, reversible)));
            streamCodec = StreamCodec.composite(
                    SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), ProcessingRecipe::ingredients,
                    ProcessingResult.STREAM_CODEC, ProcessingRecipe::result,
                    ByteBufCodecs.BOOL, ProcessingRecipe::reversible,
                    (ingredients, result, reversible) ->
                            new ProcessingRecipe(machine, ingredients, result, reversible));
        }

        @Override
        public MapCodec<ProcessingRecipe> codec() {
            return codec;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ProcessingRecipe> streamCodec() {
            return streamCodec;
        }
    }
}
