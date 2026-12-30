package dev.pedrocmpg.synapse.datagen;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.material.SynapseAlloy;
import dev.pedrocmpg.synapse.material.SynapseDust;
import dev.pedrocmpg.synapse.recipe.MachineUpgradeRecipe;
import dev.pedrocmpg.synapse.recipe.ResonanceRecipe;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.ShapedRecipeBuilder;
import net.minecraft.data.recipes.ShapelessRecipeBuilder;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.ICondition;
import org.jetbrains.annotations.Nullable;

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
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.ENERGY_AXONS.get(SynapseTier.SPARKING).get(), 8)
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
        axonUpgrades(output);
        itemAxonsAndReceptors(output, dendrite);
        generators(output);
        processingMachines(output);
        dusts(output);
        alloyBlocks(output);
        new ProcessingRecipes(output).build();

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

    /**
     * Rende sempre 8 axons, com 1 Engram do novo tier. O Pulsing pede 8 axons do tier anterior; do Surging em
     * diante, 6 e mais 2 de Synaptic Copper. O Epiphanic não tem receita.
     */
    private void axonUpgrades(RecipeOutput output) {
        for (ConduitKind kind : ConduitKind.values()) {
            for (SynapseTier tier : SynapseTier.CRAFTABLE) {
                tier.previous().ifPresent(lower -> {
                    boolean needsAlloy = tier.compareTo(SynapseTier.PULSING) > 0;
                    ShapedRecipeBuilder builder = ShapedRecipeBuilder
                            .shaped(RecipeCategory.MISC, ModItems.axons(kind).get(tier).get(), 8)
                            .pattern("AAA")
                            .pattern(needsAlloy ? "SES" : "AEA")
                            .pattern("AAA")
                            .define('A', ModItems.axons(kind).get(lower).get())
                            .define('E', MainMaterial.machine(tier).tag())
                            .unlockedBy("has_engram", has(MainMaterial.machine(tier).tag()));
                    if (needsAlloy) {
                        builder.define('S', SynapseAlloy.SYNAPTIC_COPPER.ingotTag());
                    }
                    builder.save(output);
                });
            }
        }
    }

    /** O Sparking Item Axon sai do bruto Sparking e de um funil; os Receptors, de vidro, ferro e redstone. */
    private void itemAxonsAndReceptors(RecipeOutput output, TagKey<Item> dendrite) {
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.ITEM_AXONS.get(SynapseTier.SPARKING).get(), 8)
                .pattern("IHI")
                .pattern("IDI")
                .pattern("III")
                .define('I', Tags.Items.INGOTS_IRON)
                .define('H', Blocks.HOPPER)
                .define('D', dendrite)
                .unlockedBy("has_raw_dendrite", has(dendrite))
                .save(output);
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.BASIC_RECEPTOR.get())
                .pattern("NGN")
                .pattern("GDG")
                .pattern("NGN")
                .define('N', Tags.Items.NUGGETS_IRON)
                .define('G', Tags.Items.GLASS_PANES)
                .define('D', dendrite)
                .unlockedBy("has_raw_dendrite", has(dendrite))
                .save(output);
        TagKey<Item> engram = MainMaterial.machine(SynapseTier.SPARKING).tag();
        ShapedRecipeBuilder.shaped(RecipeCategory.MISC, ModItems.ADVANCED_RECEPTOR.get())
                .pattern(" E ")
                .pattern("RBR")
                .pattern(" G ")
                .define('E', engram)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .define('B', ModItems.BASIC_RECEPTOR.get())
                .define('G', Tags.Items.INGOTS_GOLD)
                .unlockedBy("has_engram", has(engram))
                .save(output);
    }

    /** O Sparking sai de materiais base; cada tier seguinte é o gerador anterior com 4 Engrams e 4 de Synaptic Copper. */
    private void generators(RecipeOutput output) {
        generator(GeneratorType.SCULK_TRANSDUCER, " E ", "ISI", "IRI")
                .define('S', Blocks.SCULK_SENSOR)
                .save(output);
        generator(GeneratorType.NERVE_SIPHON, "BEB", "BSB", "IRI")
                .define('B', Blocks.IRON_BARS)
                .define('S', Items.FERMENTED_SPIDER_EYE)
                .save(output);
        generator(GeneratorType.ENGRAM_BURNER, "IEI", "BFB", "IRI")
                .define('B', Items.GLASS_BOTTLE)
                .define('F', Blocks.FURNACE)
                .save(output);

        for (GeneratorType type : GeneratorType.values()) {
            for (SynapseTier tier : SynapseTier.CRAFTABLE) {
                tier.previous().ifPresent(lower -> ShapedRecipeBuilder
                        .shaped(RecipeCategory.MISC, ModItems.GENERATORS.get(type).get(tier).get())
                        .pattern("SES")
                        .pattern("EGE")
                        .pattern("SES")
                        .define('S', SynapseAlloy.SYNAPTIC_COPPER.ingotTag())
                        .define('G', ModItems.GENERATORS.get(type).get(lower).get())
                        .define('E', MainMaterial.machine(tier).tag())
                        .unlockedBy("has_engram", has(MainMaterial.machine(tier).tag()))
                        .save(upgrades(output)));
            }
        }
    }

    /** Grava as receitas com forma como upgrade: o resultado herda o que a máquina do tier anterior guarda. */
    private static RecipeOutput upgrades(RecipeOutput output) {
        return new RecipeOutput() {
            @Override
            public Advancement.Builder advancement() {
                return output.advancement();
            }

            @Override
            public void accept(ResourceLocation id, Recipe<?> recipe, @Nullable AdvancementHolder advancement,
                    ICondition... conditions) {
                output.accept(id, new MachineUpgradeRecipe((ShapedRecipe) recipe), advancement, conditions);
            }
        };
    }

    /** A parte comum das receitas Sparking: Engram, ferro e redstone. */
    private ShapedRecipeBuilder generator(GeneratorType type, String top, String middle, String bottom) {
        TagKey<Item> engram = MainMaterial.machine(SynapseTier.SPARKING).tag();
        return ShapedRecipeBuilder
                .shaped(RecipeCategory.MISC, ModItems.GENERATORS.get(type).get(SynapseTier.SPARKING).get())
                .pattern(top)
                .pattern(middle)
                .pattern(bottom)
                .define('E', engram)
                .define('I', Tags.Items.INGOTS_IRON)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_engram", has(engram));
    }

    /** O Sparking sai de materiais base e não pede liga: sem ele não há como fazer a primeira. */
    private void processingMachines(RecipeOutput output) {
        sparkingMachine(output, ProcessingMachine.MITOSIS_CHAMBER, Blocks.PISTON);
        sparkingMachine(output, ProcessingMachine.LYSIS_MILL, Blocks.GRINDSTONE);
        sparkingMachine(output, ProcessingMachine.CATALYST_FURNACE, Blocks.FURNACE);
        sparkingMachine(output, ProcessingMachine.SYNTHESIS_MATRIX, Blocks.BLAST_FURNACE);

        // Os demais: a máquina anterior, 2 Engrams do novo tier e 4 lingotes de liga.
        for (ProcessingMachine machine : ProcessingMachine.values()) {
            for (SynapseTier tier : SynapseTier.CRAFTABLE) {
                TagKey<Item> engram = MainMaterial.machine(tier).tag();
                tier.previous().ifPresent(lower -> ShapedRecipeBuilder
                        .shaped(RecipeCategory.MISC, ModItems.PROCESSING.get(machine).get(tier).get())
                        .pattern("AEA")
                        .pattern(" M ")
                        .pattern("AEA")
                        .define('A', casingAlloy(machine, tier).ingotTag())
                        .define('E', engram)
                        .define('M', ModItems.PROCESSING.get(machine).get(lower).get())
                        .unlockedBy("has_engram", has(engram))
                        .save(upgrades(output)));
            }
        }
    }

    /** Carcaças são de Neural Steel; a fornalha mais quente pede a liga térmica. */
    private static SynapseAlloy casingAlloy(ProcessingMachine machine, SynapseTier tier) {
        return machine == ProcessingMachine.CATALYST_FURNACE && tier == SynapseTier.CASCADING
                ? SynapseAlloy.CORTICAL_ALLOY : SynapseAlloy.NEURAL_STEEL;
    }

    /** Só compactar e descompactar: a liga em si sai apenas da Synthesis Matrix. */
    private void alloyBlocks(RecipeOutput output) {
        for (SynapseAlloy alloy : SynapseAlloy.values()) {
            ShapedRecipeBuilder.shaped(RecipeCategory.BUILDING_BLOCKS, ModItems.ALLOY_BLOCKS.get(alloy).get())
                    .pattern("###")
                    .pattern("###")
                    .pattern("###")
                    .define('#', alloy.ingotTag())
                    .unlockedBy("has_ingot", has(alloy.ingotTag()))
                    .save(output);
            ShapelessRecipeBuilder.shapeless(RecipeCategory.MISC, ModItems.ALLOY_INGOTS.get(alloy).get(), 9)
                    .requires(alloy.storageItemTag())
                    .unlockedBy("has_block", has(alloy.storageItemTag()))
                    .save(output);
        }
    }

    private void sparkingMachine(RecipeOutput output, ProcessingMachine machine, ItemLike core) {
        TagKey<Item> engram = MainMaterial.machine(SynapseTier.SPARKING).tag();
        ShapedRecipeBuilder
                .shaped(RecipeCategory.MISC, ModItems.PROCESSING.get(machine).get(SynapseTier.SPARKING).get())
                .pattern("IEI")
                .pattern("ICI")
                .pattern("IRI")
                .define('E', engram)
                .define('I', Tags.Items.INGOTS_IRON)
                .define('C', core)
                .define('R', Tags.Items.DUSTS_REDSTONE)
                .unlockedBy("has_engram", has(engram))
                .save(output);
    }

    /** Dust → lingote, em qualquer fornalha. */
    private void dusts(RecipeOutput output) {
        for (SynapseDust dust : SynapseDust.values()) {
            Ingredient ingredient = Ingredient.of(dust.tag());
            SimpleCookingRecipeBuilder.smelting(ingredient, RecipeCategory.MISC, dust.ingot(), 0.7F, 200)
                    .unlockedBy("has_dust", has(dust.tag()))
                    .save(output, id("smelting/" + dust.id()));
            SimpleCookingRecipeBuilder.blasting(ingredient, RecipeCategory.MISC, dust.ingot(), 0.7F, 100)
                    .unlockedBy("has_dust", has(dust.tag()))
                    .save(output, id("blasting/" + dust.id()));
        }
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(Synapse.MODID, path);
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
        // Do segundo em diante o pilar também leva Neural Steel.
        SynapseTier previous = null;
        for (SynapseOre ore : SynapseOre.values()) {
            SynapseTier tier = ore.tier();
            TagKey<Item> material = MainMaterial.pylon(tier).tag();
            ShapedRecipeBuilder pylon = ShapedRecipeBuilder
                    .shaped(RecipeCategory.MISC, ModItems.PYLONS.get(tier).get())
                    .define('M', material)
                    .unlockedBy("has_material", has(material));
            if (previous == null) {
                pylon.pattern("M").pattern("M").pattern("M");
            } else {
                pylon.pattern(" M ").pattern("NMN").pattern(" M ")
                        .define('N', SynapseAlloy.NEURAL_STEEL.ingotTag());
            }
            pylon.save(output);

            Optional<Ingredient> catalyst = Optional.ofNullable(previous)
                    .map(lower -> Ingredient.of(ModItems.engramTag(lower)));
            output.accept(
                    id("resonance/" + tier.getSerializedName() + "_engram"),
                    new ResonanceRecipe(Ingredient.of(ore.rawTag()), catalyst,
                            new ItemStack(ModItems.ENGRAMS.get(tier).get()), tier),
                    null);
            previous = tier;
        }
    }
}
