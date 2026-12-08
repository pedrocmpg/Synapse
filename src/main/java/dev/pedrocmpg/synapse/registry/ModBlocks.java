package dev.pedrocmpg.synapse.registry;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.generator.SimpleGeneratorBlock;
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

    private ModBlocks() {}
}
