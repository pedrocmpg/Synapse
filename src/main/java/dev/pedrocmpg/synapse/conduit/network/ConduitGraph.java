package dev.pedrocmpg.synapse.conduit.network;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Grafo dos nós de um tipo de conduit: posições vizinhas estão ligadas, a não ser que a face de um dos
 * lados esteja desabilitada ou os tiers sejam diferentes. As redes são as componentes conexas.
 *
 * <p>O recálculo é local: uma mudança só marca como obsoletas a rede do nó e as redes vizinhas com as quais ele
 * pode se ligar. Na primeira consulta depois da mudança, só os nós dessas redes são percorridos de novo; as
 * demais redes continuam sendo o mesmo objeto, com tudo que guardaram. Não acessa o mundo, então nunca
 * carrega chunks.
 */
public class ConduitGraph {
    private final Function<Set<BlockPos>, ConduitNetwork> networkFactory;
    private final Map<BlockPos, Node> nodes = new LinkedHashMap<>();
    private final Map<BlockPos, ConduitNetwork> networks = new HashMap<>();
    private final Set<ConduitNetwork> all = new LinkedHashSet<>();
    /** Redes que precisam ser refeitas. Ainda estão em {@link #networks} até a próxima consulta. */
    private final Set<ConduitNetwork> stale = new HashSet<>();
    /** Nós novos ou alterados, que ainda não entraram numa rede refeita. */
    private final Set<BlockPos> changed = new LinkedHashSet<>();
    private List<ConduitNetwork> snapshot = List.of();

    public ConduitGraph(Function<Set<BlockPos>, ConduitNetwork> networkFactory) {
        this.networkFactory = networkFactory;
    }

    /** Adiciona o nó ou atualiza as faces bloqueadas e o tier dele. */
    public void add(BlockPos pos, int blocked, SynapseTier tier) {
        BlockPos key = pos.immutable();
        Node node = new Node(blocked, tier);
        if (node.equals(nodes.put(key, node))) {
            return;
        }
        changed.add(key);
        markStale(networks.get(key));
        // As redes vizinhas só são afetadas se, com o nó novo, as duas passam a se ligar.
        for (Direction direction : Direction.values()) {
            BlockPos next = key.relative(direction);
            if (linked(key, direction)) {
                markStale(networks.get(next));
            }
        }
    }

    public void remove(BlockPos pos) {
        if (nodes.remove(pos) == null) {
            return;
        }
        changed.remove(pos);
        // A rede dele é refeita: pode ter se dividido. Os vizinhos estão na mesma rede, ou em outra que não mudou.
        markStale(networks.remove(pos));
    }

    /** Todas as redes, já atualizadas. */
    public List<ConduitNetwork> networks() {
        refresh();
        return snapshot;
    }

    /** A rede que contém {@code pos}, ou {@code null} se não houver nó ali. */
    public ConduitNetwork networkAt(BlockPos pos) {
        refresh();
        return networks.get(pos);
    }

    /** Como {@link #networkAt}, mas sem recalcular: uma rede desatualizada ainda vai ser substituída. */
    ConduitNetwork cachedNetworkAt(BlockPos pos) {
        return networks.get(pos);
    }

    private void markStale(ConduitNetwork network) {
        if (network != null) {
            stale.add(network);
        }
    }

    private void refresh() {
        if (stale.isEmpty() && changed.isEmpty()) {
            return;
        }
        Deque<BlockPos> seeds = new ArrayDeque<>(changed);
        changed.clear();
        // Desmonta as redes obsoletas. Uma rede alcançada pela busca sem estar marcada entra aqui também.
        List<ConduitNetwork> pending = new ArrayList<>(stale);
        stale.clear();
        dissolve(pending, seeds);
        Set<BlockPos> visited = new HashSet<>();
        while (!seeds.isEmpty()) {
            BlockPos start = seeds.removeFirst();
            if (!nodes.containsKey(start) || !visited.add(start)) {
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
                    if (!linked(pos, direction) || !visited.add(next)) {
                        continue;
                    }
                    // Uma rede intacta que a busca alcançou também vira parte desta.
                    ConduitNetwork reached = networks.get(next);
                    if (reached != null) {
                        List<ConduitNetwork> extra = new ArrayList<>(List.of(reached));
                        dissolve(extra, seeds);
                    }
                    queue.add(next);
                }
            }
            ConduitNetwork network = networkFactory.apply(members);
            members.forEach(member -> networks.put(member, network));
            all.add(network);
        }
        snapshot = List.copyOf(all);
    }

    /** Tira as redes do grafo e põe os nós que ainda existem na fila para serem percorridos de novo. */
    private void dissolve(Collection<ConduitNetwork> dissolved, Collection<BlockPos> queue) {
        for (ConduitNetwork network : dissolved) {
            if (!all.remove(network)) {
                continue;
            }
            for (BlockPos member : network.members()) {
                if (networks.get(member) == network) {
                    networks.remove(member);
                }
                if (nodes.containsKey(member)) {
                    queue.add(member);
                }
            }
        }
    }

    /** Se há nós dos dois lados, do mesmo tier, e nenhuma das duas faces está desabilitada. */
    private boolean linked(BlockPos pos, Direction direction) {
        Node from = nodes.get(pos);
        Node to = nodes.get(pos.relative(direction));
        return from != null && to != null && from.tier() == to.tier() && from.isOpen(direction)
                && to.isOpen(direction.getOpposite());
    }

    /** @param blocked um bit por {@link Direction} desabilitada */
    private record Node(int blocked, SynapseTier tier) {
        boolean isOpen(Direction direction) {
            return (blocked & 1 << direction.ordinal()) == 0;
        }
    }
}
