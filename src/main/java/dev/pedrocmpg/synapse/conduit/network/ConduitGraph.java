package dev.pedrocmpg.synapse.conduit.network;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Grafo dos nós de um tipo de conduit: posições vizinhas estão ligadas. As redes são as componentes
 * conexas, recalculadas na primeira consulta depois de uma mudança. Não acessa o mundo, então nunca
 * carrega chunks.
 */
public class ConduitGraph {
    private final Function<Set<BlockPos>, ConduitNetwork> networkFactory;
    private final Set<BlockPos> nodes = new LinkedHashSet<>();
    private final Map<BlockPos, ConduitNetwork> networks = new HashMap<>();
    private boolean dirty;

    public ConduitGraph(Function<Set<BlockPos>, ConduitNetwork> networkFactory) {
        this.networkFactory = networkFactory;
    }

    public void add(BlockPos pos) {
        dirty |= nodes.add(pos.immutable());
    }

    public void remove(BlockPos pos) {
        dirty |= nodes.remove(pos);
    }

    /** A rede que contém {@code pos}, ou {@code null} se não houver nó ali. */
    public ConduitNetwork networkAt(BlockPos pos) {
        if (dirty) {
            rebuild();
        }
        return networks.get(pos);
    }

    /** Como {@link #networkAt}, mas sem recalcular: uma rede desatualizada ainda vai ser substituída. */
    ConduitNetwork cachedNetworkAt(BlockPos pos) {
        return networks.get(pos);
    }

    private void rebuild() {
        networks.clear();
        Set<BlockPos> visited = new HashSet<>();
        for (BlockPos start : nodes) {
            if (!visited.add(start)) {
                continue;
            }
            Set<BlockPos> members = new LinkedHashSet<>();
            Deque<BlockPos> queue = new ArrayDeque<>();
            queue.add(start);
            while (!queue.isEmpty()) {
                BlockPos pos = queue.removeFirst();
                members.add(pos);
                for (Direction direction : Direction.values()) {
                    BlockPos next = pos.relative(direction);
                    if (nodes.contains(next) && visited.add(next)) {
                        queue.add(next);
                    }
                }
            }
            ConduitNetwork network = networkFactory.apply(members);
            members.forEach(member -> networks.put(member, network));
        }
        dirty = false;
    }
}
