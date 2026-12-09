package dev.pedrocmpg.synapse.conduit.network;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.registry.ModAttachments;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Um grafo por tipo de conduit, para uma dimensão. Fica preso ao próprio {@link ServerLevel} como
 * attachment não serializado, então some junto com ele e não vaza entre mundos.
 */
@EventBusSubscriber(modid = Synapse.MODID)
public class ConduitNetworkManager {
    private final Map<ConduitKind, ConduitGraph> graphs = new EnumMap<>(ConduitKind.class);
    /** Bundles que precisam recalcular as faces com braço no fim do tick. */
    private final Set<BlockPos> pendingRefresh = new LinkedHashSet<>();

    public ConduitNetworkManager(ServerLevel level) {
        for (ConduitKind kind : ConduitKind.values()) {
            graphs.put(kind, new ConduitGraph(members -> kind.createNetwork(level, members)));
        }
    }

    public static ConduitNetworkManager get(ServerLevel level) {
        return level.getData(ModAttachments.CONDUIT_NETWORKS);
    }

    /** Adiciona o nó ou atualiza as faces bloqueadas e o tier dele. */
    public void add(ConduitKind kind, BlockPos pos, int blocked, SynapseTier tier) {
        graphs.get(kind).add(pos, blocked, tier);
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
        queueRefresh(pos);
    }

    public void queueRefresh(BlockPos pos) {
        pendingRefresh.add(pos.immutable());
    }

    // No fim do tick: os listeners e o carregamento de chunk não podem consultar os vizinhos na hora.
    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.hasData(ModAttachments.CONDUIT_NETWORKS)) {
            ConduitNetworkManager manager = get(level);
            manager.refreshPending(level);
            manager.graphs.values().forEach(graph -> graph.networks().forEach(ConduitNetwork::tick));
        }
    }

    private void refreshPending(ServerLevel level) {
        if (pendingRefresh.isEmpty()) {
            return;
        }
        List<BlockPos> positions = List.copyOf(pendingRefresh);
        pendingRefresh.clear();
        for (BlockPos pos : positions) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle) {
                bundle.refreshConnections(level);
            }
        }
    }

    public ConduitNetwork networkAt(ConduitKind kind, BlockPos pos) {
        return graphs.get(kind).networkAt(pos);
    }
}
