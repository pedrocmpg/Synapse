package dev.pedrocmpg.synapse.machine.side;

import java.util.EnumMap;
import java.util.Map;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.pedrocmpg.synapse.conduit.RedstoneMode;

/**
 * Configuração de uma máquina: as faces fora do padrão e o controle por redstone. Fica no block entity e,
 * quando o bloco é retirado com a wrench ou silk touch, num data component do item.
 */
public record MachineConfig(Map<RelativeSide, MachineFace> faces, RedstoneMode redstone) {
    public static final MachineConfig DEFAULT = new MachineConfig(Map.of(), RedstoneMode.ALWAYS);

    public static final Codec<MachineConfig> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.unboundedMap(RelativeSide.CODEC, MachineFace.CODEC).optionalFieldOf("faces", Map.of())
                    .forGetter(MachineConfig::faces),
            RedstoneMode.CODEC.optionalFieldOf("redstone", RedstoneMode.ALWAYS).forGetter(MachineConfig::redstone))
            .apply(instance, MachineConfig::new));

    public MachineConfig {
        faces = Map.copyOf(faces);
    }

    public MachineFace face(RelativeSide side) {
        return faces.getOrDefault(side, MachineFace.DEFAULT);
    }

    public MachineConfig with(RelativeSide side, MachineFace face) {
        Map<RelativeSide, MachineFace> changed = new EnumMap<>(RelativeSide.class);
        changed.putAll(faces);
        if (face.equals(MachineFace.DEFAULT)) {
            changed.remove(side);
        } else {
            changed.put(side, face);
        }
        return new MachineConfig(changed, redstone);
    }

    public MachineConfig withRedstone(RedstoneMode mode) {
        return new MachineConfig(faces, mode);
    }
}
