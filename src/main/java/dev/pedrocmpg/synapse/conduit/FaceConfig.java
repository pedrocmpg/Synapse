package dev.pedrocmpg.synapse.conduit;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.world.item.DyeColor;

/**
 * Configuração de uma face.
 *
 * @param mode    vazio é o automático: segue o tipo do vizinho
 * @param channel faces só trocam entre si no mesmo canal
 */
public record FaceConfig(Optional<FaceMode> mode, DyeColor channel) {
    public static final FaceConfig DEFAULT = new FaceConfig(Optional.empty(), DyeColor.WHITE);

    public static final Codec<FaceConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FaceMode.CODEC.optionalFieldOf("mode").forGetter(FaceConfig::mode),
            DyeColor.CODEC.optionalFieldOf("channel", DyeColor.WHITE).forGetter(FaceConfig::channel))
            .apply(instance, FaceConfig::new));

    public boolean disabled() {
        return mode.orElse(null) == FaceMode.DISABLED;
    }

    public FaceConfig withMode(Optional<FaceMode> newMode) {
        return new FaceConfig(newMode, channel);
    }

    public FaceConfig withChannel(DyeColor newChannel) {
        return new FaceConfig(mode, newChannel);
    }
}
