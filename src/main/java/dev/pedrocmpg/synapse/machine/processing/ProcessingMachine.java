package dev.pedrocmpg.synapse.machine.processing;

import java.util.Locale;
import java.util.stream.Stream;

import com.mojang.serialization.Codec;

import dev.pedrocmpg.synapse.registry.ModRecipes;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

/**
 * As máquinas de processamento. Todas usam o mesmo bloco, block entity, menu e tela: aqui fica só o que muda
 * de uma para outra. Os valores padrão são os da config, por operação e no tier Sparking.
 */
public enum ProcessingMachine implements StringRepresentable {
    MITOSIS_CHAMBER("Mitosis Chamber", 1, 4_000, 200),
    LYSIS_MILL("Lysis Mill", 1, 2_000, 100),
    /** Sem receitas próprias: usa as de fornalha. */
    CATALYST_FURNACE("Catalyst Furnace", 1, 4_000, 200),
    SYNTHESIS_MATRIX("Synthesis Matrix", 3, 12_000, 300);

    public static final Codec<ProcessingMachine> CODEC = StringRepresentable.fromEnum(ProcessingMachine::values);
    /** O maior número de slots paralelos (o do Epiphanic). */
    public static final int MAX_LANES = 9;

    private final String displayName;
    private final int inputs;
    private final int defaultEnergy;
    private final int defaultTicks;

    ProcessingMachine(String displayName, int inputs, int defaultEnergy, int defaultTicks) {
        this.displayName = displayName;
        this.inputs = inputs;
        this.defaultEnergy = defaultEnergy;
        this.defaultTicks = defaultTicks;
    }

    /** Quantas operações a máquina faz ao mesmo tempo. Fixo por tier: define o tamanho do inventário. */
    public static int lanes(SynapseTier tier) {
        return switch (tier) {
            case SPARKING -> 1;
            case PULSING -> 3;
            case SURGING -> 5;
            case CASCADING -> 7;
            case EPIPHANIC -> MAX_LANES;
            case TEMPEST -> throw new IllegalArgumentException("Tempest has no machines");
        };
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

    /** Slots de entrada de cada operação paralela. */
    public int inputs() {
        return inputs;
    }

    /** Slots de uma operação paralela: as entradas e a saída, nessa ordem. */
    public int slotsPerLane() {
        return inputs + 1;
    }

    public int slotCount(SynapseTier tier) {
        return lanes(tier) * slotsPerLane();
    }

    public boolean isOutput(int slot) {
        return slot % slotsPerLane() == inputs;
    }

    public int defaultEnergy() {
        return defaultEnergy;
    }

    public int defaultTicks() {
        return defaultTicks;
    }

    public boolean hasOwnRecipes() {
        return this != CATALYST_FURNACE;
    }

    /** Tudo o que a máquina sabe fazer, conforme as receitas carregadas. */
    public Stream<Operation> operations(Level level) {
        if (hasOwnRecipes()) {
            return level.getRecipeManager().getAllRecipesFor(ModRecipes.PROCESSING.get(this).get()).stream()
                    .map(Operation::of);
        }
        return level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING).stream()
                .map(holder -> Operation.smelting(holder, level.registryAccess()));
    }

    @Override
    public String getSerializedName() {
        return id();
    }
}
