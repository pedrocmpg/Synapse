package dev.pedrocmpg.synapse.datagen;

import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction;

public class ModBlockLootTables extends BlockLootSubProvider {
    public ModBlockLootTables(HolderLookup.Provider registries) {
        super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
    }

    @Override
    protected void generate() {
        machine(ModBlocks.SIMPLE_GENERATOR.get());
        machine(ModBlocks.RESONATOR_CORE.get());
        ModBlocks.PYLONS.forEach((tier, pylon) -> tiered(pylon.get(), MainMaterial.pylon(tier).item()));
        ModBlocks.GENERATORS.values().forEach(byTier -> byTier.forEach(this::tieredMachine));
        ModBlocks.PROCESSING.values().forEach(byTier -> byTier.forEach(this::tieredMachine));
        ModBlocks.ALLOY_BLOCKS.values().forEach(block -> dropSelf(block.get()));
        for (SynapseOre ore : SynapseOre.values()) {
            // Silk touch devolve o minério; sem ele, o material bruto, com Fortune.
            Block block = ModBlocks.ORES.get(ore).get();
            add(block, createOreDrop(block, ModItems.RAW_MATERIALS.get(ore).get()));
            dropSelf(ModBlocks.RAW_BLOCKS.get(ore).get());
        }
    }

    private void tieredMachine(SynapseTier tier, Supplier<? extends Block> block) {
        // O Epiphanic não tem receita, então não há material para devolver.
        if (SynapseTier.CRAFTABLE.contains(tier)) {
            tiered(block.get(), MainMaterial.machine(tier).item());
        } else {
            machine(block.get());
        }
    }

    /** Máquina sem tier: dropa a si mesma e só mantém a energia e a configuração com silk touch. */
    private void machine(Block block) {
        add(block, createSingleItemTable(block).apply(CopyComponentsFunction
                .copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                .include(ModDataComponents.ENERGY.get())
                .include(ModDataComponents.MACHINE_CONFIG.get())
                .include(ModDataComponents.AUGMENTS.get())
                .when(hasSilkTouch())));
    }

    /**
     * Bloco com tier: com silk touch dropa a si mesmo (com a energia, se guardar alguma); sem ele, uma unidade
     * do material principal da receita.
     */
    private void tiered(Block block, ItemLike material) {
        add(block, createSilkTouchDispatchTable(block, applyExplosionCondition(block, LootItem.lootTableItem(material)))
                .apply(CopyComponentsFunction
                        .copyComponents(CopyComponentsFunction.Source.BLOCK_ENTITY)
                        .include(ModDataComponents.ENERGY.get())
                        .include(ModDataComponents.MACHINE_CONFIG.get())
                        .include(ModDataComponents.AUGMENTS.get())
                        .include(ModDataComponents.STRESS.get())
                        .when(hasSilkTouch())));
    }

    @Override
    protected Iterable<Block> getKnownBlocks() {
        return ModBlocks.BLOCKS.getEntries().stream().map(Holder::value).collect(Collectors.toList());
    }
}
