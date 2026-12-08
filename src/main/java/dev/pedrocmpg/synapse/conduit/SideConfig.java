package dev.pedrocmpg.synapse.conduit;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.serialization.Codec;

import net.minecraft.core.Direction;

/**
 * Configuração das 6 faces de um conduit (direções do mundo). Só guarda as faces fora do padrão. Fica no
 * bundle e, quando o conduit é retirado com a wrench ou silk touch, num data component do item.
 */
public record SideConfig(Map<Direction, FaceConfig> faces) {
    public static final SideConfig DEFAULT = new SideConfig(Map.of());

    public static final Codec<SideConfig> CODEC =
            Codec.unboundedMap(Direction.CODEC, FaceConfig.CODEC).xmap(SideConfig::new, SideConfig::faces);

    public SideConfig {
        faces = Map.copyOf(faces);
    }

    public FaceConfig face(Direction side) {
        return faces.getOrDefault(side, FaceConfig.DEFAULT);
    }

    public SideConfig with(Direction side, FaceConfig config) {
        Map<Direction, FaceConfig> changed = new EnumMap<>(Direction.class);
        changed.putAll(faces);
        if (config.equals(FaceConfig.DEFAULT)) {
            changed.remove(side);
        } else {
            changed.put(side, config);
        }
        return new SideConfig(changed);
    }

    public boolean isDefault() {
        return faces.isEmpty();
    }

    /** Um bit por {@link Direction} desabilitada, na ordem do ordinal. */
    public int disabledMask() {
        int mask = 0;
        for (Direction side : Direction.values()) {
            if (face(side).disabled()) {
                mask |= 1 << side.ordinal();
            }
        }
        return mask;
    }
}
