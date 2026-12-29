package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.EngramBurnerBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.generator.NerveSiphonBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.SculkTransducerBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorBlockEntity;
import dev.pedrocmpg.synapse.machine.processing.ProcessingBlockEntity;
import dev.pedrocmpg.synapse.resonance.ResonatorCoreBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Synapse.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SimpleGeneratorBlockEntity>> SIMPLE_GENERATOR =
            BLOCK_ENTITIES.register("simple_generator", () -> BlockEntityType.Builder
                    .of(SimpleGeneratorBlockEntity::new, ModBlocks.SIMPLE_GENERATOR.get())
                    .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ConduitBundleBlockEntity>> CONDUIT_BUNDLE =
            BLOCK_ENTITIES.register("conduit_bundle", () -> BlockEntityType.Builder
                    .of(ConduitBundleBlockEntity::new, ModBlocks.CONDUIT_BUNDLE.get())
                    .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ResonatorCoreBlockEntity>> RESONATOR_CORE =
            BLOCK_ENTITIES.register("resonator_core", () -> BlockEntityType.Builder
                    .of(ResonatorCoreBlockEntity::new, ModBlocks.RESONATOR_CORE.get())
                    .build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SculkTransducerBlockEntity>> SCULK_TRANSDUCER =
            generator(GeneratorType.SCULK_TRANSDUCER, SculkTransducerBlockEntity::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NerveSiphonBlockEntity>> NERVE_SIPHON =
            generator(GeneratorType.NERVE_SIPHON, NerveSiphonBlockEntity::new);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EngramBurnerBlockEntity>> ENGRAM_BURNER =
            generator(GeneratorType.ENGRAM_BURNER, EngramBurnerBlockEntity::new);

    /** Um tipo só para todas as máquinas de processamento, em todos os tiers. */
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ProcessingBlockEntity>> PROCESSING =
            BLOCK_ENTITIES.register("processing_machine", () -> BlockEntityType.Builder
                    .of(ProcessingBlockEntity::new, ModBlocks.PROCESSING.values().stream()
                            .flatMap(byTier -> byTier.values().stream())
                            .map(block -> block.get()).toArray(Block[]::new))
                    .build(null));

    /** Um tipo de block entity por gerador, válido para os blocos de todos os tiers dele. */
    private static <T extends BlockEntity> DeferredHolder<BlockEntityType<?>, BlockEntityType<T>> generator(
            GeneratorType type, BlockEntityType.BlockEntitySupplier<T> factory) {
        return BLOCK_ENTITIES.register(type.id(), () -> BlockEntityType.Builder
                .of(factory, ModBlocks.GENERATORS.get(type).values().stream()
                        .map(block -> block.get()).toArray(Block[]::new))
                .build(null));
    }

    private ModBlockEntities() {}
}
