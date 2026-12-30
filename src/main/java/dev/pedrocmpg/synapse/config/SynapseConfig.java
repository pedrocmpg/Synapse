package dev.pedrocmpg.synapse.config;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.generator.GeneratorType;
import dev.pedrocmpg.synapse.machine.processing.ProcessingMachine;
import dev.pedrocmpg.synapse.tier.SynapseTier;

import java.util.EnumMap;
import java.util.List;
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

    public static final ModConfigSpec.IntValue CONDUIT_MAX_PER_BUNDLE = BUILDER
            .comment("Maximum number of different conduits in a single bundle")
            .defineInRange("conduit.maxPerBundle", 4, 1, 6);

    /** Energia por conexão de cada tier de energy axon. Curva própria: não usa o multiplicador do tier. */
    private static final Map<SynapseTier, ModConfigSpec.IntValue> ENERGY_AXON_RATES = new EnumMap<>(SynapseTier.class);

    static {
        defineEnergyAxonRate(SynapseTier.SPARKING, 1_000);
        defineEnergyAxonRate(SynapseTier.PULSING, 10_000);
        defineEnergyAxonRate(SynapseTier.SURGING, 100_000);
        defineEnergyAxonRate(SynapseTier.CASCADING, 1_000_000);
    }

    private static void defineEnergyAxonRate(SynapseTier tier, int rate) {
        ENERGY_AXON_RATES.put(tier, BUILDER
                .comment("Energy a " + tier.getSerializedName() + " energy axon moves through each connection per tick (FE/t)")
                .defineInRange("conduit.energy.rates." + tier.getSerializedName(), rate, 1, 100_000_000));
    }

    /** FE/t por conexão de um energy axon do tier; o Epiphanic é ilimitado. */
    public static int energyAxonRate(SynapseTier tier) {
        ModConfigSpec.IntValue rate = ENERGY_AXON_RATES.get(tier);
        return rate == null ? Integer.MAX_VALUE : rate.get();
    }

    /** Itens por segundo que cada face de input de um item axon extrai. Curva própria, como a da energia. */
    private static final Map<SynapseTier, ModConfigSpec.IntValue> ITEM_AXON_RATES = new EnumMap<>(SynapseTier.class);

    static {
        defineItemAxonRate(SynapseTier.SPARKING, 4);
        defineItemAxonRate(SynapseTier.PULSING, 16);
        defineItemAxonRate(SynapseTier.SURGING, 64);
        defineItemAxonRate(SynapseTier.CASCADING, 256);
    }

    private static void defineItemAxonRate(SynapseTier tier, int rate) {
        ITEM_AXON_RATES.put(tier, BUILDER
                .comment("Items per second a " + tier.getSerializedName()
                        + " item axon moves through each connection (extracting and delivering)")
                .defineInRange("conduit.item.rates." + tier.getSerializedName(), rate, 1, 100_000));
    }

    /** Itens por segundo por conexão de um item axon do tier; o Epiphanic é ilimitado. */
    public static int itemAxonRate(SynapseTier tier) {
        ModConfigSpec.IntValue rate = ITEM_AXON_RATES.get(tier);
        return rate == null ? Integer.MAX_VALUE : rate.get();
    }

    public static final ModConfigSpec.IntValue RESONATOR_CAPACITY = BUILDER
            .comment("Energy buffer of the Resonator Core (FE)")
            .defineInRange("resonanceChamber.capacity", 100_000, 1, Integer.MAX_VALUE);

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

    /** Buffer de cada gerador com tier, no Sparking. */
    private static final Map<GeneratorType, ModConfigSpec.IntValue> GENERATOR_CAPACITIES =
            new EnumMap<>(GeneratorType.class);

    static {
        for (GeneratorType type : GeneratorType.values()) {
            GENERATOR_CAPACITIES.put(type, value("generators." + type.id() + ".capacity",
                    "Energy buffer (FE) at Sparking; higher tiers multiply it", 100_000));
        }
    }

    public static final ModConfigSpec.IntValue SCULK_ENERGY_PER_FREQUENCY = value(
            "generators.sculk_transducer.energyPerFrequency",
            "FE per vibration frequency point (1 to 15) at Sparking; higher tiers multiply it", 100);
    public static final ModConfigSpec.IntValue SCULK_MAX_PER_TICK = value("generators.sculk_transducer.maxPerTick",
            "Maximum generation (FE/t) at Sparking; higher tiers multiply it", 80);
    public static final ModConfigSpec.IntValue SCULK_RADIUS = BUILDER
            .comment("Listening radius in blocks (not scaled by tier)")
            .defineInRange("generators.sculk_transducer.radius", 8, 1, 16);
    public static final ModConfigSpec.IntValue SCULK_MEMORY_TICKS = BUILDER
            .comment("For how long a vibration source is remembered (ticks)")
            .defineInRange("generators.sculk_transducer.memoryTicks", 100, 1, 24_000);
    public static final ModConfigSpec.IntValue SCULK_REPEAT_PERCENT = BUILDER
            .comment("Yield kept for each recent vibration from the same block position (percent)")
            .defineInRange("generators.sculk_transducer.repeatYieldPercent", 50, 0, 100);

    public static final ModConfigSpec.IntValue SIPHON_ENERGY_PER_HEALTH = value(
            "generators.nerve_siphon.energyPerHealth",
            "FE per max health point of each drained mob, per pulse, at Sparking; higher tiers multiply it", 20);
    public static final ModConfigSpec.IntValue SIPHON_INTERVAL = BUILDER
            .comment("Ticks between pulses. Below 10 the mobs' invulnerability frames swallow the damage.")
            .defineInRange("generators.nerve_siphon.intervalTicks", 20, 10, 1200);
    public static final ModConfigSpec.DoubleValue SIPHON_DAMAGE = BUILDER
            .comment("Damage dealt by each pulse (not scaled by tier)")
            .defineInRange("generators.nerve_siphon.damage", 1.0, 0.1, 100.0);
    public static final ModConfigSpec.IntValue SIPHON_RADIUS = BUILDER
            .comment("Drain radius in blocks (not scaled by tier)")
            .defineInRange("generators.nerve_siphon.radius", 5, 1, 16);
    public static final ModConfigSpec.IntValue SIPHON_MAX_TARGETS = BUILDER
            .comment("Maximum mobs drained by one pulse (not scaled by tier)")
            .defineInRange("generators.nerve_siphon.maxTargets", 8, 1, 64);

    public static final ModConfigSpec.IntValue BURNER_ENERGY_PER_XP = value("generators.engram_burner.energyPerXp",
            "FE per experience point at Sparking; higher tiers multiply it", 100);
    public static final ModConfigSpec.IntValue BURNER_MAX_PER_TICK = value("generators.engram_burner.maxPerTick",
            "Maximum generation (FE/t) at Sparking; higher tiers multiply it", 100);
    public static final ModConfigSpec.IntValue BURNER_ORB_RADIUS = BUILDER
            .comment("Radius in blocks from which experience orbs are collected (not scaled by tier)")
            .defineInRange("generators.engram_burner.orbRadius", 4, 1, 16);

    public static final ModConfigSpec.IntValue PROCESSING_CAPACITY = value("processing.capacity",
            "Energy buffer of the processing machines (FE) at Sparking; higher tiers multiply it", 40_000);

    public static final ModConfigSpec.ConfigValue<List<? extends String>> PROCESSING_PREFERRED_MODS = BUILDER
            .comment("Which mod's item to produce when a recipe result is a tag filled by several mods, in order")
            .defineListAllowEmpty("processing.preferredMods", List.of(Synapse.MODID, "alltheores", "mekanism"),
                    () -> "", entry -> entry instanceof String);

    private static final Map<ProcessingMachine, ModConfigSpec.IntValue> PROCESSING_ENERGY =
            new EnumMap<>(ProcessingMachine.class);
    /** Só das máquinas com receitas próprias: a de fornalha traz o tempo dela. */
    private static final Map<ProcessingMachine, ModConfigSpec.IntValue> PROCESSING_TICKS =
            new EnumMap<>(ProcessingMachine.class);

    static {
        for (ProcessingMachine machine : ProcessingMachine.values()) {
            PROCESSING_ENERGY.put(machine, value("processing." + machine.id() + ".energy",
                    "Energy of one operation (FE) at Sparking", machine.defaultEnergy()));
            if (machine.hasOwnRecipes()) {
                PROCESSING_TICKS.put(machine, value("processing." + machine.id() + ".ticks",
                        "Duration of one operation (ticks) at Sparking", machine.defaultTicks()));
            }
        }
    }

    /** Curva própria das máquinas de processamento: não usa o multiplicador do tier. */
    private record ProcessingTierValues(ModConfigSpec.IntValue speed, ModConfigSpec.IntValue energyPercent) {}

    private static final Map<SynapseTier, ProcessingTierValues> PROCESSING_TIERS = new EnumMap<>(SynapseTier.class);

    static {
        defineProcessingTier(SynapseTier.SPARKING, 1, 100);
        defineProcessingTier(SynapseTier.PULSING, 2, 150);
        defineProcessingTier(SynapseTier.SURGING, 4, 200);
        defineProcessingTier(SynapseTier.CASCADING, 8, 300);
    }

    private static void defineProcessingTier(SynapseTier tier, int speed, int energyPercent) {
        String path = "processing.tiers." + tier.getSerializedName() + ".";
        PROCESSING_TIERS.put(tier, new ProcessingTierValues(
                value(path + "speed", "How many times faster than the base duration", speed),
                value(path + "energyPercent", "Energy of each operation, as a percentage of the base", energyPercent)));
    }

    public static int processingEnergy(ProcessingMachine machine) {
        return PROCESSING_ENERGY.get(machine).get();
    }

    public static int processingTicks(ProcessingMachine machine) {
        return PROCESSING_TICKS.get(machine).get();
    }

    public static int processingSpeed(SynapseTier tier) {
        return PROCESSING_TIERS.get(tier).speed().get();
    }

    public static int processingEnergyPercent(SynapseTier tier) {
        return PROCESSING_TIERS.get(tier).energyPercent().get();
    }

    // Augments: o efeito de um slot cheio (8 unidades), em %. Ver AugmentEffects.
    public static final ModConfigSpec.IntValue SPEED_BONUS = percent("speed.speedBonus",
            "Speed: extra processing speed", 200, 10_000);
    public static final ModConfigSpec.IntValue SPEED_ENERGY = percent("speed.energyPenalty",
            "Speed: extra energy per operation", 100, 10_000);
    public static final ModConfigSpec.IntValue EFFICIENCY_SAVING = percent("efficiency.energySaving",
            "Efficiency: energy saved per operation", 80, 95);
    public static final ModConfigSpec.IntValue CAPACITY_BONUS = percent("capacity.bonus",
            "Capacity: extra energy buffer", 700, 10_000);
    public static final ModConfigSpec.IntValue REUPTAKE_CHANCE = percent("reuptake.chance",
            "Reuptake: chance of not consuming one unit of an ingredient. Reversible recipes ignore it.", 25, 90);
    public static final ModConfigSpec.IntValue HYPER_SPEED_BONUS = percent("hyperexcitation.speedBonus",
            "Hyperexcitation: extra processing speed", 400, 10_000);
    public static final ModConfigSpec.IntValue HYPER_STRESS_TICKS = BUILDER
            .comment("Hyperexcitation: ticks of work until a full slot shuts the machine down.",
                    "Fewer units take proportionally longer.")
            .defineInRange("augments.hyperexcitation.stressTicks", 600, 1, 1_000_000);
    public static final ModConfigSpec.IntValue HYPER_SHUTDOWN_TICKS = BUILDER
            .comment("Hyperexcitation: how long the shutdown lasts (ticks)")
            .defineInRange("augments.hyperexcitation.shutdownTicks", 1200, 1, 1_000_000);
    public static final ModConfigSpec.IntValue HYPER_REST_TICKS = BUILDER
            .comment("Hyperexcitation: ticks an idle machine takes to lose all of its stress")
            .defineInRange("augments.hyperexcitation.restTicks", 600, 1, 1_000_000);
    public static final ModConfigSpec.IntValue COHERENCE_SAVING = percent("coherence.energySaving",
            "Coherence: energy saved per resonance", 60, 95);
    public static final ModConfigSpec.IntValue ECHO_RADIUS_BONUS = BUILDER
            .comment("Echo Amplifier: extra listening radius of a full slot (blocks). The total never passes 16.")
            .defineInRange("augments.echo_amplifier.radiusBonus", 8, 0, 16);
    public static final ModConfigSpec.IntValue PAINLESS_MIN_YIELD = percent("painless.minYield",
            "Painless: generation kept, before the gain of each unit", 20, 100);
    public static final ModConfigSpec.IntValue PAINLESS_MAX_YIELD = percent("painless.maxYield",
            "Painless: generation kept", 60, 100);
    public static final ModConfigSpec.IntValue FRENZY_DAMAGE = percent("frenzy.damageBonus",
            "Frenzy: extra damage", 300, 10_000);
    public static final ModConfigSpec.IntValue FRENZY_ENERGY = percent("frenzy.energyBonus",
            "Frenzy: extra generation", 150, 10_000);
    public static final ModConfigSpec.IntValue MEMORY_BONUS = percent("memory_compression.energyBonus",
            "Memory Compression: extra energy per experience point", 100, 10_000);

    private static ModConfigSpec.IntValue percent(String path, String comment, int defaultValue, int max) {
        return BUILDER.comment(comment + " (% with a full slot of 8)")
                .defineInRange("augments." + path, defaultValue, 0, max);
    }

    private static ModConfigSpec.IntValue value(String path, String comment, int defaultValue) {
        return BUILDER.comment(comment).defineInRange(path, defaultValue, 1, 1_000_000);
    }

    public static int generatorCapacity(GeneratorType type) {
        return GENERATOR_CAPACITIES.get(type).get();
    }

    // Precisa ficar depois de todas as definições.
    public static final ModConfigSpec SPEC = BUILDER.build();

    private SynapseConfig() {}
}
