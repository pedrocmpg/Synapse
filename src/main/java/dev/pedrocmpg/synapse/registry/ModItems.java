package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.world.item.BlockItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Synapse.MODID);

    public static final DeferredItem<BlockItem> BASIC_GENERATOR = ITEMS.registerSimpleBlockItem("basic_generator",
            ModBlocks.BASIC_GENERATOR);

    public static final DeferredItem<ConduitItem> SPARKING_ENERGY_AXON = ITEMS.registerItem("sparking_energy_axon",
            properties -> new ConduitItem(ModBlocks.CONDUIT_BUNDLE.get(), ConduitKind.ENERGY, SynapseTier.SPARKING,
                    properties));

    private ModItems() {}
}
