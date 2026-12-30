package dev.pedrocmpg.synapse.registry;

import java.util.EnumMap;
import java.util.Map;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentItem;
import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.item.ReceptorItem;
import dev.pedrocmpg.synapse.item.SynapticWrenchItem;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.material.SynapseAlloy;
import dev.pedrocmpg.synapse.material.SynapseDust;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Synapse.MODID);

    public static final DeferredItem<BlockItem> SIMPLE_GENERATOR = ITEMS.registerSimpleBlockItem("simple_generator",
            ModBlocks.SIMPLE_GENERATOR);

    public static final Map<SynapseTier, DeferredItem<ConduitItem>> ENERGY_AXONS = new EnumMap<>(SynapseTier.class);

    static {
        for (SynapseTier tier : SynapseTier.WITH_CONTENT) {
            ENERGY_AXONS.put(tier, ITEMS.registerItem(tier.getSerializedName() + "_energy_axon",
                    properties -> new ConduitItem(ModBlocks.CONDUIT_BUNDLE.get(), ConduitKind.ENERGY, tier,
                            properties)));
        }
    }

    public static final Map<SynapseTier, DeferredItem<ConduitItem>> ITEM_AXONS = new EnumMap<>(SynapseTier.class);

    static {
        for (SynapseTier tier : SynapseTier.WITH_CONTENT) {
            ITEM_AXONS.put(tier, ITEMS.registerItem(tier.getSerializedName() + "_item_axon",
                    properties -> new ConduitItem(ModBlocks.CONDUIT_BUNDLE.get(), ConduitKind.ITEM, tier,
                            properties)));
        }
    }

    /** Os axons de cada tipo de conduit, por tier. */
    public static Map<SynapseTier, DeferredItem<ConduitItem>> axons(ConduitKind kind) {
        return switch (kind) {
            case ENERGY -> ENERGY_AXONS;
            case ITEM -> ITEM_AXONS;
        };
    }

    public static final DeferredItem<ReceptorItem> BASIC_RECEPTOR = ITEMS.registerItem("basic_receptor",
            properties -> new ReceptorItem(ReceptorItem.Kind.BASIC, properties));
    public static final DeferredItem<ReceptorItem> ADVANCED_RECEPTOR = ITEMS.registerItem("advanced_receptor",
            properties -> new ReceptorItem(ReceptorItem.Kind.ADVANCED, properties));

    public static final Map<GeneratorType, Map<SynapseTier, DeferredItem<BlockItem>>> GENERATORS =
            new EnumMap<>(GeneratorType.class);

    static {
        for (GeneratorType type : GeneratorType.values()) {
            Map<SynapseTier, DeferredItem<BlockItem>> byTier = new EnumMap<>(SynapseTier.class);
            ModBlocks.GENERATORS.get(type).forEach((tier, block) ->
                    byTier.put(tier, ITEMS.registerSimpleBlockItem(block)));
            GENERATORS.put(type, byTier);
        }
    }

    public static final Map<ProcessingMachine, Map<SynapseTier, DeferredItem<BlockItem>>> PROCESSING =
            new EnumMap<>(ProcessingMachine.class);

    static {
        for (ProcessingMachine machine : ProcessingMachine.values()) {
            Map<SynapseTier, DeferredItem<BlockItem>> byTier = new EnumMap<>(SynapseTier.class);
            ModBlocks.PROCESSING.get(machine).forEach((tier, block) ->
                    byTier.put(tier, ITEMS.registerSimpleBlockItem(block)));
            PROCESSING.put(machine, byTier);
        }
    }

    /** Ainda sem receita: só no criativo. */
    public static final Map<Augment, DeferredItem<AugmentItem>> AUGMENTS = new EnumMap<>(Augment.class);

    static {
        for (Augment augment : Augment.values()) {
            AUGMENTS.put(augment, ITEMS.registerItem(augment.getSerializedName() + "_augment",
                    properties -> new AugmentItem(augment, properties)));
        }
    }

    public static final Map<SynapseDust, DeferredItem<Item>> DUSTS = new EnumMap<>(SynapseDust.class);

    static {
        for (SynapseDust dust : SynapseDust.values()) {
            DUSTS.put(dust, ITEMS.registerSimpleItem(dust.id()));
        }
    }

    public static final Map<SynapseAlloy, DeferredItem<Item>> ALLOY_INGOTS = new EnumMap<>(SynapseAlloy.class);
    public static final Map<SynapseAlloy, DeferredItem<BlockItem>> ALLOY_BLOCKS = new EnumMap<>(SynapseAlloy.class);

    static {
        for (SynapseAlloy alloy : SynapseAlloy.values()) {
            ALLOY_INGOTS.put(alloy, ITEMS.registerSimpleItem(alloy.ingotId()));
            ALLOY_BLOCKS.put(alloy, ITEMS.registerSimpleBlockItem(ModBlocks.ALLOY_BLOCKS.get(alloy)));
        }
    }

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

    public static final DeferredItem<BlockItem> RESONATOR_CORE =
            ITEMS.registerSimpleBlockItem(ModBlocks.RESONATOR_CORE);
    public static final Map<SynapseTier, DeferredItem<BlockItem>> PYLONS = new EnumMap<>(SynapseTier.class);
    /** Os cristais de tier. */
    public static final Map<SynapseTier, DeferredItem<Item>> ENGRAMS = new EnumMap<>(SynapseTier.class);

    static {
        for (SynapseOre ore : SynapseOre.values()) {
            SynapseTier tier = ore.tier();
            PYLONS.put(tier, ITEMS.registerSimpleBlockItem(ModBlocks.PYLONS.get(tier)));
            ENGRAMS.put(tier, ITEMS.registerSimpleItem(tier.getSerializedName() + "_engram"));
        }
    }

    public static TagKey<Item> engramTag(SynapseTier tier) {
        return ItemTags.create(ResourceLocation.fromNamespaceAndPath("c",
                "gems/" + tier.getSerializedName() + "_engram"));
    }

    private ModItems() {}
}
