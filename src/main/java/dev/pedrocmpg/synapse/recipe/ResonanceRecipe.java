package dev.pedrocmpg.synapse.recipe;

import java.util.Optional;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.registry.ModRecipes;
import dev.pedrocmpg.synapse.tier.SynapseTier;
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
import net.neoforged.neoforge.network.codec.NeoForgeStreamCodecs;

/**
 * Energização na Resonance Chamber: um material bruto ({@code base}), opcionalmente o Engram do tier anterior
 * ({@code catalyst}), e o tier mínimo da câmara. FE e tempo saem da config, pelo tier. Uma receita sem
 * catalisador ignora o que estiver no slot dele.
 */
public record ResonanceRecipe(Ingredient base, Optional<Ingredient> catalyst, ItemStack result, SynapseTier tier)
        implements Recipe<ResonanceInput> {

    @Override
    public boolean matches(ResonanceInput input, Level level) {
        return base.test(input.base()) && catalyst.map(wanted -> wanted.test(input.catalyst())).orElse(true);
    }

    @Override
    public ItemStack assemble(ResonanceInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    public int energy() {
        return SynapseConfig.resonanceEnergy(tier);
    }

    public int minTicks() {
        return SynapseConfig.resonanceTicks(tier);
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> ingredients = NonNullList.create();
        ingredients.add(base);
        catalyst.ifPresent(ingredients::add);
        return ingredients;
    }

    /** Fora do livro de receitas do vanilla, que não tem categoria para ela. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModRecipes.RESONANCE_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return ModRecipes.RESONANCE.get();
    }

    public static final class Serializer implements RecipeSerializer<ResonanceRecipe> {
        private static final MapCodec<ResonanceRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Ingredient.CODEC_NONEMPTY.fieldOf("base").forGetter(ResonanceRecipe::base),
                Ingredient.CODEC_NONEMPTY.optionalFieldOf("catalyst").forGetter(ResonanceRecipe::catalyst),
                ItemStack.STRICT_CODEC.fieldOf("result").forGetter(ResonanceRecipe::result),
                SynapseTier.CODEC.validate(tier -> SynapseConfig.hasResonanceValues(tier)
                                ? DataResult.success(tier)
                                : DataResult.error(() -> "No Resonance Chamber recipes for tier " + tier))
                        .fieldOf("tier").forGetter(ResonanceRecipe::tier)
        ).apply(instance, ResonanceRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, ResonanceRecipe> STREAM_CODEC = StreamCodec.composite(
                Ingredient.CONTENTS_STREAM_CODEC, ResonanceRecipe::base,
                ByteBufCodecs.optional(Ingredient.CONTENTS_STREAM_CODEC), ResonanceRecipe::catalyst,
                ItemStack.STREAM_CODEC, ResonanceRecipe::result,
                NeoForgeStreamCodecs.enumCodec(SynapseTier.class), ResonanceRecipe::tier,
                ResonanceRecipe::new);

        @Override
        public MapCodec<ResonanceRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, ResonanceRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
