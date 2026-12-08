package dev.pedrocmpg.synapse.config;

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

    public static final ModConfigSpec SPEC = BUILDER.build();

    private SynapseConfig() {}
}
