package dev.pedrocmpg.synapse.datagen;

import java.util.concurrent.CompletableFuture;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.registry.ModItems;
import dev.pedrocmpg.synapse.registry.ModTags;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;

public class ModItemTagsProvider extends ItemTagsProvider {
    public ModItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookup,
            CompletableFuture<TagsProvider.TagLookup<Block>> blockTags, ExistingFileHelper existingFileHelper) {
        super(output, lookup, blockTags, Synapse.MODID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.Provider provider) {
        tag(Tags.Items.TOOLS_WRENCH).add(ModItems.SYNAPTIC_WRENCH.get());
        ModItems.ENGRAMS.forEach((tier, engram) -> {
            tag(ModItems.engramTag(tier)).add(engram.get());
            tag(Tags.Items.GEMS).addTag(ModItems.engramTag(tier));
        });
        ModItems.DUSTS.forEach((dust, item) -> {
            tag(dust.tag()).add(item.get());
            tag(Tags.Items.DUSTS).addTag(dust.tag());
        });
        // Outros mods moem lingotes de volta em dust; o arenito liso volta a areia na Lysis Mill; a esponja se
        // molha de novo na água.
        tag(ModTags.REVERSIBLE_SMELTING).addTag(Tags.Items.DUSTS)
                .add(Items.SMOOTH_SANDSTONE, Items.SMOOTH_RED_SANDSTONE, Items.SPONGE);
        ModItems.ALLOY_INGOTS.forEach((alloy, ingot) -> {
            tag(alloy.ingotTag()).add(ingot.get());
            tag(Tags.Items.INGOTS).addTag(alloy.ingotTag());
            copy(alloy.storageBlockTag(), alloy.storageItemTag());
            tag(Tags.Items.STORAGE_BLOCKS).addTag(alloy.storageItemTag());
        });
        for (SynapseOre ore : SynapseOre.values()) {
            tag(ore.rawTag()).add(ModItems.RAW_MATERIALS.get(ore).get());
            tag(Tags.Items.RAW_MATERIALS).addTag(ore.rawTag());
            copy(ore.oresBlockTag(), ore.oresItemTag());
            copy(ore.storageBlockTag(), ore.storageItemTag());
            tag(Tags.Items.ORES).addTag(ore.oresItemTag());
            tag(Tags.Items.STORAGE_BLOCKS).addTag(ore.storageItemTag());
            tag(Tags.Items.ORE_RATES_SINGULAR).add(ModItems.ORES.get(ore).get().asItem());
            ore.host().groundTag().ifPresent(ground -> tag(ItemTags.create(ground.location()))
                    .add(ModItems.ORES.get(ore).get().asItem()));
        }
    }
}
