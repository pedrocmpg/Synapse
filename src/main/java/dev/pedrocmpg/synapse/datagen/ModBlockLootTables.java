package dev.pedrocmpg.synapse.datagen;

import java.util.Set;
import java.util.stream.Collectors;

import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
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
