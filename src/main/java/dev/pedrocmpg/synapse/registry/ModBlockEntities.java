package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.generator.BasicGeneratorBlockEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, Synapse.MODID);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BasicGeneratorBlockEntity>> BASIC_GENERATOR =
            BLOCK_ENTITIES.register("basic_generator", () -> BlockEntityType.Builder
                    .of(BasicGeneratorBlockEntity::new, ModBlocks.BASIC_GENERATOR.get())
                    .build(null));

    private ModBlockEntities() {}
}
