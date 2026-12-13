package dev.pedrocmpg.synapse.machine.side;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.pedrocmpg.synapse.conduit.FaceMode;

/**
 * Uma face de máquina. Modo vazio é o padrão da máquina.
 *
 * @param autoEject a máquina empurra sozinha os resultados para o vizinho desta face
 */
public record MachineFace(Optional<FaceMode> items, Optional<FaceMode> energy, boolean autoEject) {
    public static final MachineFace DEFAULT = new MachineFace(Optional.empty(), Optional.empty(), false);

    public static final Codec<MachineFace> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            FaceMode.CODEC.optionalFieldOf("items").forGetter(MachineFace::items),
            FaceMode.CODEC.optionalFieldOf("energy").forGetter(MachineFace::energy),
            Codec.BOOL.optionalFieldOf("auto_eject", false).forGetter(MachineFace::autoEject))
            .apply(instance, MachineFace::new));

    public Optional<FaceMode> mode(MachineResource resource) {
        return resource == MachineResource.ITEMS ? items : energy;
    }

    public MachineFace withMode(MachineResource resource, Optional<FaceMode> mode) {
        return resource == MachineResource.ITEMS ? new MachineFace(mode, energy, autoEject)
                : new MachineFace(items, mode, autoEject);
    }

    public MachineFace withAutoEject(boolean eject) {
        return new MachineFace(items, energy, eject);
    }
}
