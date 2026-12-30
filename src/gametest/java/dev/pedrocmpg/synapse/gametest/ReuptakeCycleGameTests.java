package dev.pedrocmpg.synapse.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentEffects;
import dev.pedrocmpg.synapse.machine.processing.Operation;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.recipe.ProcessingRecipe;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Procura ciclos de receita (A → B → A) em que o Reuptake criaria itens: a volta devolve tudo e a unidade poupada
 * fica de lucro. Olha todas as receitas carregadas, inclusive as de outros mods que seguem a interface do vanilla.
 * Receitas com mais de um tipo de ingrediente ficam de fora: o resto dos ingredientes paga pela unidade poupada.
 * Se falhar, marque a receita como {@code reversible} (ou a tag {@code synapse:reversible_smelting}, na fornalha).
 */
@GameTestHolder(Synapse.MODID)
@PrefixGameTestTemplate(false)
public class ReuptakeCycleGameTests {
    private static final String TEMPLATE = "empty_9x4x9";
    /** Passos da volta. As cadeias de receitas de um ingrediente só são curtas. */
    private static final int MAX_STEPS = 6;
    private static final double EPSILON = 1e-6;

    /** Uma conversão: cada unidade de {@code from} vira {@code yield} de {@code to}. */
    private record Edge(String recipe, Item from, Item to, double yield, boolean reuptake) {}

    @GameTest(template = TEMPLATE)
    public static void noRecipeCycleProfitsFromReuptake(GameTestHelper helper) {
        List<Edge> machines = machineEdges(helper, true);
        List<String> found = findCycles(machines, others(helper));
        helper.assertTrue(found.isEmpty(), found.size() + " cycles, such as "
                + found.stream().limit(5).collect(Collectors.joining("; ")));
        helper.succeed();
    }

    /** O próprio detector: sem as marcas de reversível, ele precisa achar os ciclos conhecidos. */
    @GameTest(template = TEMPLATE)
    public static void theDetectorFindsUnmarkedCycles(GameTestHelper helper) {
        String found = String.join("\n", findCycles(machineEdges(helper, false), others(helper)));
        for (String recipe : List.of("lysis_mill/quartz", "lysis_mill/glowstone_dust", "lysis_mill/bone_meal",
                "lysis_mill/string_from_wool", "lysis_mill/sand_from_sandstone", "smooth_sandstone")) {
            helper.assertTrue(found.contains(recipe), "missed " + recipe);
        }
        helper.succeed();
    }

    /** As operações das máquinas, com o ganho de um Reuptake cheio. */
    private static List<Edge> machineEdges(GameTestHelper helper, boolean respectMarks) {
        double chance = AugmentEffects.reuptakeChance(Augment.MAX_COUNT);
        List<Edge> edges = new ArrayList<>();
        for (ProcessingMachine machine : ProcessingMachine.values()) {
            machine.operations(helper.getLevel()).filter(operation -> operation.inputs().size() == 1)
                    .forEach(operation -> {
                        boolean reuptake = !respectMarks || !operation.reversible();
                        double used = operation.inputs().getFirst().count() - (reuptake ? chance : 0);
                        ItemStack result = operation.result().get();
                        for (ItemStack input : operation.inputs().getFirst().getItems()) {
                            add(edges, operation.id().toString(), input.getItem(), result, used, reuptake);
                        }
                    });
        }
        return edges;
    }

    /** As outras receitas em que um item só basta para todos os ingredientes. */
    private static List<Edge> others(GameTestHelper helper) {
        List<Edge> edges = new ArrayList<>();
        var registries = helper.getLevel().registryAccess();
        for (RecipeHolder<?> holder : helper.getLevel().getRecipeManager().getRecipes()) {
            if (holder.value() instanceof ProcessingRecipe) {
                continue;
            }
            List<Ingredient> ingredients = holder.value().getIngredients().stream()
                    .filter(ingredient -> !ingredient.isEmpty()).toList();
            ItemStack result = holder.value().getResultItem(registries);
            if (ingredients.isEmpty() || result == null || result.isEmpty()) {
                continue;
            }
            for (ItemStack input : ingredients.getFirst().getItems()) {
                if (ingredients.stream().allMatch(ingredient -> ingredient.test(input))) {
                    add(edges, holder.id().toString(), input.getItem(), result, ingredients.size(), false);
                }
            }
        }
        return edges;
    }

    private static void add(List<Edge> edges, String recipe, Item from, ItemStack to, double used, boolean reuptake) {
        if (!to.isEmpty() && from != to.getItem() && from != Items.BARRIER) {
            edges.add(new Edge(recipe, from, to.getItem(), to.getCount() / used, reuptake));
        }
    }

    /** Para cada operação com Reuptake, o melhor caminho de volta do resultado ao ingrediente. */
    private static List<String> findCycles(List<Edge> machines, List<Edge> others) {
        Map<Item, List<Edge>> outgoing = new HashMap<>();
        for (List<Edge> edges : Arrays.asList(machines, others)) {
            edges.forEach(edge -> outgoing.computeIfAbsent(edge.from(), item -> new ArrayList<>()).add(edge));
        }
        Set<Edge> boosted = machines.stream().filter(Edge::reuptake).collect(Collectors.toSet());
        Map<Item, Map<Item, Double>> reachable = new HashMap<>();
        List<String> found = new ArrayList<>();
        for (Edge edge : boosted) {
            double back = reachable.computeIfAbsent(edge.to(), item -> bestYields(outgoing, item))
                    .getOrDefault(edge.from(), 0.0);
            if (edge.yield() * back > 1 + EPSILON) {
                found.add(edge.recipe() + " (" + edge.from() + " x" + edge.yield() * back + ")");
            }
        }
        return found;
    }

    /** Quanto de cada item uma unidade de {@code start} rende, no melhor caminho de até {@link #MAX_STEPS}. */
    private static Map<Item, Double> bestYields(Map<Item, List<Edge>> outgoing, Item start) {
        Map<Item, Double> best = new HashMap<>(Map.of(start, 1.0));
        Map<Item, Double> frontier = Map.of(start, 1.0);
        for (int step = 0; step < MAX_STEPS && !frontier.isEmpty(); step++) {
            Map<Item, Double> next = new HashMap<>();
            frontier.forEach((item, amount) -> {
                for (Edge edge : outgoing.getOrDefault(item, List.of())) {
                    double yield = amount * edge.yield();
                    if (yield > best.getOrDefault(edge.to(), 0.0) + EPSILON) {
                        best.put(edge.to(), yield);
                        next.put(edge.to(), yield);
                    }
                }
            });
            frontier = next;
        }
        return best;
    }
}
