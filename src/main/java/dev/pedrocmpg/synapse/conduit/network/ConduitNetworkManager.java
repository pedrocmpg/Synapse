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

    public ConduitNetwork networkAt(ConduitKind kind, BlockPos pos) {
        return graphs.get(kind).networkAt(pos);
    }
}
