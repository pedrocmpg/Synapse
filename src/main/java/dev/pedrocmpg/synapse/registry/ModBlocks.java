package dev.pedrocmpg.synapse.registry;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Function;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.generator.GeneratorBlock;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorBlock;
import dev.pedrocmpg.synapse.machine.processing.ProcessingBlock;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.material.SynapseAlloy;
import dev.pedrocmpg.synapse.resonance.ResonancePylonBlock;
import dev.pedrocmpg.synapse.resonance.ResonatorCoreBlock;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Synapse.MODID);

    public static final DeferredBlock<SimpleGeneratorBlock> SIMPLE_GENERATOR = BLOCKS.registerBlock("simple_generator",
            SimpleGeneratorBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 13 : 0));

    /** Sem item próprio: é colocado pelos itens de conduit. */
    public static final DeferredBlock<ConduitBundleBlock> CONDUIT_BUNDLE = BLOCKS.registerBlock("conduit_bundle",
            ConduitBundleBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(1.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion()
                    // A forma depende das conexões guardadas no block entity.
                    .dynamicShape()
                    // Sem isto o cubo pequeno contaria como não sólido e a água o levaria embora.
                    .forceSolidOn()
                    // Os drops dependem do conteúdo e vêm do próprio bloco.
                    .noLootTable());

    public static final Map<SynapseOre, DeferredBlock<Block>> ORES = perOre(ore -> BLOCKS.registerSimpleBlock(
            ore.oreId(),
            BlockBehaviour.Properties.of()
                    .mapColor(ore.host().mapColor())
                    .strength(ore.host().hardness(), 3.0F)
                    .sound(ore.host().sound())
                    .requiresCorrectToolForDrops()));

    public static final Map<SynapseOre, DeferredBlock<Block>> RAW_BLOCKS = perOre(ore -> BLOCKS.registerSimpleBlock(
            ore.rawBlockId(),
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(5.0F, 6.0F)
                    .sound(SoundType.STONE)
                    .requiresCorrectToolForDrops()));

    public static final DeferredBlock<ResonatorCoreBlock> RESONATOR_CORE = BLOCKS.registerBlock("resonator_core",
            ResonatorCoreBlock::new,
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.METAL)
                    .strength(3.5F)
                    .sound(SoundType.METAL)
                    .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 13 : 0));

    /** Um pilar por tier que tem minério (Sparking a Cascading). */
    public static final Map<SynapseTier, DeferredBlock<ResonancePylonBlock>> PYLONS = new EnumMap<>(SynapseTier.class);

    static {
        for (SynapseOre ore : SynapseOre.values()) {
            SynapseTier tier = ore.tier();
            PYLONS.put(tier, BLOCKS.registerBlock(tier.getSerializedName() + "_resonance_pylon",
                    properties -> new ResonancePylonBlock(tier, properties),
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(3.0F)
                            .sound(SoundType.METAL)
                            .noOcclusion()
                            .lightLevel(state -> state.getValue(ResonancePylonBlock.ACTIVE) ? 10 : 0)));
        }
    }

    public static final Map<GeneratorType, Map<SynapseTier, DeferredBlock<GeneratorBlock>>> GENERATORS =
            new EnumMap<>(GeneratorType.class);

    static {
        for (GeneratorType type : GeneratorType.values()) {
            Map<SynapseTier, DeferredBlock<GeneratorBlock>> byTier = new EnumMap<>(SynapseTier.class);
            for (SynapseTier tier : SynapseTier.WITH_CONTENT) {
                byTier.put(tier, BLOCKS.registerBlock(type.blockId(tier),
                        properties -> new GeneratorBlock(type, tier, properties),
                        BlockBehaviour.Properties.of()
                                .mapColor(MapColor.METAL)
                                .strength(3.5F)
                                .sound(SoundType.METAL)
                                .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 13 : 0)));
            }
            GENERATORS.put(type, byTier);
        }
    }

    public static final Map<ProcessingMachine, Map<SynapseTier, DeferredBlock<ProcessingBlock>>> PROCESSING =
            new EnumMap<>(ProcessingMachine.class);

    static {
        for (ProcessingMachine machine : ProcessingMachine.values()) {
            Map<SynapseTier, DeferredBlock<ProcessingBlock>> byTier = new EnumMap<>(SynapseTier.class);
            for (SynapseTier tier : SynapseTier.WITH_CONTENT) {
                byTier.put(tier, BLOCKS.registerBlock(machine.blockId(tier),
                        properties -> new ProcessingBlock(machine, tier, properties),
                        BlockBehaviour.Properties.of()
                                .mapColor(MapColor.METAL)
                                .strength(3.5F)
                                .sound(SoundType.METAL)
                                .lightLevel(state -> state.getValue(MachineBlock.LIT) ? 13 : 0)));
            }
            PROCESSING.put(machine, byTier);
        }
    }

    public static final Map<SynapseAlloy, DeferredBlock<Block>> ALLOY_BLOCKS = new EnumMap<>(SynapseAlloy.class);

    static {
        for (SynapseAlloy alloy : SynapseAlloy.values()) {
            ALLOY_BLOCKS.put(alloy, BLOCKS.registerSimpleBlock(alloy.blockId(),
                    BlockBehaviour.Properties.of()
                            .mapColor(MapColor.METAL)
                            .strength(5.0F, 6.0F)
                            .sound(SoundType.METAL)
                            .requiresCorrectToolForDrops()));
        }
    }

    private static <T> Map<SynapseOre, T> perOre(Function<SynapseOre, T> register) {
        Map<SynapseOre, T> map = new EnumMap<>(SynapseOre.class);
        for (SynapseOre ore : SynapseOre.values()) {
            map.put(ore, register.apply(ore));
        }
        return Collections.unmodifiableMap(map);
    }

    private ModBlocks() {}
}
