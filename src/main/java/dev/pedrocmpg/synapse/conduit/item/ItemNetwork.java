package dev.pedrocmpg.synapse.conduit.item;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.Distribution;
import dev.pedrocmpg.synapse.conduit.FaceConfig;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetwork;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Rede de itens. As faces em input (ou em ambos) tiram itens do inventário vizinho e entregam nas faces de
 * output (ou ambos) do mesmo canal. O transporte é instantâneo e sem buffer: um item só sai da origem se algum
 * destino já o aceitou na simulação, então nada fica "dentro" do axon.
 *
 * <p>Destinos de prioridade maior vêm primeiro; entre os de mesma prioridade vale a distribuição da face de
 * input (round-robin ou o mais próximo primeiro).
 */
public class ItemNetwork extends ConduitNetwork {
    /** Teto por tentativa, para o tier ilimitado não varrer inventários gigantes num tick só. */
    private static final int MAX_PER_OPERATION = 4096;

    private List<Connection> connections;
    private final Map<BlockPos, Map<BlockPos, Integer>> distances = new HashMap<>();

    public ItemNetwork(ServerLevel level, Set<BlockPos> members) {
        super(level, members);
    }

    @Override
    public void tick() {
        long now = level().getGameTime();
        for (Connection connection : connections()) {
            ConduitBundleBlockEntity bundle = connection.bundle();
            Direction direction = connection.direction();
            ItemPorts ports = bundle.itemPorts();
            if (!ports.mode(direction).pulls() || ports.isIdle(direction, now) || bundle.isRemoved()
                    || !level().shouldTickBlocksAt(bundle.getBlockPos())
                    || !ports.face(direction).redstone().allows(ports.isPowered())) {
                continue;
            }
            int budget = Math.min(MAX_PER_OPERATION, ports.extractable(direction, now));
            if (budget <= 0) {
                continue;
            }
            int moved = extract(connection, budget, now);
            if (moved > 0) {
                ports.countExtracted(direction, moved);
            } else {
                ports.idle(direction, now);
            }
        }
    }

    /** Tira até {@code budget} itens do inventário da face e entrega aos destinos. Devolve quantos saíram. */
    private int extract(Connection origin, int budget, long now) {
        ItemPorts ports = origin.bundle().itemPorts();
        Direction direction = origin.direction();
        IItemHandler source = ports.inventory(level(), direction);
        if (source == null) {
            return 0;
        }
        List<List<Destination>> groups = destinations(origin);
        if (groups.isEmpty()) {
            return 0;
        }
        ItemStack receptor = ports.receptor(direction);
        Distribution distribution = ports.face(direction).distribution();
        int moved = 0;
        for (int slot = 0; slot < source.getSlots() && moved < budget; slot++) {
            if (source.getStackInSlot(slot).isEmpty()) {
                continue;
            }
            ItemStack offered = source.extractItem(slot, budget - moved, true);
            if (offered.isEmpty() || !ReceptorItem.allows(receptor, offered)) {
                continue;
            }
            Map<Destination, Integer> shares = allocate(origin, offered, groups, distribution, now);
            int total = shares.values().stream().mapToInt(Integer::intValue).sum();
            if (total <= 0) {
                continue;
            }
            ItemStack taken = source.extractItem(slot, total, false);
            moved += deliver(origin, source, taken, shares);
        }
        return moved;
    }

    /** Insere o que foi tirado. O que um destino recusar volta à origem; só em último caso cai no chão. */
    private int deliver(Connection origin, IItemHandler source, ItemStack taken, Map<Destination, Integer> shares) {
        int delivered = 0;
        ItemStack left = taken.copy();
        for (Map.Entry<Destination, Integer> share : shares.entrySet()) {
            int amount = Math.min(share.getValue(), left.getCount());
            if (amount <= 0) {
                continue;
            }
            ItemStack rest = ItemHandlerHelper.insertItem(share.getKey().handler(), left.copyWithCount(amount), false);
            int accepted = amount - rest.getCount();
            delivered += accepted;
            left.shrink(accepted);
            share.getKey().ports().countDelivered(share.getKey().direction(), accepted);
        }
        if (!left.isEmpty()) {
            ItemStack rest = ItemHandlerHelper.insertItem(source, left, false);
            if (!rest.isEmpty()) {
                Block.popResource(level(), origin.bundle().getBlockPos().relative(origin.direction()), rest);
            }
        }
        return delivered;
    }

    /** Quantos itens vão para cada destino, pela prioridade e pela distribuição. Só simula. */
    private Map<Destination, Integer> allocate(Connection origin, ItemStack offered, List<List<Destination>> groups,
            Distribution distribution, long now) {
        Map<Destination, Integer> shares = new LinkedHashMap<>();
        int remaining = offered.getCount();
        for (List<Destination> group : groups) {
            List<Candidate> candidates = new ArrayList<>();
            for (Destination destination : group) {
                int speed = destination.ports().deliverable(destination.direction(), now);
                if (speed <= 0 || !ReceptorItem.allows(destination.receptor(), offered)) {
                    continue;
                }
                int tried = Math.min(remaining, speed);
                ItemStack rest = ItemHandlerHelper.insertItem(destination.handler(),
                        offered.copyWithCount(tried), true);
                if (tried - rest.getCount() > 0) {
                    candidates.add(new Candidate(destination, tried - rest.getCount()));
                }
            }
            if (candidates.isEmpty()) {
                continue;
            }
            remaining -= distribution == Distribution.NEAREST_FIRST
                    ? fillNearest(origin, candidates, remaining, shares)
                    : fillEvenly(origin, candidates, remaining, shares);
            if (remaining <= 0) {
                break;
            }
        }
        return shares;
    }

    private int fillNearest(Connection origin, List<Candidate> candidates, int remaining,
            Map<Destination, Integer> shares) {
        candidates.sort(Comparator.comparingInt(candidate ->
                distance(origin.bundle().getBlockPos(), candidate.destination().bundle().getBlockPos())));
        int given = 0;
        for (Candidate candidate : candidates) {
            int amount = Math.min(candidate.room, remaining - given);
            if (amount > 0) {
                shares.merge(candidate.destination(), amount, Integer::sum);
                given += amount;
            }
        }
        return given;
    }

    /**
     * Reparte como se cada item fosse para o próximo destino da fila. A fila continua de onde a distribuição
     * anterior parou, então as sobras se alternam e, com o tempo, todos recebem a mesma quantidade (no máximo
     * 1 item de diferença).
     */
    private int fillEvenly(Connection origin, List<Candidate> candidates, int remaining,
            Map<Destination, Integer> shares) {
        ItemPorts ports = origin.bundle().itemPorts();
        Collections.rotate(candidates, -Math.floorMod(ports.rotation(origin.direction()), candidates.size()));
        int given = 0;
        List<Candidate> open = new ArrayList<>(candidates);
        while (given < remaining && !open.isEmpty()) {
            int left = remaining - given;
            int base = left / open.size();
            int extras = left % open.size();
            List<Candidate> still = new ArrayList<>();
            for (int i = 0; i < open.size(); i++) {
                Candidate candidate = open.get(i);
                int amount = Math.min(base + (i < extras ? 1 : 0), candidate.room);
                if (amount > 0) {
                    shares.merge(candidate.destination(), amount, Integer::sum);
                    candidate.room -= amount;
                    given += amount;
                }
                if (candidate.room > 0) {
                    still.add(candidate);
                }
            }
            open = still;
        }
        ports.advanceRotation(origin.direction(), given);
        return given;
    }

    /**
     * As faces que recebem o que {@code origin} tira, agrupadas por prioridade, da maior para a menor. Fora
     * ficam a própria face, outros canais e, entre faces "ambos", o que o energy conduit também não permite.
     */
    private List<List<Destination>> destinations(Connection origin) {
        ItemPorts originPorts = origin.bundle().itemPorts();
        FaceConfig originFace = originPorts.face(origin.direction());
        FaceMode originMode = originPorts.mode(origin.direction());
        List<Destination> found = new ArrayList<>();
        for (Connection connection : connections()) {
            // Nem a própria face, nem outra face que toca o mesmo bloco: senão a origem alimentaria a si mesma.
            if (connection.equals(origin) || connection.bundle().isRemoved()
                    || connection.target().equals(origin.target())) {
                continue;
            }
            ItemPorts ports = connection.bundle().itemPorts();
            FaceConfig face = ports.face(connection.direction());
            FaceMode mode = ports.mode(connection.direction());
            if (face.channel() != originFace.channel() || !mode.delivers()
                    || (originMode == FaceMode.BOTH && mode == FaceMode.BOTH)) {
                continue;
            }
            IItemHandler handler = ports.inventory(level(), connection.direction());
            if (handler != null) {
                found.add(new Destination(connection.bundle(), ports, connection.direction(), handler,
                        face.priority(), ports.receptor(connection.direction())));
            }
        }
        found.sort(Comparator.comparingInt(Destination::priority).reversed());
        List<List<Destination>> groups = new ArrayList<>();
        for (Destination destination : found) {
            if (groups.isEmpty() || groups.get(groups.size() - 1).get(0).priority() != destination.priority()) {
                groups.add(new ArrayList<>());
            }
            groups.get(groups.size() - 1).add(destination);
        }
        return groups;
    }

    /** Número de axons entre dois bundles da rede (0 para o mesmo bundle). */
    private int distance(BlockPos from, BlockPos to) {
        return distances.computeIfAbsent(from, this::measureFrom).getOrDefault(to, Integer.MAX_VALUE);
    }

    private Map<BlockPos, Integer> measureFrom(BlockPos start) {
        Map<BlockPos, Integer> steps = new HashMap<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        steps.put(start, 0);
        queue.add(start);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.removeFirst();
            if (!level().isLoaded(pos) || !(level().getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle)) {
                continue;
            }
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.relative(direction);
                if (members().contains(next) && !steps.containsKey(next)
                        && bundle.isConnected(ConduitKind.ITEM, direction)) {
                    steps.put(next, steps.get(pos) + 1);
                    queue.add(next);
                }
            }
        }
        return steps;
    }

    /**
     * As conexões da rede com inventários. A lista é guardada e só é refeita quando um vizinho muda; mudanças
     * nos próprios bundles já criam uma rede nova. O modo de cada face é lido a cada uso, pois muda sem isso.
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
                if (!bundle.itemPorts().face(direction).disabled()
                        && bundle.itemPorts().inventory(level(), direction) != null) {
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

    /** Um inventário vizinho: o bundle e a face dele que o toca. */
    public record Connection(ConduitBundleBlockEntity bundle, Direction direction) {
        /** A posição do inventário vizinho. */
        public BlockPos target() {
            return bundle.getBlockPos().relative(direction);
        }
    }

    private record Destination(ConduitBundleBlockEntity bundle, ItemPorts ports, Direction direction,
            IItemHandler handler, int priority, ItemStack receptor) {}

    private static final class Candidate {
        private final Destination destination;
        private int room;

        private Candidate(Destination destination, int room) {
            this.destination = destination;
            this.room = room;
        }

        private Destination destination() {
            return destination;
        }
    }
}
