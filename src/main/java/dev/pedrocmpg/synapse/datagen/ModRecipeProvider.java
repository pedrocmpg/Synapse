package dev.pedrocmpg.synapse.datagen;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.recipe.ResonanceRecipe;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;

public class ModRecipeProvider extends RecipeProvider {
    public ModRecipeProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries);
    }

    @Override
    protected void buildRecipes(RecipeOutput output) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SIMPLE_GENERATOR.get())
                .pattern("III")
                .pattern("IFI")
                .pattern("IRI")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('F', Blocks.FURNACE)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_furnace", has(Blocks.FURNACE))
                .save(output);

        TagKey<Item> dendrite = SynapseOre.DENDRITE.rawTag();
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.SPARKING_ENERGY_AXON.get(), 8)
                .pattern("CRC")
                .pattern("CDC")
                .pattern("CRC")
                .define('C', Tags.Items.INGOTS_COPPER)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .define('D', dendrite)
                .unlockedBy("has_raw_dendrite", has(dendrite))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.TOOLS, ModItems.SYNAPTIC_WRENCH.get())
                .pattern("I I")
                .pattern(" D ")
                .pattern(" I ")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('D', dendrite)
                .unlockedBy("has_raw_dendrite", has(dendrite))
                .save(output);

        resonanceChamber(output, dendrite);

        // Só compactar e descompactar: o material bruto não funde, vai para a Resonance Chamber.
        for (SynapseOre ore : SynapseOre.values()) {
            ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.RAW_BLOCKS.get(ore).get())
                    .pattern("###")
                    .pattern("###")
                    .pattern("###")
                    .define('#', ore.rawTag())
                    .unlockedBy("has_" + ore.rawId(), has(ore.rawTag()))
                    .save(output);
            ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.RAW_MATERIALS.get(ore).get(), 9)
                    .requires(ore.storageItemTag())
                    .unlockedBy("has_" + ore.rawBlockId(), has(ore.storageItemTag()))
                    .save(output);
        }
    }

    private void resonanceChamber(RecipeOutput output, TagKey<Item> dendrite) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.RESONATOR_CORE.get())
                .pattern("IRI")
                .pattern("RDR")
                .pattern("IRI")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .define('D', dendrite)
                .unlockedBy("has_raw_dendrite", has(dendrite))
                .save(output);

        // Do menor tier ao maior: cada pilar e cada Engram usa o Engram anterior (o primeiro, só o bruto).
        SynapseTier previous = null;
        for (SynapseOre ore : SynapseOre.values()) {
            SynapseTier tier = ore.tier();
            TagKey<Item> material = previous == null ? ore.rawTag() : ModItems.engramTag(previous);
            ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.PYLONS.get(tier).get())
                    .pattern("M")
                    .pattern("M")
                    .pattern("M")
                    .define('M', material)
                    .unlockedBy("has_material", has(material))
                    .save(output);

            Optional<Ingredient> catalyst = Optional.ofNullable(previous)
                    .map(lower -> Ingredient.of(ModItems.engramTag(lower)));
            output.accept(
                    ResourceLocation.fromNamespaceAndPath(Synapse.MODID,
                            "resonance/" + tier.getSerializedName() + "_engram"),
                    new ResonanceRecipe(Ingredient.of(ore.rawTag()), catalyst,
                            new ItemStack(ModItems.ENGRAMS.get(tier).get()), tier),
                    null);
            previous = tier;
        }
    }
}
