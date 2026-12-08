package dev.pedrocmpg.synapse.conduit.energy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Rede de energia: puxa das faces de entrada e divide igualmente o que entra entre os vizinhos que aceitam FE
 * nas faces de saída do mesmo canal.
 */
public class EnergyNetwork extends ConduitNetwork {
    private boolean distributing;
    private List<Connection> connections;

    public EnergyNetwork(ServerLevel level, Set<BlockPos> members) {
        super(level, members);
    }

    /**
     * Distribui até {@code amount} FE.
     *
     * @param source  posição de onde a energia veio; ela nunca recebe a própria energia de volta
     * @param channel canal da face por onde a energia entrou
     * @param entry   modo dessa face: o que entra por "ambos" não sai por outra face "ambos", senão duas
     *                baterias ficariam trocando energia sem parar
     * @return quanto foi (ou seria, se {@code simulate}) entregue
     */
    int distribute(BlockPos source, int amount, boolean simulate, DyeColor channel, FaceMode entry) {
        // Um consumidor pode repassar a energia de volta para esta mesma rede.
        if (distributing) {
            return 0;
        }
        distributing = true;
        try {
            List<Consumer> consumers = findConsumers(source, amount, channel, entry);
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

    @Override
    public void tick() {
        connections().forEach(this::pull);
    }

    /** Puxa de uma face de entrada o que a rede consegue entregar. */
    private void pull(Connection connection) {
        ConduitBundleBlockEntity bundle = connection.bundle();
        if (bundle.isRemoved() || !level().shouldTickBlocksAt(bundle.getBlockPos())) {
            return;
        }
        EnergyPorts ports = bundle.energyPorts();
        Direction direction = connection.direction();
        FaceMode mode = ports.mode(level(), direction);
        IEnergyStorage source = mode.takesEnergy() ? ports.neighbour(level(), direction) : null;
        if (source == null || !source.canExtract()) {
            return;
        }
        int available = source.extractEnergy(ports.inputLeft(direction), true);
        if (available <= 0) {
            return;
        }
        DyeColor channel = ports.face(direction).channel();
        // Primeiro descobre quanto há para onde ir, para não tirar da fonte o que não cabe.
        int wanted = distribute(connection.target(), available, true, channel, mode);
        if (wanted <= 0) {
            return;
        }
        int extracted = source.extractEnergy(wanted, false);
        ports.countInput(direction, distribute(connection.target(), extracted, false, channel, mode));
    }

    /**
     * As conexões da rede com blocos que têm energia. A lista é guardada e só é refeita quando um vizinho
     * muda; mudanças nos próprios bundles já criam uma rede nova.
     */
    public List<Connection> connections() {
        if (connections != null) {
            return connections;
        }
        List<Connection> found = new ArrayList<>();
        boolean complete = true;
        for (BlockPos member : members()) {
            if (!level().isLoaded(member)
                    || !(level().getBlockEntity(member) instanceof ConduitBundleBlockEntity bundle)) {
                complete = false;
                continue;
            }
            for (Direction direction : Direction.values()) {
                if (!members().contains(member.relative(direction))
                        && !bundle.energyPorts().face(direction).disabled()
                        && bundle.energyPorts().neighbour(level(), direction) != null) {
                    found.add(new Connection(bundle, direction));
                }
            }
        }
        List<Connection> result = Collections.unmodifiableList(found);
        // Com algum membro ainda indisponível, tenta de novo na próxima vez.
        if (complete) {
            connections = result;
        }
        return result;
    }

    @Override
    public void neighboursChanged() {
        connections = null;
    }

    private List<Consumer> findConsumers(BlockPos source, int amount, DyeColor channel, FaceMode entry) {
        List<Consumer> consumers = new ArrayList<>();
        for (Connection connection : connections()) {
            if (connection.target().equals(source)) {
                continue;
            }
            EnergyPorts ports = connection.bundle().energyPorts();
            Direction direction = connection.direction();
            if (ports.face(direction).channel() != channel) {
                continue;
            }
            FaceMode mode = ports.mode(level(), direction);
            if (!mode.deliversEnergy() || (entry == FaceMode.BOTH && mode == FaceMode.BOTH)) {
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
        return consumers;
    }

    /** Um vizinho com energia: o bundle e a face dele que o toca. */
    public record Connection(ConduitBundleBlockEntity bundle, Direction direction) {
        public BlockPos target() {
            return bundle.getBlockPos().relative(direction);
        }
    }

    private record Consumer(EnergyPorts ports, Direction direction, IEnergyStorage target, int demand) {}
}
