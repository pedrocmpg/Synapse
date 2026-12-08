package dev.pedrocmpg.synapse.datagen;

import java.util.concurrent.CompletableFuture;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.tags.BlockTags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModBlockTagsProvider extends BlockTagsProvider {
    public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
            ExistingFileHelper existingFileHelper) {
        super(output, lookup, Synapse.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(BlockTags.MINEABLE_WITH_PICKAXE).add(ModBlocks.SIMPLE_GENERATOR.get(), ModBlocks.CONDUIT_BUNDLE.get());
    }
}
