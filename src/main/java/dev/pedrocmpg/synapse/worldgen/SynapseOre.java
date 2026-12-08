package dev.pedrocmpg.synapse.worldgen;

import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.VerticalAnchor;
import net.neoforged.neoforge.common.Tags;

/**
 * Os minérios do mod, um por tier, com os nomes no caminho de um sinal no neurônio. É a fonte única de onde
 * cada um aparece e do que precisa para ser minerado; registro, datagen e worldgen iteram sobre ela.
 * Tempest não tem minério.
 */
public enum SynapseOre {
    DENDRITE("dendrite", "Dendrite", SynapseTier.SPARKING, OreHost.STONE, BlockTags.NEEDS_STONE_TOOL,
            9, 16, VerticalAnchor.absolute(0), VerticalAnchor.absolute(80)),
    AXONITE("axonite", "Axonite", SynapseTier.PULSING, OreHost.DEEPSLATE, BlockTags.NEEDS_IRON_TOOL,
            9, 4, VerticalAnchor.absolute(-64), VerticalAnchor.absolute(0)),
    MYELITE("myelite", "Myelite", SynapseTier.SURGING, OreHost.NETHERRACK, BlockTags.NEEDS_DIAMOND_TOOL,
            5, 6, VerticalAnchor.bottom(), VerticalAnchor.top()),
    CORTEXITE("cortexite", "Cortexite", SynapseTier.CASCADING, OreHost.END_STONE, Tags.Blocks.NEEDS_NETHERITE_TOOL,
            4, 6, VerticalAnchor.bottom(), VerticalAnchor.top());

    private final String id;
    private final String displayName;
    private final SynapseTier tier;
    private final OreHost host;
    private final TagKey<Block> toolTag;
    private final int veinSize;
    private final int veinsPerChunk;
    private final VerticalAnchor minHeight;
    private final VerticalAnchor maxHeight;

    SynapseOre(String id, String displayName, SynapseTier tier, OreHost host, TagKey<Block> toolTag, int veinSize,
            int veinsPerChunk, VerticalAnchor minHeight, VerticalAnchor maxHeight) {
        this.id = id;
        this.displayName = displayName;
        this.tier = tier;
        this.host = host;
        this.toolTag = toolTag;
        this.veinSize = veinSize;
        this.veinsPerChunk = veinsPerChunk;
        this.minHeight = minHeight;
        this.maxHeight = maxHeight;
    }

    public String displayName() {
        return displayName;
    }

    public SynapseTier tier() {
        return tier;
    }

    public OreHost host() {
        return host;
    }

    /** A tag que define a picareta mínima. */
    public TagKey<Block> toolTag() {
        return toolTag;
    }

    public int veinSize() {
        return veinSize;
    }

    public int veinsPerChunk() {
        return veinsPerChunk;
    }

    public VerticalAnchor minHeight() {
        return minHeight;
    }

    public VerticalAnchor maxHeight() {
        return maxHeight;
    }

    public String oreId() {
        return id + "_ore";
    }

    public String rawId() {
        return "raw_" + id;
    }

    public String rawBlockId() {
        return "raw_" + id + "_block";
    }

    public TagKey<Block> oresBlockTag() {
        return BlockTags.create(common("ores/" + id));
    }

    public TagKey<Item> oresItemTag() {
        return ItemTags.create(common("ores/" + id));
    }

    public TagKey<Item> rawTag() {
        return ItemTags.create(common("raw_materials/" + id));
    }

    public TagKey<Block> storageBlockTag() {
        return BlockTags.create(common("storage_blocks/raw_" + id));
    }

    public TagKey<Item> storageItemTag() {
        return ItemTags.create(common("storage_blocks/raw_" + id));
    }

    private static ResourceLocation common(String path) {
        return ResourceLocation.fromNamespaceAndPath("c", path);
    }
}
