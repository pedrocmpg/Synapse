package dev.pedrocmpg.synapse.datagen;

import java.util.Arrays;
import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.material.SynapseAlloy;
import dev.pedrocmpg.synapse.material.SynapseDust;
import dev.pedrocmpg.synapse.recipe.ProcessingRecipe;
import dev.pedrocmpg.synapse.recipe.ProcessingResult;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.conditions.ICondition;
import net.neoforged.neoforge.common.conditions.NotCondition;
import net.neoforged.neoforge.common.conditions.TagEmptyCondition;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

/** As receitas das máquinas de processamento que não são as de fornalha. */
final class ProcessingRecipes {
    /** Metais que só existem com outros mods: as receitas deles dependem das tags. */
    private static final List<String> OTHER_METALS = List.of("aluminum", "iridium", "lead", "nickel", "osmium",
            "platinum", "silver", "tin", "uranium", "zinc");

    private final RecipeOutput output;

    ProcessingRecipes(RecipeOutput output) {
        this.output = output;
    }

    void build() {
        mitosis();
        lysis();
        alloys();
        otherAlloys();
    }

    /** 1 minério ou 1 bruto → 2 dusts. Os minérios do Synapse ficam de fora: vão para a Resonance Chamber. */
    private void mitosis() {
        for (SynapseDust dust : SynapseDust.values()) {
            ProcessingResult result = ProcessingResult.of(new ItemStack(ModItems.DUSTS.get(dust).get(), 2));
            for (String form : List.of("ores", "raw_materials")) {
                TagKey<Item> source = common(form + "/" + dust.metal());
                recipe(ProcessingMachine.MITOSIS_CHAMBER, dust.metal() + "_from_" + form, result,
                        List.of(SizedIngredient.of(source, 1)));
            }
        }
        for (String metal : OTHER_METALS) {
            TagKey<Item> dust = common("dusts/" + metal);
            for (String form : List.of("ores", "raw_materials")) {
                TagKey<Item> source = common(form + "/" + metal);
                recipe(ProcessingMachine.MITOSIS_CHAMBER, metal + "_from_" + form, ProcessingResult.of(dust, 2),
                        List.of(SizedIngredient.of(source, 1)), source, dust);
            }
        }
    }

    /**
     * As ligas do mod. Nenhuma mistura da Synthesis Matrix pode ser parte de outra: a menor começaria antes de o
     * último ingrediente da maior chegar pela automação (um GameTest confere).
     */
    private void alloys() {
        alloy(SynapseAlloy.SYNAPTIC_COPPER, SizedIngredient.of(Tags.Items.INGOTS_COPPER, 2), raw(SynapseOre.DENDRITE));
        // Só carvão mineral: o vegetal faz o aço comum.
        alloy(SynapseAlloy.NEURAL_STEEL, SizedIngredient.of(Tags.Items.INGOTS_IRON, 2),
                SizedIngredient.of(Items.COAL, 2), raw(SynapseOre.AXONITE));
        alloy(SynapseAlloy.IONIC_BRONZE, SizedIngredient.of(Tags.Items.INGOTS_COPPER, 3),
                SizedIngredient.of(Tags.Items.INGOTS_GOLD, 1), raw(SynapseOre.MYELITE));
        alloy(SynapseAlloy.CORTICAL_ALLOY, SizedIngredient.of(Items.NETHERITE_SCRAP, 1),
                SizedIngredient.of(Tags.Items.INGOTS_GOLD, 2), raw(SynapseOre.CORTEXITE));

        TagKey<Item> tin = common("ingots/tin");
        recipe(ProcessingMachine.SYNTHESIS_MATRIX, "ionic_bronze_from_tin",
                ProcessingResult.of(new ItemStack(ModItems.ALLOY_INGOTS.get(SynapseAlloy.IONIC_BRONZE).get(), 2)),
                List.of(SizedIngredient.of(Tags.Items.INGOTS_COPPER, 3), SizedIngredient.of(tin, 1),
                        raw(SynapseOre.MYELITE)), tin);
    }

    /** Toda mistura rende 2 lingotes. */
    private void alloy(SynapseAlloy alloy, SizedIngredient... ingredients) {
        recipe(ProcessingMachine.SYNTHESIS_MATRIX, alloy.id(),
                ProcessingResult.of(new ItemStack(ModItems.ALLOY_INGOTS.get(alloy).get(), 2)), List.of(ingredients));
    }

    private static SizedIngredient raw(SynapseOre ore) {
        return SizedIngredient.of(ore.rawTag(), 1);
    }

    /** Ligas comuns de outros mods, só quando existem. */
    private void otherAlloys() {
        // De dusts: com lingotes, seria parte da Ionic Bronze de estanho.
        otherAlloy("bronze", 4, SizedIngredient.of(SynapseDust.COPPER.tag(), 3), "dusts/tin");
        otherAlloy("electrum", 2, SizedIngredient.of(Tags.Items.INGOTS_GOLD, 1), "ingots/silver");
        otherAlloy("invar", 3, SizedIngredient.of(Tags.Items.INGOTS_IRON, 2), "ingots/nickel");
        otherAlloy("constantan", 2, SizedIngredient.of(Tags.Items.INGOTS_COPPER, 1), "ingots/nickel");
        otherAlloy("brass", 4, SizedIngredient.of(Tags.Items.INGOTS_COPPER, 3), "ingots/zinc");
        TagKey<Item> steel = common("ingots/steel");
        recipe(ProcessingMachine.SYNTHESIS_MATRIX, "steel", ProcessingResult.of(steel, 1),
                List.of(SizedIngredient.of(Tags.Items.INGOTS_IRON, 1), SizedIngredient.of(Items.CHARCOAL, 2)), steel);
    }

    /** Um metal do vanilla com 1 de outro mod. */
    private void otherAlloy(String alloy, int count, SizedIngredient base, String addition) {
        TagKey<Item> added = common(addition);
        TagKey<Item> ingot = common("ingots/" + alloy);
        recipe(ProcessingMachine.SYNTHESIS_MATRIX, alloy, ProcessingResult.of(ingot, count),
                List.of(base, SizedIngredient.of(added, 1)), added, ingot);
    }

    /**
     * Cada bloco devolve no máximo o que custa fazer um. As que se desfazem na bancada, ou na água no caso do
     * concreto, são reversíveis.
     */
    private void lysis() {
        lysis("gravel", SizedIngredient.of(Tags.Items.COBBLESTONES, 1), Items.GRAVEL, 1, false);
        lysis("sand", SizedIngredient.of(Tags.Items.GRAVELS, 1), Items.SAND, 1, false);
        lysis("sand_from_sandstone", SizedIngredient.of(Tags.Items.SANDSTONE_UNCOLORED_BLOCKS, 1), Items.SAND, 4, true);
        lysis("red_sand_from_sandstone", SizedIngredient.of(Tags.Items.SANDSTONE_RED_BLOCKS, 1), Items.RED_SAND, 4,
                true);
        lysis("string_from_wool", SizedIngredient.of(ItemTags.WOOL, 1), Items.STRING, 4, true);
        lysis("glowstone_dust", SizedIngredient.of(Items.GLOWSTONE, 1), Items.GLOWSTONE_DUST, 4, true);
        lysis("quartz", SizedIngredient.of(Items.QUARTZ_BLOCK, 1), Items.QUARTZ, 4, true);
        lysis("bone_meal", SizedIngredient.of(Items.BONE_BLOCK, 1), Items.BONE_MEAL, 9, true);
        for (DyeColor color : DyeColor.values()) {
            String powder = color.getSerializedName() + "_concrete_powder";
            lysis(powder, SizedIngredient.of(vanilla(color.getSerializedName() + "_concrete"), 1), vanilla(powder), 1,
                    true);
        }
    }

    private void lysis(String name, SizedIngredient input, ItemLike result, int count, boolean reversible) {
        recipe(ProcessingMachine.LYSIS_MILL, name, ProcessingResult.of(new ItemStack(result, count)), List.of(input),
                reversible);
    }

    @SafeVarargs
    private void recipe(ProcessingMachine machine, String name, ProcessingResult result,
            List<SizedIngredient> ingredients, TagKey<Item>... required) {
        recipe(machine, name, result, ingredients, false, required);
    }

    /** A receita só carrega se todas as tags de {@code required} tiverem algum item. */
    @SafeVarargs
    private void recipe(ProcessingMachine machine, String name, ProcessingResult result,
            List<SizedIngredient> ingredients, boolean reversible, TagKey<Item>... required) {
        output.accept(ResourceLocation.fromNamespaceAndPath(Synapse.MODID, machine.id() + "/" + name),
                new ProcessingRecipe(machine, ingredients, result, reversible), null,
                Arrays.stream(required).map(tag -> new NotCondition(new TagEmptyCondition(tag.location())))
                        .toArray(ICondition[]::new));
    }

    private static Item vanilla(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.withDefaultNamespace(path));
    }

    private static TagKey<Item> common(String path) {
        return ItemTags.create(ResourceLocation.fromNamespaceAndPath("c", path));
    }
}
