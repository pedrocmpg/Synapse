package dev.pedrocmpg.synapse.conduit.energy;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Rede de energia: divide igualmente o que entra entre os vizinhos que aceitam FE. */
public class EnergyNetwork extends ConduitNetwork {
    private boolean distributing;

    public EnergyNetwork(ServerLevel level, Set<BlockPos> members) {
        super(level, members);
    }

    /**
     * Distribui até {@code amount} FE.
     *
     * @param source posição de onde a energia veio; ela nunca recebe a própria energia de volta
     * @return quanto foi (ou seria, se {@code simulate}) entregue
     */
    int distribute(BlockPos source, int amount, boolean simulate) {
        // Um consumidor pode repassar a energia de volta para esta mesma rede.
        if (distributing) {
            return 0;
        }
        distributing = true;
        try {
            List<Consumer> consumers = findConsumers(source, amount);
            // Dos que querem menos para os que querem mais: a sobra de uns passa para os seguintes.
            consumers.sort(Comparator.comparingInt(Consumer::demand));
            int remaining = amount;
            for (int i = 0; i < consumers.size() && remaining > 0; i++) {
                Consumer consumer = consumers.get(i);
                int offer = Math.min(consumer.demand(), remaining / (consumers.size() - i));
                if (offer <= 0) {
                    continue;
                }
                int accepted = offer;
                if (!simulate) {
                    accepted = consumer.target().receiveEnergy(offer, false);
                    consumer.ports().countOutput(consumer.direction(), accepted);
                }
                remaining -= accepted;
            }
            return amount - remaining;
        } finally {
            distributing = false;
        }
    }

    private List<Consumer> findConsumers(BlockPos source, int amount) {
        List<Consumer> consumers = new ArrayList<>();
        for (BlockPos member : members()) {
            if (!level().isLoaded(member)
                    || !(level().getBlockEntity(member) instanceof ConduitBundleBlockEntity bundle)) {
                continue;
            }
            EnergyPorts ports = bundle.energyPorts();
            for (Direction direction : Direction.values()) {
                BlockPos neighbour = member.relative(direction);
                if (members().contains(neighbour) || neighbour.equals(source)) {
                    continue;
                }
                IEnergyStorage target = ports.neighbour(level(), direction);
                if (target == null || !target.canReceive()) {
                    continue;
                }
                int offer = Math.min(amount, ports.outputLeft(direction));
                int demand = offer > 0 ? target.receiveEnergy(offer, true) : 0;
                if (demand > 0) {
                    consumers.add(new Consumer(ports, direction, target, demand));
                }
            }
        }
        return consumers;
    }

    private record Consumer(EnergyPorts ports, Direction direction, IEnergyStorage target, int demand) {}
}
