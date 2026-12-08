package dev.pedrocmpg.synapse.conduit.network;

import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Um conjunto de bundles ligados entre si por um mesmo tipo de conduit. É descartada e recriada quando
 * a topologia muda, então não deve guardar estado que precise sobreviver a isso.
 */
public class ConduitNetwork {
    private final ServerLevel level;
    private final Set<BlockPos> members;

    public ConduitNetwork(ServerLevel level, Set<BlockPos> members) {
        this.level = level;
        this.members = members;
    }

    public ServerLevel level() {
        return level;
    }

    public Set<BlockPos> members() {
        return members;
    }

    /** Chamado uma vez por tick, no servidor. */
    public void tick() {}

    /** Algo mudou ao redor de um membro: descartar o que foi calculado a partir dos vizinhos. */
    public void neighboursChanged() {}
}
