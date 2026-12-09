package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorBlockEntity;
import dev.pedrocmpg.synapse.resonance.ResonatorCoreBlockEntity;
import net.minecraft.core.registries.Registries;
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

    private ModBlockEntities() {}
}
