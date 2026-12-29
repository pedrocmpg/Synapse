package dev.pedrocmpg.synapse.material;

import java.util.Locale;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * As ligas do mod, feitas só na Synthesis Matrix. Uma liga nova é uma entrada aqui e a mistura dela em
 * {@code ProcessingRecipes}: lingote, bloco, tags, modelos, nomes e drops saem desta lista.
 */
public enum SynapseAlloy {
    /** Condutora: axons de tier alto e partes elétricas. */
    SYNAPTIC_COPPER("Synaptic Copper", 0xFF9A5C),
    /** Estrutural: carcaças, pilares e multiblocos. */
    NEURAL_STEEL("Neural Steel", 0x8C9BB0),
    /** Resistente: fluidos e químicos. */
    IONIC_BRONZE("Ionic Bronze", 0xC9A24B),
    /** Térmica: calor e resfriamento. */
    CORTICAL_ALLOY("Cortical Alloy", 0x4FA9B8);

    private final String displayName;
    private final int color;

    SynapseAlloy(String displayName, int color) {
        this.displayName = displayName;
        this.color = color;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String ingotId() {
        return id() + "_ingot";
    }

    public String blockId() {
        return id() + "_block";
    }

    public String displayName() {
        return displayName;
    }

    /** Cor opaca em 0xAARRGGBB. */
    public int argb() {
        return 0xFF000000 | color;
    }

    public TagKey<Item> ingotTag() {
        return ItemTags.create(common("ingots/" + id()));
    }

    public TagKey<Block> storageBlockTag() {
        return BlockTags.create(common("storage_blocks/" + id()));
    }

    public TagKey<Item> storageItemTag() {
        return ItemTags.create(common("storage_blocks/" + id()));
    }

    private static ResourceLocation common(String path) {
        return ResourceLocation.fromNamespaceAndPath("c", path);
    }
}
