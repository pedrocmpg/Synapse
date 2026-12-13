package dev.pedrocmpg.synapse.conduit;

import java.util.Set;
import java.util.function.BiFunction;

import dev.pedrocmpg.synapse.conduit.energy.EnergyNetwork;
import dev.pedrocmpg.synapse.conduit.item.ItemNetwork;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/**
 * Tipo de conduit. Cada tipo forma redes independentes, mesmo dividindo o mesmo bundle.
 * Os demais tipos entram nas etapas deles.
 *
 * <p>Cada tipo tem uma posição fixa dentro do bundle (deslocamento em pixels a partir do centro), que não
 * depende do que mais há nele: assim os braços de bundles vizinhos sempre se alinham. Os deslocamentos de
 * dois tipos que dividem um bundle precisam diferir em pelo menos 4 px (a espessura do tubo) em dois eixos,
 * senão os braços de alguma direção se sobrepõem.
 */
public enum ConduitKind {
    ENERGY(EnergyNetwork::new, 0, 0, 0),
    ITEM(ItemNetwork::new, 4, 4, 0);

    private final BiFunction<ServerLevel, Set<BlockPos>, ConduitNetwork> networkFactory;
    private final float offsetX;
    private final float offsetY;
    private final float offsetZ;

    ConduitKind(BiFunction<ServerLevel, Set<BlockPos>, ConduitNetwork> networkFactory, float offsetX, float offsetY,
            float offsetZ) {
        this.networkFactory = networkFactory;
        this.offsetX = offsetX;
        this.offsetY = offsetY;
        this.offsetZ = offsetZ;
    }

    public ConduitNetwork createNetwork(ServerLevel level, Set<BlockPos> members) {
        return networkFactory.apply(level, members);
    }

    /** Deslocamento do tubo deste tipo no eixo dado (0 = x, 1 = y, 2 = z), em pixels. */
    public float offset(int axis) {
        return switch (axis) {
            case 0 -> offsetX;
            case 1 -> offsetY;
            default -> offsetZ;
        };
    }
}
