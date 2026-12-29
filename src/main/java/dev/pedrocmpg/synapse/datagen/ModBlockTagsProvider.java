package dev.pedrocmpg.synapse.datagen;

import java.util.concurrent.CompletableFuture;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModBlockTagsProvider extends BlockTagsProvider {
    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
            ExistingFileHelper existingFileHelper) {
        super(output, lookup, Synapse.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.SIMPLE_GENERATOR.get(), ModBlocks.CONDUIT_BUNDLE.get(),
                ModBlocks.RESONATOR_CORE.get());
        ModBlocks.PYLONS.values().forEach(pylon -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(pylon.get()));
        ModBlocks.GENERATORS.values().forEach(byTier ->
                byTier.values().forEach(block -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block.get())));
        ModBlocks.PROCESSING.values().forEach(byTier ->
                byTier.values().forEach(block -> tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block.get())));
        ModBlocks.ALLOY_BLOCKS.forEach((alloy, block) -> {
            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(block.get());
            tag(BlockTags.NEEDS_STONE_TOOL).add(block.get());
            tag(alloy.storageBlockTag()).add(block.get());
            tag(Tags.Blocks.STORAGE_BLOCKS).addTag(alloy.storageBlockTag());
        });
        for (SynapseOre ore : SynapseOre.values()) {
            Block oreBlock = ModBlocks.ORES.get(ore).get();
            Block rawBlock = ModBlocks.RAW_BLOCKS.get(ore).get();
            tag(BlockTags.MINEABLE_WITH_PICKAXE).add(oreBlock, rawBlock);
            tag(ore.toolTag()).add(oreBlock, rawBlock);
            tag(ore.oresBlockTag()).add(oreBlock);
            tag(Tags.Blocks.ORES).addTag(ore.oresBlockTag());
            tag(Tags.Blocks.ORE_RATES_SINGULAR).add(oreBlock);
            ore.host().groundTag().ifPresent(ground -> tag(ground).add(oreBlock));
            tag(ore.storageBlockTag()).add(rawBlock);
            tag(Tags.Blocks.STORAGE_BLOCKS).addTag(ore.storageBlockTag());
        }
    }
}
