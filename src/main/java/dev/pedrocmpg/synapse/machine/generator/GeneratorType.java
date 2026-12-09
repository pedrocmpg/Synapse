package dev.pedrocmpg.synapse.machine.generator;

import java.util.Locale;

import com.mojang.serialization.Codec;

import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.util.StringRepresentable;

/** Os geradores que têm tiers. O Simple Generator fica de fora: não tem tier. */
public enum GeneratorType implements StringRepresentable {
    SCULK_TRANSDUCER("Sculk Transducer"),
    NERVE_SIPHON("Nerve Siphon"),
    ENGRAM_BURNER("Engram Burner");

    public static final Codec<GeneratorType> CODEC = StringRepresentable.fromEnum(GeneratorType::values);

    private final String displayName;

    GeneratorType(String displayName) {
        this.displayName = displayName;
    }

    public String id() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String blockId(SynapseTier tier) {
        return tier.getSerializedName() + "_" + id();
    }

    public String displayName() {
        return displayName;
    }

    @Override
    public String getSerializedName() {
        return id();
    }
}
