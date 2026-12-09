package dev.pedrocmpg.synapse.tier;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.mojang.serialization.Codec;

import net.minecraft.util.StringRepresentable;

/**
 * Fonte única dos tiers do mod. Máquinas, geradores, conduits e pilares puxam cor e multiplicadores daqui.
 * Os valores base ficam em cada conteúdo (config); o tier só os multiplica.
 */
public enum SynapseTier implements StringRepresentable {
    SPARKING(0xFFD54F, 1),
    PULSING(0xEC407A, 4),
    SURGING(0xFF7043, 16),
    CASCADING(0x26C6DA, 64),
    /** Reservado: ainda sem conteúdo. */
    TEMPEST(0x5C6BC0, 256),
    /** Criativo, sem receita. O multiplicador máximo satura qualquer valor base, ou seja, é ilimitado. */
    EPIPHANIC(0xFFFFFF, Integer.MAX_VALUE);

    public static final Codec<SynapseTier> CODEC = StringRepresentable.fromEnum(SynapseTier::values);

    /** Os tiers com receita e minério, em ordem de progressão. */
    public static final List<SynapseTier> CRAFTABLE = List.of(SPARKING, PULSING, SURGING, CASCADING);
    /** Os tiers que têm blocos e itens: os com receita e o criativo. */
    public static final List<SynapseTier> WITH_CONTENT = List.of(SPARKING, PULSING, SURGING, CASCADING, EPIPHANIC);

    private final int color;
    private final int multiplier;

    SynapseTier(int color, int multiplier) {
        this.color = color;
        this.multiplier = multiplier;
    }

    /** O tier com receita logo abaixo deste, se houver. */
    public Optional<SynapseTier> previous() {
        int index = CRAFTABLE.indexOf(this);
        return index > 0 ? Optional.of(CRAFTABLE.get(index - 1)) : Optional.empty();
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "tier.synapse." + getSerializedName();
    }

    /** Cor do tier em 0xRRGGBB. */
    public int color() {
        return color;
    }

    /** A cor opaca em 0xAARRGGBB, para modelos e GUI. */
    public int argb() {
        return 0xFF000000 | color;
    }

    /** Aplica o multiplicador de capacidade, saturando em {@link Integer#MAX_VALUE}. */
    public int scaleCapacity(int base) {
        return scale(base);
    }

    /** Aplica o multiplicador de velocidade (taxa de transferência ou de processamento). */
    public int scaleSpeed(int base) {
        return scale(base);
    }

    // Capacidade e velocidade usam o mesmo multiplicador por enquanto.
    private int scale(int base) {
        return (int) Math.min(Integer.MAX_VALUE, (long) base * multiplier);
    }
}
