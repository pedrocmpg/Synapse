package dev.pedrocmpg.synapse.worldgen;

import java.util.Optional;

import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockMatchTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.RuleTest;
import net.minecraft.world.level.levelgen.structure.templatesystem.TagMatchTest;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.common.Tags;

/** A rocha em que um minério aparece: em que biomas, o que ele substitui e como se parece. */
public enum OreHost {
    STONE(BiomeTags.IS_OVERWORLD, "stone", "stone", MapColor.STONE, SoundType.STONE, 3.0F),
    DEEPSLATE(BiomeTags.IS_OVERWORLD, "deepslate", "deepslate_top", MapColor.DEEPSLATE, SoundType.DEEPSLATE, 4.5F),
    NETHERRACK(BiomeTags.IS_NETHER, "netherrack", "netherrack", MapColor.NETHER, SoundType.NETHER_ORE, 3.0F),
    /** Só as ilhas externas: a ilha do dragão é o bioma {@code the_end}, que fica fora da tag. */
    END_STONE(Tags.Biomes.IS_OUTER_END_ISLAND, "end_stone", "end_stone", MapColor.SAND, SoundType.STONE, 3.0F);

    private final TagKey<Biome> biomes;
    private final String sideTexture;
    private final String endTexture;
    private final MapColor mapColor;
    private final SoundType sound;
    private final float hardness;

    OreHost(TagKey<Biome> biomes, String sideTexture, String endTexture, MapColor mapColor, SoundType sound,
            float hardness) {
        this.biomes = biomes;
        this.sideTexture = sideTexture;
        this.endTexture = endTexture;
        this.mapColor = mapColor;
        this.sound = sound;
        this.hardness = hardness;
    }

    public TagKey<Biome> biomes() {
        return biomes;
    }

    /** Textura vanilla (em {@code block/}) das laterais. */
    public String sideTexture() {
        return sideTexture;
    }

    /** Textura vanilla do topo e do fundo. */
    public String endTexture() {
        return endTexture;
    }

    public MapColor mapColor() {
        return mapColor;
    }

    public SoundType sound() {
        return sound;
    }

    public float hardness() {
        return hardness;
    }

    /** Que blocos o veio substitui. */
    public RuleTest replaceable() {
        return switch (this) {
            case STONE -> new TagMatchTest(BlockTags.STONE_ORE_REPLACEABLES);
            case DEEPSLATE -> new TagMatchTest(BlockTags.DEEPSLATE_ORE_REPLACEABLES);
            case NETHERRACK -> new BlockMatchTest(Blocks.NETHERRACK);
            case END_STONE -> new BlockMatchTest(Blocks.END_STONE);
        };
    }

    /** A tag comum de minérios desta rocha; o NeoForge não define uma para end stone. */
    public Optional<TagKey<Block>> groundTag() {
        return switch (this) {
            case STONE -> Optional.of(Tags.Blocks.ORES_IN_GROUND_STONE);
            case DEEPSLATE -> Optional.of(Tags.Blocks.ORES_IN_GROUND_DEEPSLATE);
            case NETHERRACK -> Optional.of(Tags.Blocks.ORES_IN_GROUND_NETHERRACK);
            case END_STONE -> Optional.empty();
        };
    }
}
