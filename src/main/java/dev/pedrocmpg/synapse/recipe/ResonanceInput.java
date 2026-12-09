package dev.pedrocmpg.synapse.recipe;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeInput;

/** O que está nos dois slots de entrada do Resonator Core. */
public record ResonanceInput(ItemStack base, ItemStack catalyst) implements RecipeInput {
    @Override
    public ItemStack getItem(int index) {
        return switch (index) {
            case 0 -> base;
            case 1 -> catalyst;
            default -> throw new IllegalArgumentException("No slot " + index);
        };
    }

    @Override
    public int size() {
        return 2;
    }
}
