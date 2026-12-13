package dev.pedrocmpg.synapse.conduit;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.item.DyeColor;

/**
 * Configuração de uma face.
 *
 * @param mode         vazio é o automático: segue o tipo do vizinho
 * @param channel      faces só trocam entre si no mesmo canal
 * @param priority     só no conduit de itens: destinos de prioridade maior recebem primeiro
 * @param distribution só no conduit de itens: como uma face de input reparte entre destinos de mesma prioridade
 * @param redstone     só no conduit de itens: quando uma face de input trabalha
 */
public record FaceConfig(Optional<FaceMode> mode, DyeColor channel, int priority, Distribution distribution,
        RedstoneMode redstone) {
    public static final int MAX_PRIORITY = 999;
    public static final FaceConfig DEFAULT = new FaceConfig(Optional.empty(), DyeColor.WHITE);

    public static final Codec<FaceConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FaceMode.CODEC.optionalFieldOf("mode").forGetter(FaceConfig::mode),
            DyeColor.CODEC.optionalFieldOf("channel", DyeColor.WHITE).forGetter(FaceConfig::channel),
            Codec.intRange(-MAX_PRIORITY, MAX_PRIORITY).optionalFieldOf("priority", 0).forGetter(FaceConfig::priority),
            Distribution.CODEC.optionalFieldOf("distribution", Distribution.ROUND_ROBIN)
                    .forGetter(FaceConfig::distribution),
            RedstoneMode.CODEC.optionalFieldOf("redstone", RedstoneMode.ALWAYS).forGetter(FaceConfig::redstone))
            .apply(instance, FaceConfig::new));

    public FaceConfig(Optional<FaceMode> mode, DyeColor channel) {
        this(mode, channel, 0, Distribution.ROUND_ROBIN, RedstoneMode.ALWAYS);
    }

    public boolean disabled() {
        return mode.orElse(null) == FaceMode.DISABLED;
    }

    public FaceConfig withMode(Optional<FaceMode> newMode) {
        return new FaceConfig(newMode, channel, priority, distribution, redstone);
    }

    public FaceConfig withChannel(DyeColor newChannel) {
        return new FaceConfig(mode, newChannel, priority, distribution, redstone);
    }

    public FaceConfig withPriority(int newPriority) {
        return new FaceConfig(mode, channel, Math.max(-MAX_PRIORITY, Math.min(MAX_PRIORITY, newPriority)),
                distribution, redstone);
    }

    public FaceConfig withDistribution(Distribution newDistribution) {
        return new FaceConfig(mode, channel, priority, newDistribution, redstone);
    }

    public FaceConfig withRedstone(RedstoneMode newRedstone) {
        return new FaceConfig(mode, channel, priority, distribution, newRedstone);
    }
}
