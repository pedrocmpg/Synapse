package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Synapse.MODID);

    public static final DeferredItem<BlockItem> BASIC_GENERATOR = ITEMS.registerSimpleBlockItem("basic_generator",
            ModBlocks.BASIC_GENERATOR);

    private ModItems() {}
}
