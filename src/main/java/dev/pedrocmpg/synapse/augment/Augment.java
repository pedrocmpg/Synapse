package dev.pedrocmpg.synapse.augment;

import java.util.List;
import java.util.Locale;

import dev.pedrocmpg.synapse.config.SynapseConfig;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringRepresentable;

/**
 * Os augments: itens que mudam o comportamento de uma máquina. Cada tipo ocupa um slot só, com até
 * {@link #MAX_COUNT} unidades de retorno decrescente. As contas ficam em {@link AugmentEffects}, os valores na
 * config e onde cada um funciona em {@link dev.pedrocmpg.synapse.machine.base.MachineBlock#supportedAugments}.
 */
public enum Augment implements StringRepresentable {
    SPEED("Speed", 0x4FC3F7, "Faster operations that cost more energy"),
    EFFICIENCY("Efficiency", 0x81C784, "Less energy per operation"),
    CAPACITY("Capacity", 0xE57373, "Larger energy buffer"),
    REUPTAKE("Reuptake", 0xBA68C8, "May not consume one unit of an ingredient"),
    HYPEREXCITATION("Hyperexcitation", 0xFF8A65, "Much faster, but builds up stress until the machine shuts down"),
    COHERENCE("Coherence", 0x4DD0E1, "Resonance takes less energy"),
    ECHO_AMPLIFIER("Echo Amplifier", 0x4DB6AC, "Hears vibrations from farther away"),
    PAINLESS("Painless", 0xF8BBD0, "Does not hurt mobs, but generates less"),
    FRENZY("Frenzy", 0xD32F2F, "More damage and more energy"),
    MEMORY_COMPRESSION("Memory Compression", 0xAED581, "More energy per experience point");

    /** Unidades por slot. */
    public static final int MAX_COUNT = 8;
    /** O maior número de slots de uma máquina. */
    public static final int MAX_SLOTS = 4;

    private static final String EFFECT_KEY = "augment.synapse.effect.";

    private final String displayName;
    private final int color;
    private final String description;

    Augment(String displayName, int color, String description) {
        this.displayName = displayName;
        this.color = color;
        this.description = description;
    }

    public String displayName() {
        return displayName;
    }

    public String description() {
        return description;
    }

    public String descriptionKey() {
        return "augment.synapse." + getSerializedName() + ".description";
    }

    /** Cor opaca do brilho do item. */
    public int argb() {
        return 0xFF000000 | color;
    }

    /** Se os dois não podem estar na mesma máquina. */
    public boolean conflictsWith(Augment other) {
        return this == PAINLESS && other == FRENZY || this == FRENZY && other == PAINLESS;
    }

    /** O efeito atual de {@code count} unidades, em uma ou duas linhas curtas. */
    public List<Component> effect(int count) {
        return switch (this) {
            case SPEED -> List.of(line("speed", times(AugmentEffects.speed(count))),
                    line("operation_energy", times(AugmentEffects.speedEnergy(count))));
            case EFFICIENCY -> List.of(line("operation_energy", times(AugmentEffects.efficiencyEnergy(count))));
            case CAPACITY -> List.of(line("capacity", times(AugmentEffects.capacity(count))));
            case REUPTAKE -> List.of(line("reuptake", percent(AugmentEffects.reuptakeChance(count))));
            case HYPEREXCITATION -> List.of(line("speed", times(AugmentEffects.hyperSpeed(count))),
                    line("stress_time", Math.round(1 / (AugmentEffects.stressPerTick(count) * 20))));
            case COHERENCE -> List.of(line("resonance_energy", times(AugmentEffects.coherenceEnergy(count))));
            case ECHO_AMPLIFIER -> List.of(line("radius",
                    AugmentEffects.echoRadius(SynapseConfig.SCULK_RADIUS.get(), count)));
            case PAINLESS -> List.of(line("no_damage"),
                    line("generation", times(AugmentEffects.painlessYield(count))));
            case FRENZY -> List.of(line("damage", times(AugmentEffects.frenzyDamage(count))),
                    line("generation", times(AugmentEffects.frenzyYield(count))));
            case MEMORY_COMPRESSION -> List.of(line("xp_energy", times(AugmentEffects.memoryYield(count))));
        };
    }

    private static Component line(String key, Object... values) {
        return Component.translatable(EFFECT_KEY + key, values);
    }

    private static String times(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String percent(double value) {
        return String.format(Locale.ROOT, "%.0f", value * 100);
    }

    @Override
    public String getSerializedName() {
        return name().toLowerCase(Locale.ROOT);
    }
}
