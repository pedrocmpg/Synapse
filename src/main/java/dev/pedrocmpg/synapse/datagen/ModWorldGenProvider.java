package dev.pedrocmpg.synapse.datagen;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModDamageTypes;
import dev.pedrocmpg.synapse.worldgen.SynapseOre;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistrySetBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.PackOutput;
import net.minecraft.data.worldgen.BootstrapContext;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.configurations.OreConfiguration;
import net.minecraft.world.level.levelgen.placement.BiomeFilter;
import net.minecraft.world.level.levelgen.placement.CountPlacement;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.neoforged.neoforge.common.data.DatapackBuiltinEntriesProvider;
import net.neoforged.neoforge.common.world.BiomeModifier;
import net.neoforged.neoforge.common.world.BiomeModifiers;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Entradas de datapack do mod. Por minério: um veio (configured feature), onde ele é sorteado (placed feature)
 * e em que biomas. Além deles, os tipos de dano.
 */
public class ModWorldGenProvider extends DatapackBuiltinEntriesProvider {
    private static final RegistrySetBuilder BUILDER = new RegistrySetBuilder()
            .add(Registries.DAMAGE_TYPE, ModWorldGenProvider::damageTypes)
            .add(Registries.CONFIGURED_FEATURE, ModWorldGenProvider::configuredFeatures)
            .add(Registries.PLACED_FEATURE, ModWorldGenProvider::placedFeatures)
            .add(NeoForgeRegistries.Keys.BIOME_MODIFIERS, ModWorldGenProvider::biomeModifiers);

    public ModWorldGenProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
        super(output, registries, BUILDER, Set.of(Synapse.MODID));
    }

    private static void damageTypes(BootstrapContext<DamageType> context) {
        context.register(ModDamageTypes.NERVE_SIPHON, new DamageType("synapse.nerve_siphon", 0.1F));
    }

    private static void configuredFeatures(BootstrapContext<ConfiguredFeature<?, ?>> context) {
        for (SynapseOre ore : SynapseOre.values()) {
            context.register(key(Registries.CONFIGURED_FEATURE, ore), new ConfiguredFeature<>(Feature.ORE,
                    new OreConfiguration(ore.host().replaceable(),
                            ModBlocks.ORES.get(ore).get().defaultBlockState(), ore.veinSize())));
        }
    }

    private static void placedFeatures(BootstrapContext<PlacedFeature> context) {
        HolderGetter<ConfiguredFeature<?, ?>> configured = context.lookup(Registries.CONFIGURED_FEATURE);
        for (SynapseOre ore : SynapseOre.values()) {
            context.register(key(Registries.PLACED_FEATURE, ore), new PlacedFeature(
                    configured.getOrThrow(key(Registries.CONFIGURED_FEATURE, ore)),
                    List.of(CountPlacement.of(ore.veinsPerChunk()), InSquarePlacement.spread(),
                            HeightRangePlacement.uniform(ore.minHeight(), ore.maxHeight()), BiomeFilter.biome())));
        }
    }

    private static void biomeModifiers(BootstrapContext<BiomeModifier> context) {
        HolderGetter<Biome> biomes = context.lookup(Registries.BIOME);
        HolderGetter<PlacedFeature> placed = context.lookup(Registries.PLACED_FEATURE);
        for (SynapseOre ore : SynapseOre.values()) {
            context.register(key(NeoForgeRegistries.Keys.BIOME_MODIFIERS, ore),
                    new BiomeModifiers.AddFeaturesBiomeModifier(biomes.getOrThrow(ore.host().biomes()),
                            HolderSet.direct(placed.getOrThrow(key(Registries.PLACED_FEATURE, ore))),
                            GenerationStep.Decoration.UNDERGROUND_ORES));
        }
    }

    private static <T> ResourceKey<T> key(ResourceKey<? extends net.minecraft.core.Registry<T>> registry,
            SynapseOre ore) {
        return ResourceKey.create(registry, ResourceLocation.fromNamespaceAndPath(Synapse.MODID, ore.oreId()));
    }
}
