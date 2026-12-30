package dev.pedrocmpg.synapse.augment;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.pedrocmpg.synapse.config.SynapseConfig;

/**
 * O estresse que o Hyperexcitation acumula.
 *
 * @param level    de 0 a 1; em 1 a máquina desliga
 * @param shutdown desligada: só volta a trabalhar quando o nível chegar a 0
 */
public record Stress(double level, boolean shutdown) {
    public static final Stress NONE = new Stress(0, false);

    public static final Codec<Stress> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0, 1).fieldOf("level").forGetter(Stress::level),
            Codec.BOOL.optionalFieldOf("shutdown", false).forGetter(Stress::shutdown)
    ).apply(instance, Stress::new));

    /** Um tick de trabalho com {@code hyperexcitation} unidades instaladas. */
    public Stress work(int hyperexcitation) {
        if (hyperexcitation == 0) {
            return rest();
        }
        double next = level + AugmentEffects.stressPerTick(hyperexcitation);
        return next >= 1 ? new Stress(1, true) : new Stress(next, false);
    }

    /** Um tick sem trabalho: desligada, a recuperação é mais lenta que numa pausa voluntária. */
    public Stress rest() {
        if (level == 0) {
            return NONE;
        }
        double next = level - 1.0 / (shutdown ? SynapseConfig.HYPER_SHUTDOWN_TICKS : SynapseConfig.HYPER_REST_TICKS)
                .get();
        return next <= 0 ? NONE : new Stress(next, shutdown);
    }
}
