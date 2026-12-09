package dev.pedrocmpg.synapse.config;

import dev.pedrocmpg.synapse.tier.SynapseTier;

import java.util.EnumMap;
import java.util.Map;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Constantes de balanceamento. Os valores só devem ser lidos em runtime (com {@code get()}),
 * nunca durante o registro ou em inicializadores estáticos.
 */
public final class SynapseConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.IntValue GENERATOR_CAPACITY = BUILDER
            .comment("Energy buffer of the Simple Generator (FE)")
            .defineInRange("simpleGenerator.capacity", 100_000, 1, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue GENERATOR_FE_PER_TICK = BUILDER
            .comment("Energy produced per tick while burning (FE/t).",
                    "The generator only burns when this whole amount fits, so keep it at or below the capacity.")
            .defineInRange("simpleGenerator.energyPerTick", 40, 1, 1_000_000);

    public static final ModConfigSpec.IntValue GENERATOR_MAX_OUTPUT = BUILDER
            .comment("Maximum energy pushed to each neighbouring block per tick (FE/t)")
            .defineInRange("simpleGenerator.maxOutput", 200, 1, 1_000_000);

    public static final ModConfigSpec.IntValue CONDUIT_MAX_PER_BUNDLE = BUILDER
            .comment("Maximum number of different conduits in a single bundle")
            .defineInRange("conduit.maxPerBundle", 4, 1, 6);

    public static final ModConfigSpec.IntValue ENERGY_CONDUIT_RATE = BUILDER
            .comment("Energy a Sparking energy conduit moves through each connection per tick (FE/t).",
                    "Higher tiers multiply this value.")
            .defineInRange("conduit.energy.sparkingRate", 200, 1, 1_000_000);

    public static final ModConfigSpec.IntValue RESONATOR_CAPACITY = BUILDER
            .comment("Energy buffer of the Resonator Core (FE)")
            .defineInRange("resonanceChamber.capacity", 100_000, 1, Integer.MAX_VALUE);

    public static final ModConfigSpec.IntValue RESONATOR_MAX_INPUT = BUILDER
            .comment("Maximum energy the Resonator Core accepts per transfer (FE).",
                    "Keep it above energy / ticks of the biggest recipe.")
            .defineInRange("resonanceChamber.maxInput", 10_000, 1, Integer.MAX_VALUE);

    /** Custo e tempo mínimo das receitas da câmara, pelo tier delas. */
    private record ResonanceValues(ModConfigSpec.IntValue energy, ModConfigSpec.IntValue ticks) {}

    private static final Map<SynapseTier, ResonanceValues> RESONANCE = new EnumMap<>(SynapseTier.class);

    static {
        defineResonance(SynapseTier.SPARKING, 20_000, 200);
        defineResonance(SynapseTier.PULSING, 100_000, 300);
        defineResonance(SynapseTier.SURGING, 500_000, 400);
        defineResonance(SynapseTier.CASCADING, 2_500_000, 600);
    }

    private static void defineResonance(SynapseTier tier, int energy, int ticks) {
        String path = "resonanceChamber." + tier.getSerializedName() + ".";
        RESONANCE.put(tier, new ResonanceValues(
                BUILDER.comment("Total energy of a " + tier.getSerializedName() + " recipe (FE)")
                        .defineInRange(path + "energy", energy, 1, Integer.MAX_VALUE),
                BUILDER.comment("Minimum duration of a " + tier.getSerializedName() + " recipe (ticks)")
                        .defineInRange(path + "ticks", ticks, 1, 1_000_000)));
    }

    public static boolean hasResonanceValues(SynapseTier tier) {
        return RESONANCE.containsKey(tier);
    }

    public static int resonanceEnergy(SynapseTier tier) {
        return RESONANCE.get(tier).energy().get();
    }

    public static int resonanceTicks(SynapseTier tier) {
        return RESONANCE.get(tier).ticks().get();
    }

    // Precisa ficar depois de todas as definições.
    public static final ModConfigSpec SPEC = BUILDER.build();

    private SynapseConfig() {}
}
