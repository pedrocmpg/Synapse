package dev.pedrocmpg.synapse.conduit.network;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Grafo dos nós de um tipo de conduit: posições vizinhas estão ligadas, a não ser que a face de um dos
 * lados esteja desabilitada. As redes são as componentes conexas, recalculadas na primeira consulta depois de uma mudança. Não acessa o mundo, então nunca
 * carrega chunks.
 */
public class ConduitGraph {
    private final Function<Set<BlockPos>, ConduitNetwork> networkFactory;
    /** Cada nó com as faces bloqueadas dele (um bit por {@link Direction}). */
    private final Map<BlockPos, Integer> nodes = new LinkedHashMap<>();
    private final List<ConduitNetwork> all = new ArrayList<>();
    private final Map<BlockPos, ConduitNetwork> networks = new HashMap<>();
    private boolean dirty;

    public ConduitGraph(Function<Set<BlockPos>, ConduitNetwork> networkFactory) {
        this.networkFactory = networkFactory;
    }

    /** Adiciona o nó ou atualiza as faces bloqueadas dele. */
    public void add(BlockPos pos, int blocked) {
        Integer previous = nodes.put(pos.immutable(), blocked);
        dirty |= previous == null || previous != blocked;
    }

    public void remove(BlockPos pos) {
        dirty |= nodes.remove(pos) != null;
    }

    public List<ConduitNetwork> networks() {
        if (dirty) {
            rebuild();
        }
        return List.copyOf(all);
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
        all.clear();
        Set<BlockPos> visited = new HashSet<>();
        for (BlockPos start : nodes.keySet()) {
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
                    if (nodes.containsKey(next) && isOpen(pos, direction) && isOpen(next, direction.getOpposite())
                            && visited.add(next)) {
                        queue.add(next);
                    }
                }
            }
            ConduitNetwork network = networkFactory.apply(members);
            members.forEach(member -> networks.put(member, network));
            all.add(network);
        }
        dirty = false;
    }

    private boolean isOpen(BlockPos node, Direction direction) {
        return (nodes.get(node) & 1 << direction.ordinal()) == 0;
    }
}
