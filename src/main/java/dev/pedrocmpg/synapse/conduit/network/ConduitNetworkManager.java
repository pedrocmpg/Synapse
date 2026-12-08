package dev.pedrocmpg.synapse.conduit.network;

import java.util.EnumMap;
import java.util.Map;

import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.registry.ModAttachments;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Um grafo por tipo de conduit, para uma dimensão. Fica preso ao próprio {@link ServerLevel} como
 * attachment não serializado, então some junto com ele e não vaza entre mundos.
 */
public class ConduitNetworkManager {
    private final Map<ConduitKind, ConduitGraph> graphs = new EnumMap<>(ConduitKind.class);

    public ConduitNetworkManager(ServerLevel level) {
        for (ConduitKind kind : ConduitKind.values()) {
            graphs.put(kind, new ConduitGraph(members -> kind.createNetwork(level, members)));
        }
    }

    public static ConduitNetworkManager get(ServerLevel level) {
        return level.getData(ModAttachments.CONDUIT_NETWORKS);
    }

    public void add(ConduitKind kind, BlockPos pos) {
        graphs.get(kind).add(pos);
    }

    public void remove(ConduitKind kind, BlockPos pos) {
        graphs.get(kind).remove(pos);
    }

    /**
     * A capability de um vizinho do bundle em {@code pos} mudou (bloco colocado ou quebrado, chunk
     * carregado ou descarregado). Chamado pelos listeners das capabilities, que não podem acessar o mundo.
     */
    public void neighbourChanged(ConduitKind kind, BlockPos pos) {
        ConduitNetwork network = graphs.get(kind).cachedNetworkAt(pos);
        if (network != null) {
            network.neighboursChanged();
        }
    }

    public ConduitNetwork networkAt(ConduitKind kind, BlockPos pos) {
        return graphs.get(kind).networkAt(pos);
    }
}
