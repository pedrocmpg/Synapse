package dev.pedrocmpg.synapse.augment;

import dev.pedrocmpg.synapse.config.SynapseConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Quanto vale cada augment, pela quantidade instalada. Os máximos ficam na config; com zero unidades todo
 * efeito é neutro.
 */
public final class AugmentEffects {
    /** Cada unidade rende 80% da anterior. */
    private static final double DECAY = 0.8;
    /** O alcance em que o vanilla avisa quem escuta vibrações. */
    private static final int MAX_VIBRATION_RADIUS = 16;

    private AugmentEffects() {}

    /** A fração do efeito máximo, de 0 (nenhuma unidade) a 1 ({@link Augment#MAX_COUNT}). */
    public static double strength(int count) {
        return (1 - Math.pow(DECAY, Math.min(count, Augment.MAX_COUNT))) / (1 - Math.pow(DECAY, Augment.MAX_COUNT));
    }

    private static double share(ModConfigSpec.IntValue maxPercent, int count) {
        return maxPercent.get() / 100.0 * strength(count);
    }

    public static double speed(int count) {
        return 1 + share(SynapseConfig.SPEED_BONUS, count);
    }

    public static double speedEnergy(int count) {
        return 1 + share(SynapseConfig.SPEED_ENERGY, count);
    }

    public static double efficiencyEnergy(int count) {
        return 1 - share(SynapseConfig.EFFICIENCY_SAVING, count);
    }

    public static double capacity(int count) {
        return 1 + share(SynapseConfig.CAPACITY_BONUS, count);
    }

    public static double reuptakeChance(int count) {
        return share(SynapseConfig.REUPTAKE_CHANCE, count);
    }

    public static double hyperSpeed(int count) {
        return 1 + share(SynapseConfig.HYPER_SPEED_BONUS, count);
    }

    /** Fração do limite de estresse acumulada por tick de trabalho. */
    public static double stressPerTick(int count) {
        return strength(count) / SynapseConfig.HYPER_STRESS_TICKS.get();
    }

    public static double coherenceEnergy(int count) {
        return 1 - share(SynapseConfig.COHERENCE_SAVING, count);
    }

    public static int echoRadius(int base, int count) {
        int bonus = (int) Math.round(SynapseConfig.ECHO_RADIUS_BONUS.get() * strength(count));
        return Math.max(base, Math.min(MAX_VIBRATION_RADIUS, base + bonus));
    }

    /** Quanto o Nerve Siphon gera sem ferir; mais unidades reduzem a perda. */
    public static double painlessYield(int count) {
        if (count == 0) {
            return 1;
        }
        double min = SynapseConfig.PAINLESS_MIN_YIELD.get() / 100.0;
        double max = SynapseConfig.PAINLESS_MAX_YIELD.get() / 100.0;
        return min + (max - min) * strength(count);
    }

    public static double frenzyDamage(int count) {
        return 1 + share(SynapseConfig.FRENZY_DAMAGE, count);
    }

    public static double frenzyYield(int count) {
        return 1 + share(SynapseConfig.FRENZY_ENERGY, count);
    }

    public static double memoryYield(int count) {
        return 1 + share(SynapseConfig.MEMORY_BONUS, count);
    }
}
