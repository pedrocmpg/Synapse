package dev.pedrocmpg.synapse.registry;

import java.util.EnumMap;
import java.util.Map;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.item.SynapticWrenchItem;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Synapse.MODID);

    public static final DeferredItem<BlockItem> SIMPLE_GENERATOR = ITEMS.registerSimpleBlockItem("simple_generator",
            ModBlocks.SIMPLE_GENERATOR);

    public static final DeferredItem<ConduitItem> SPARKING_ENERGY_AXON = ITEMS.registerItem("sparking_energy_axon",
            properties -> new ConduitItem(ModBlocks.CONDUIT_BUNDLE.get(), ConduitKind.ENERGY, SynapseTier.SPARKING,
                    properties));

    public static final DeferredItem<SynapticWrenchItem> SYNAPTIC_WRENCH = ITEMS.registerItem("synaptic_wrench",
            SynapticWrenchItem::new, new Item.Properties().stacksTo(1));

    public static final Map<SynapseOre, DeferredItem<BlockItem>> ORES = new EnumMap<>(SynapseOre.class);
    public static final Map<SynapseOre, DeferredItem<Item>> RAW_MATERIALS = new EnumMap<>(SynapseOre.class);
    public static final Map<SynapseOre, DeferredItem<BlockItem>> RAW_BLOCKS = new EnumMap<>(SynapseOre.class);

    static {
        for (SynapseOre ore : SynapseOre.values()) {
            ORES.put(ore, ITEMS.registerSimpleBlockItem(ore.oreId(), ModBlocks.ORES.get(ore)));
            RAW_MATERIALS.put(ore, ITEMS.registerSimpleItem(ore.rawId()));
            RAW_BLOCKS.put(ore, ITEMS.registerSimpleBlockItem(ore.rawBlockId(), ModBlocks.RAW_BLOCKS.get(ore)));
        }
    }

    private ModItems() {}
}
