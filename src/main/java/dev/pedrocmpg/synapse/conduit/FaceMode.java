package dev.pedrocmpg.synapse.conduit;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/** O que uma face de conduit faz. A ordem é usada na GUI. */
public enum FaceMode implements StringRepresentable {
    /** Puxa do vizinho e aceita o que ele empurrar. */
    INPUT("input"),
    /** Só entrega ao vizinho. */
    OUTPUT("output"),
    /** As duas coisas; o que entra por aqui não sai por outra face neste mesmo modo. */
    BOTH("both"),
    /** Sem conexão. */
    DISABLED("disabled");

    public static final Codec<FaceMode> CODEC = StringRepresentable.fromEnum(FaceMode::values);

    private final String name;

    FaceMode(String name) {
        this.name = name;
    }

    /** Puxa do vizinho e aceita o que ele empurrar. */
    public boolean pulls() {
        return this == INPUT || this == BOTH;
    }

    /** Entrega ao vizinho. */
    public boolean delivers() {
        return this == OUTPUT || this == BOTH;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
