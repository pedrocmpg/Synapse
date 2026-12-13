package dev.pedrocmpg.synapse.conduit;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/** Como uma face de input reparte os itens entre destinos de mesma prioridade. A ordem é usada na GUI. */
public enum Distribution implements StringRepresentable {
    /** Reparte igualmente entre os destinos que aceitam. */
    ROUND_ROBIN("round_robin"),
    /** Enche o destino mais próximo (em axons de distância) antes de passar ao seguinte. */
    NEAREST_FIRST("nearest_first");

    public static final Codec<Distribution> CODEC = StringRepresentable.fromEnum(Distribution::values);

    private final String name;

    Distribution(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
