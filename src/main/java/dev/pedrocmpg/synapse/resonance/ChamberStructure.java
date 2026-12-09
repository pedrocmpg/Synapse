package dev.pedrocmpg.synapse.resonance;

import java.util.ArrayList;
import java.util.List;

import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * A forma da Resonance Chamber e o resultado de uma leitura dela: quatro colunas de três pilares, a dois
 * blocos do Core nas direções cardeais, com a base no nível dele. O tier da câmara é o menor entre os pilares.
 */
public record ChamberStructure(List<Column> columns) {
    public static final int DISTANCE = 2;
    public static final int HEIGHT = 3;
    /** A ordem das colunas, também usada na GUI. */
    public static final List<Direction> SIDES =
            List.of(Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST);

    /** Quantos pilares a coluna tem e o menor tier entre eles ({@code null} se não houver nenhum). */
    public record Column(int pylons, @Nullable SynapseTier lowest) {
        public int missing() {
            return HEIGHT - pylons;
        }
    }

    public static final ChamberStructure EMPTY = new ChamberStructure(
            SIDES.stream().map(side -> new Column(0, null)).toList());

    public static List<BlockPos> column(BlockPos core, Direction side) {
        List<BlockPos> positions = new ArrayList<>(HEIGHT);
        BlockPos base = core.relative(side, DISTANCE);
        for (int height = 0; height < HEIGHT; height++) {
            positions.add(base.above(height));
        }
        return positions;
    }

    /** Onde poderia estar o Core de uma câmara que usa o pilar em {@code pylon}. */
    public static List<BlockPos> possibleCores(BlockPos pylon) {
        List<BlockPos> cores = new ArrayList<>(SIDES.size() * HEIGHT);
        for (Direction side : SIDES) {
            for (int height = 0; height < HEIGHT; height++) {
                cores.add(pylon.relative(side, -DISTANCE).below(height));
            }
        }
        return cores;
    }

    public static ChamberStructure scan(Level level, BlockPos core) {
        return new ChamberStructure(SIDES.stream().map(side -> {
            int pylons = 0;
            SynapseTier lowest = null;
            for (BlockPos pos : column(core, side)) {
                if (level.getBlockState(pos).getBlock() instanceof ResonancePylonBlock pylon) {
                    pylons++;
                    if (lowest == null || pylon.tier().compareTo(lowest) < 0) {
                        lowest = pylon.tier();
                    }
                }
            }
            return new Column(pylons, lowest);
        }).toList());
    }

    public boolean complete() {
        return columns.stream().allMatch(column -> column.missing() == 0);
    }

    /** O tier efetivo, ou {@code null} se a estrutura estiver incompleta. */
    @Nullable
    public SynapseTier tier() {
        return complete()
                ? columns.stream().map(Column::lowest).min(SynapseTier::compareTo).orElseThrow()
                : null;
    }

    /** As colunas que seguram o tier efetivo abaixo das outras; vazio se todas empatam. */
    public List<Direction> limitingSides() {
        SynapseTier tier = tier();
        if (tier == null || columns.stream().allMatch(column -> column.lowest() == tier)) {
            return List.of();
        }
        return SIDES.stream().filter(side -> columns.get(SIDES.indexOf(side)).lowest() == tier).toList();
    }
}
