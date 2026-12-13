package dev.pedrocmpg.synapse.conduit;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/** Quando uma face de input trabalha, conforme o sinal de redstone no bundle. A ordem é usada na GUI. */
public enum RedstoneMode implements StringRepresentable {
    ALWAYS("always"),
    /** Só com sinal. */
    ON("on"),
    /** Só sem sinal. */
    OFF("off"),
    NEVER("never");

    public static final Codec<RedstoneMode> CODEC = StringRepresentable.fromEnum(RedstoneMode::values);

    private final String name;

    RedstoneMode(String name) {
        this.name = name;
    }

    public boolean allows(boolean powered) {
        return switch (this) {
            case ALWAYS -> true;
            case ON -> powered;
            case OFF -> !powered;
            case NEVER -> false;
        };
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
