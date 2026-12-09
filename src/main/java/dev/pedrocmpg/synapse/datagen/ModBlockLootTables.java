package dev.pedrocmpg.synapse.datagen;

import java.util.Set;
import java.util.stream.Collectors;

import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;

public class ModBlockLootTables extends BlockLootSubProvider {
    public ModBlockLootTables(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        machine(ModBlocks.SIMPLE_GENERATOR.get());
        machine(ModBlocks.RESONATOR_CORE.get());
        // Provisório até a regra de drop por tier (Etapa 5): o pilar dropa a si mesmo.
        ModBlocks.PYLONS.values().forEach(pylon -> dropSelf(pylon.get()));
        for (SynapseOre ore : SynapseOre.values()) {
            // Silk touch devolve o minério; sem ele, o material bruto, com Fortune.
            Block block = ModBlocks.ORES.get(ore).get();
            add(block, createOreDrop(block, ModItems.RAW_MATERIALS.get(ore).get()));
            dropSelf(ModBlocks.RAW_BLOCKS.get(ore).get());
        }
    }

    /** Máquina sem tier: dropa a si mesma e só mantém a energia com silk touch. */
    private void machine(Block block) {
        add(block, createSingleItemTable(block).apply(CopyComponentsFunction
                .copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                .include(ModDataComponents.ENERGY.get())
                .when(hasSilkTouch())));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(Holder::value).collect(Collectors.toList());
    }
}
