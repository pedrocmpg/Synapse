package dev.pedrocmpg.synapse.datagen;

import java.util.Arrays;
import java.util.List;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.material.SynapseDust;
import dev.pedrocmpg.synapse.recipe.ProcessingRecipe;
import dev.pedrocmpg.synapse.recipe.ProcessingResult;
import dev.pedrocmpg.synapse.registry.ModItems;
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

    /** Cada bloco devolve no máximo o que custa fazer um. */
    private void lysis() {
        lysis("gravel", Tags.Items.COBBLESTONES, Items.GRAVEL, 1);
        lysis("sand", Tags.Items.GRAVELS, Items.SAND, 1);
        lysis("sand_from_sandstone", Tags.Items.SANDSTONE_UNCOLORED_BLOCKS, Items.SAND, 4);
        lysis("red_sand_from_sandstone", Tags.Items.SANDSTONE_RED_BLOCKS, Items.RED_SAND, 4);
        lysis("string_from_wool", ItemTags.WOOL, Items.STRING, 4);
        lysis("glowstone_dust", Items.GLOWSTONE, Items.GLOWSTONE_DUST, 4);
        lysis("quartz", Items.QUARTZ_BLOCK, Items.QUARTZ, 4);
        lysis("bone_meal", Items.BONE_BLOCK, Items.BONE_MEAL, 9);
        for (DyeColor color : DyeColor.values()) {
            String powder = color.getSerializedName() + "_concrete_powder";
            lysis(powder, vanilla(color.getSerializedName() + "_concrete"), vanilla(powder), 1);
        }
    }

    private void lysis(String name, TagKey<Item> input, ItemLike result, int count) {
        recipe(ProcessingMachine.LYSIS_MILL, name, ProcessingResult.of(new ItemStack(result, count)),
                List.of(SizedIngredient.of(input, 1)));
    }

    private void lysis(String name, ItemLike input, ItemLike result, int count) {
        recipe(ProcessingMachine.LYSIS_MILL, name, ProcessingResult.of(new ItemStack(result, count)),
                List.of(SizedIngredient.of(input, 1)));
    }

    /** A receita só carrega se todas as tags de {@code required} tiverem algum item. */
    @SafeVarargs
    private void recipe(ProcessingMachine machine, String name, ProcessingResult result,
            List<SizedIngredient> ingredients, TagKey<Item>... required) {
        output.accept(ResourceLocation.fromNamespaceAndPath(Synapse.MODID, machine.id() + "/" + name),
                new ProcessingRecipe(machine, ingredients, result), null,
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
