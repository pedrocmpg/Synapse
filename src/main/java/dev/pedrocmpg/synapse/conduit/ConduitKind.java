package dev.pedrocmpg.synapse.conduit;

import java.util.Set;
import java.util.function.BiFunction;

import dev.pedrocmpg.synapse.conduit.energy.EnergyNetwork;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Tipo de conduit. Cada tipo forma redes independentes, mesmo dividindo o mesmo bundle.
 * Os demais tipos entram nas etapas deles.
 */
public enum ConduitKind {
    ENERGY(EnergyNetwork::new);

    private final BiFunction<ServerLevel, Set<BlockPos>, ConduitNetwork> networkFactory;

    ConduitKind(BiFunction<ServerLevel, Set<BlockPos>, ConduitNetwork> networkFactory) {
        this.networkFactory = networkFactory;
    }

    public ConduitNetwork createNetwork(ServerLevel level, Set<BlockPos> members) {
        return networkFactory.apply(level, members);
    }
}
