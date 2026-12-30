package dev.pedrocmpg.synapse.machine.processing;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;

import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.recipe.ProcessingRecipe;
import dev.pedrocmpg.synapse.registry.ModTags;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.jetbrains.annotations.Nullable;

/**
 * Uma receita vista por uma máquina de processamento, seja ela própria do mod ou de fornalha.
 * {@code energy} e {@code ticks} são os do tier Sparking; a máquina aplica o tier dela.
 *
 * @param reversible outra receita desfaz esta sem perda: o Reuptake a ignora, senão criaria itens
 */
public record Operation(ResourceLocation id, List<SizedIngredient> inputs, Supplier<ItemStack> result, int energy,
        int ticks, boolean reversible) {
    /** O custo configurado vale para o tempo padrão de fornalha; receitas mais longas custam na proporção. */
    static Operation smelting(RecipeHolder<SmeltingRecipe> holder, HolderLookup.Provider registries) {
        SmeltingRecipe recipe = holder.value();
        ProcessingMachine machine = ProcessingMachine.CATALYST_FURNACE;
        int ticks = Math.max(1, recipe.getCookingTime());
        long energy = (long) SynapseConfig.processingEnergy(machine) * ticks / machine.defaultTicks();
        return new Operation(holder.id(),
                recipe.getIngredients().stream().map(ingredient -> new SizedIngredient(ingredient, 1)).toList(),
                () -> recipe.getResultItem(registries), (int) Math.min(Integer.MAX_VALUE, energy), ticks,
                recipe.getResultItem(registries).is(ModTags.REVERSIBLE_SMELTING)
                        || recipe.getIngredients().stream().flatMap(ingredient -> Arrays.stream(ingredient.getItems()))
                                .anyMatch(stack -> stack.is(ModTags.REVERSIBLE_SMELTING)));
    }

    static Operation of(RecipeHolder<ProcessingRecipe> holder) {
        ProcessingRecipe recipe = holder.value();
        return new Operation(holder.id(), recipe.ingredients(), recipe.result()::stack,
                SynapseConfig.processingEnergy(recipe.machine()), SynapseConfig.processingTicks(recipe.machine()),
                recipe.reversible());
    }

    /** O slot que atende cada ingrediente, ou {@code null} se as pilhas não são exatamente esta receita. */
    @Nullable
    public int[] match(List<ItemStack> stacks) {
        return match(inputs, stacks);
    }

    @Nullable
    public static int[] match(List<SizedIngredient> inputs, List<ItemStack> stacks) {
        int[] slots = assign(inputs, stacks);
        if (slots == null) {
            return null;
        }
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] < 0 || stacks.get(slots[i]).getCount() < inputs.get(i).count()) {
                return null;
            }
        }
        return slots;
    }

    /** Se as pilhas podem ser parte desta receita, ainda que faltem ingredientes. */
    public boolean canContain(List<ItemStack> stacks) {
        return assign(inputs, stacks) != null;
    }

    /**
     * Dá a cada pilha não vazia um ingrediente só dela, em qualquer ordem e sem olhar quantidades. Devolve o
     * slot de cada ingrediente (-1 se nenhum), ou {@code null} se alguma pilha sobra.
     */
    @Nullable
    private static int[] assign(List<SizedIngredient> inputs, List<ItemStack> stacks) {
        int[] slots = new int[inputs.size()];
        Arrays.fill(slots, -1);
        return assign(inputs, stacks, 0, slots) ? slots : null;
    }

    private static boolean assign(List<SizedIngredient> inputs, List<ItemStack> stacks, int slot, int[] slots) {
        if (slot == stacks.size()) {
            return true;
        }
        if (stacks.get(slot).isEmpty()) {
            return assign(inputs, stacks, slot + 1, slots);
        }
        for (int i = 0; i < slots.length; i++) {
            if (slots[i] < 0 && inputs.get(i).ingredient().test(stacks.get(slot))) {
                slots[i] = slot;
                if (assign(inputs, stacks, slot + 1, slots)) {
                    return true;
                }
                slots[i] = -1;
            }
        }
        return false;
    }
}
