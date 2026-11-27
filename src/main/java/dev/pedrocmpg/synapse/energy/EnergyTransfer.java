package dev.pedrocmpg.synapse.energy;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Empurra energia de um {@link IEnergyStorage} para os 6 vizinhos de uma posição.
 * Cada vizinho tem um {@link BlockCapabilityCache}, que evita consultar a capability a cada tick e é
 * invalidado sozinho quando o bloco vizinho muda. A mesma classe serve de base para o cabo (Etapa 2).
 * Só existe no servidor.
 */
public final class EnergyTransfer {
    private final Direction[] directions = Direction.values();
    private final BlockCapabilityCache<IEnergyStorage, Direction>[] neighbours;

    @SuppressWarnings("unchecked")
    public EnergyTransfer(ServerLevel level, BlockPos pos) {
        neighbours = new BlockCapabilityCache[directions.length];
        for (int i = 0; i < directions.length; i++) {
            Direction direction = directions[i];
            // O contexto é a face do vizinho que aponta para nós.
            neighbours[i] = BlockCapabilityCache.create(
                    Capabilities.EnergyStorage.BLOCK, level, pos.relative(direction), direction.getOpposite());
        }
    }

    /** Oferece energia de {@code source} a cada vizinho. O limite por lado vem do {@code extractEnergy} do source. */
    public int push(IEnergyStorage source) {
        int total = 0;
        for (BlockCapabilityCache<IEnergyStorage, Direction> cache : neighbours) {
            IEnergyStorage target = cache.getCapability();
            if (target == null || !target.canReceive()) {
                continue;
            }
            int offered = source.extractEnergy(Integer.MAX_VALUE, true);
            if (offered <= 0) {
                break;
            }
            int accepted = target.receiveEnergy(offered, false);
            if (accepted > 0) {
                total += source.extractEnergy(accepted, false);
            }
        }
        return total;
    }
}
