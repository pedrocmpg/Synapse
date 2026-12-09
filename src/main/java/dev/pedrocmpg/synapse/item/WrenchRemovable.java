package dev.pedrocmpg.synapse.item;

import java.util.List;

import net.minecraft.world.item.ItemStack;

/** Um block entity, ou um bloco sem ele, que a Synaptic Wrench retira direto para o inventário. */
public interface WrenchRemovable {
    /** Os itens que representam o bloco, já com o que ele preserva (energia, configurações). */
    List<ItemStack> wrenchItems();
}
