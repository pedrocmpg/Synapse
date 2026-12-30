package dev.pedrocmpg.synapse.energy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Empurra energia de um {@link IEnergyStorage} para os 6 vizinhos de uma posição.
 * Cada vizinho tem um {@link BlockCapabilityCache}, que evita consultar a capability a cada tick e é
 * invalidado sozinho quando o bloco vizinho muda.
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

    /**
     * Reparte toda a energia do buffer entre os vizinhos que a aceitam.
     *
     * @param faces a energia da face voltada para cada direção; {@code null} é uma face desligada
     */
    public int push(Function<Direction, IEnergyStorage> faces) {
        List<Target> targets = new ArrayList<>();
        for (int i = 0; i < directions.length; i++) {
            IEnergyStorage source = faces.apply(directions[i]);
            IEnergyStorage target = neighbours[i].getCapability();
            if (source == null || target == null || !target.canReceive()) {
                continue;
            }
            int demand = target.receiveEnergy(source.extractEnergy(Integer.MAX_VALUE, true), true);
            if (demand > 0) {
                targets.add(new Target(source, target, demand));
            }
        }
        // Dos que querem menos para os que querem mais: a sobra de uns passa para os seguintes.
        targets.sort(Comparator.comparingInt(Target::demand));
        int total = 0;
        for (int i = 0; i < targets.size(); i++) {
            Target target = targets.get(i);
            int share = Math.ceilDiv(target.from().extractEnergy(Integer.MAX_VALUE, true), targets.size() - i);
            int accepted = target.to().receiveEnergy(share, false);
            if (accepted > 0) {
                total += target.from().extractEnergy(accepted, false);
            }
        }
        return total;
    }

    private record Target(IEnergyStorage from, IEnergyStorage to, int demand) {}
}
