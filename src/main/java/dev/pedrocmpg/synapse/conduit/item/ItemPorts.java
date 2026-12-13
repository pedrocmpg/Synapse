package dev.pedrocmpg.synapse.conduit.item;

import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.FaceConfig;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetworkManager;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * As 6 faces de itens de um bundle: o cache do inventário vizinho, o filtro de cada face e quanto cada
 * conexão ainda pode mover. A velocidade do tier (itens por segundo) vira um crédito que se acumula a cada
 * tick; um item custa 1 (em frações, ver {@code CREDIT_PER_ITEM}).
 */
public final class ItemPorts {
    /** Depois de uma tentativa sem mover nada, a face espera estes ticks antes de olhar o inventário de novo. */
    private static final int IDLE_TICKS = 4;
    /** Um tick vale 1/20 de segundo, então a velocidade em itens por segundo enche o crédito nessas frações. */
    private static final long CREDIT_PER_ITEM = 20;

    private final ConduitBundleBlockEntity bundle;
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IItemHandler, Direction>[] neighbours =
            new BlockCapabilityCache[Direction.values().length];
    private final Budget[] extracting = budgets();
    private final Budget[] delivering = budgets();
    private final long[] idleUntil = new long[Direction.values().length];
    private final int[] rotation = new int[Direction.values().length];

    public ItemPorts(ConduitBundleBlockEntity bundle) {
        this.bundle = bundle;
    }

    private static Budget[] budgets() {
        Budget[] budgets = new Budget[Direction.values().length];
        for (int i = 0; i < budgets.length; i++) {
            budgets[i] = new Budget();
        }
        return budgets;
    }

    /**
     * Um bit por {@link Direction} habilitada cujo vizinho tem inventário ou é outro bundle com item axon do
     * mesmo tier.
     */
    public int connections(ServerLevel level) {
        int mask = 0;
        for (Direction direction : Direction.values()) {
            if (!face(direction).disabled() && (bundle.isConnected(ConduitKind.ITEM, direction)
                    && bundle.isLink(ConduitKind.ITEM, direction) || inventory(level, direction) != null)) {
                mask |= 1 << direction.ordinal();
            }
        }
        return mask;
    }

    /**
     * O inventário do vizinho naquela direção, ou {@code null}. Depois desta consulta, uma mudança no vizinho
     * avisa o {@link ConduitNetworkManager}.
     */
    public IItemHandler inventory(ServerLevel level, Direction direction) {
        int index = direction.ordinal();
        if (neighbours[index] == null) {
            neighbours[index] = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level,
                    bundle.getBlockPos().relative(direction), direction.getOpposite(), () -> !bundle.isRemoved(),
                    () -> ConduitNetworkManager.get(level).neighbourChanged(ConduitKind.ITEM, bundle.getBlockPos()));
        }
        return neighbours[index].getCapability();
    }

    public FaceConfig face(Direction direction) {
        return bundle.face(ConduitKind.ITEM, direction);
    }

    /**
     * O modo da face. No automático ela só entrega: nada é tirado de um inventário sem a face estar em input
     * ou em ambos.
     */
    public FaceMode mode(Direction direction) {
        return face(direction).mode().orElse(FaceMode.OUTPUT);
    }

    public ItemStack receptor(Direction direction) {
        return bundle.receptor(ConduitKind.ITEM, direction);
    }

    public boolean isPowered() {
        return bundle.isPowered();
    }

    public ConduitBundleBlockEntity bundle() {
        return bundle;
    }

    // --- Velocidade ---

    /** Quantos itens a face ainda pode tirar do inventário agora. */
    int extractable(Direction direction, long now) {
        return available(extracting[direction.ordinal()], now);
    }

    void countExtracted(Direction direction, int amount) {
        consume(extracting[direction.ordinal()], amount);
    }

    /** Quantos itens a face ainda pode entregar ao inventário agora. */
    int deliverable(Direction direction, long now) {
        return available(delivering[direction.ordinal()], now);
    }

    void countDelivered(Direction direction, int amount) {
        consume(delivering[direction.ordinal()], amount);
    }

    boolean isIdle(Direction direction, long now) {
        return now < idleUntil[direction.ordinal()];
    }

    void idle(Direction direction, long now) {
        idleUntil[direction.ordinal()] = now + IDLE_TICKS;
    }

    /** Quantos itens esta face já distribuiu (mod 2^31): o round-robin continua de onde parou. */
    int rotation(Direction direction) {
        return rotation[direction.ordinal()];
    }

    void advanceRotation(Direction direction, int items) {
        rotation[direction.ordinal()] += items;
    }

    private SynapseTier tier() {
        ConduitItem conduit = bundle.conduit(ConduitKind.ITEM);
        return conduit == null ? SynapseTier.SPARKING : conduit.tier();
    }

    private int available(Budget budget, long now) {
        int rate = SynapseConfig.itemAxonRate(tier());
        if (rate == Integer.MAX_VALUE) {
            return Integer.MAX_VALUE;
        }
        // O crédito é contado em 1/20 de item (a velocidade em itens por segundo vira "rate" por tick), em
        // inteiros: o ritmo sai exato, sem erro de arredondamento. Guarda no máximo 1 tick a mais, para a fração
        // de um item não se perder.
        budget.credit = Math.min(rate + CREDIT_PER_ITEM, budget.credit + (now - budget.lastTick) * rate);
        budget.lastTick = now;
        return (int) Math.min(Integer.MAX_VALUE, budget.credit / CREDIT_PER_ITEM);
    }

    private void consume(Budget budget, int amount) {
        budget.credit = Math.max(0, budget.credit - (long) amount * CREDIT_PER_ITEM);
    }

    private static final class Budget {
        private long credit;
        private long lastTick;
    }
}
