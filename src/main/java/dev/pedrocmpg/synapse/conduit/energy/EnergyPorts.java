package dev.pedrocmpg.synapse.conduit.energy;

import java.util.Arrays;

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
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * As 6 faces de energia de um bundle: a capability que cada face expõe, o cache do vizinho e quanto
 * já passou por cada conexão neste tick. O limite por conexão vem do tier do conduit.
 */
public final class EnergyPorts {
    private final ConduitBundleBlockEntity bundle;
    private final Input[] inputs = new Input[Direction.values().length];
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IEnergyStorage, Direction>[] neighbours =
            new BlockCapabilityCache[Direction.values().length];
    private final int[] received = new int[Direction.values().length];
    private final int[] sent = new int[Direction.values().length];
    private long countedTick = Long.MIN_VALUE;

    public EnergyPorts(ConduitBundleBlockEntity bundle) {
        this.bundle = bundle;
        for (Direction side : Direction.values()) {
            inputs[side.ordinal()] = new Input(side);
        }
    }

    /** A capability exposta na face {@code side}. */
    public IEnergyStorage input(Direction side) {
        return inputs[side.ordinal()];
    }

    /**
     * Um bit por {@link Direction} habilitada cujo vizinho tem energia (inclusive outro bundle com conduit de
     * energia).
     */
    public int connections(ServerLevel level) {
        int mask = 0;
        for (Direction direction : Direction.values()) {
            if (!face(direction).disabled() && neighbour(level, direction) != null) {
                mask |= 1 << direction.ordinal();
            }
        }
        return mask;
    }

    /**
     * A energia do vizinho naquela direção, ou {@code null}. Depois desta consulta, uma mudança no
     * vizinho avisa o {@link ConduitNetworkManager}.
     */
    IEnergyStorage neighbour(ServerLevel level, Direction direction) {
        int index = direction.ordinal();
        if (neighbours[index] == null) {
            neighbours[index] = BlockCapabilityCache.create(Capabilities.EnergyStorage.BLOCK, level,
                    bundle.getBlockPos().relative(direction), direction.getOpposite(), () -> !bundle.isRemoved(),
                    () -> ConduitNetworkManager.get(level).neighbourChanged(ConduitKind.ENERGY, bundle.getBlockPos()));
        }
        IEnergyStorage found = neighbours[index].getCapability();
        // Um bundle de outro tier é outra rede: para este, não existe.
        return found instanceof Input other && other.tier() != tier() ? null : found;
    }

    private SynapseTier tier() {
        ConduitItem conduit = bundle.conduit(ConduitKind.ENERGY);
        return conduit == null ? null : conduit.tier();
    }

    /**
     * O modo da face: o escolhido ou, no automático, o que o vizinho pede. Quem recebe (inclusive baterias,
     * que também fornecem) fica em saída, para nada ser drenado sem pedir; o resto fica em entrada.
     * Isto decide de onde a rede puxa e para onde entrega; para energia empurrada, ver {@link #pushedAs}.
     */
    public FaceMode mode(ServerLevel level, Direction direction) {
        return face(direction).mode().orElseGet(() -> {
            IEnergyStorage target = neighbour(level, direction);
            // Outro bundle não diz nada sobre o modo (e perguntar a ele daria recursão).
            return target == null || target instanceof Input || !target.canReceive() ? FaceMode.INPUT : FaceMode.OUTPUT;
        });
    }

    /**
     * Com que modo entra a energia que um vizinho empurra. No automático ela é sempre aceita: há mods, como o
     * Mekanism, que dizem poder receber até nas faces que só fornecem. Só um modo escolhido recusa.
     */
    private FaceMode pushedAs(Direction direction) {
        return face(direction).mode().orElse(FaceMode.INPUT);
    }

    FaceConfig face(Direction direction) {
        return bundle.face(ConduitKind.ENERGY, direction);
    }

    /** Quanto ainda pode entrar na rede por aquela face neste tick. */
    int inputLeft(Direction direction) {
        return left(received, direction);
    }

    void countInput(Direction direction, int amount) {
        received[direction.ordinal()] += amount;
    }

    /** Quanto ainda pode ser entregue ao vizinho naquela direção neste tick. */
    int outputLeft(Direction direction) {
        return left(sent, direction);
    }

    void countOutput(Direction direction, int amount) {
        sent[direction.ordinal()] += amount;
    }

    private int limit() {
        ConduitItem conduit = bundle.conduit(ConduitKind.ENERGY);
        return conduit == null ? 0 : conduit.tier().scaleSpeed(SynapseConfig.ENERGY_CONDUIT_RATE.get());
    }

    private int left(int[] counters, Direction direction) {
        // Os contadores zeram na primeira consulta de cada tick; o bundle não precisa ter ticker.
        long now = bundle.getLevel().getGameTime();
        if (now != countedTick) {
            countedTick = now;
            Arrays.fill(received, 0);
            Arrays.fill(sent, 0);
        }
        return Math.max(0, limit() - counters[direction.ordinal()]);
    }

    /** Conduit não armazena: o que entra é repassado na hora aos consumidores da rede. */
    private final class Input implements IEnergyStorage {
        private final Direction side;

        private Input(Direction side) {
            this.side = side;
        }

        private SynapseTier tier() {
            return EnergyPorts.this.tier();
        }

        @Override
        public int receiveEnergy(int toReceive, boolean simulate) {
            if (toReceive <= 0 || bundle.isRemoved() || !(bundle.getLevel() instanceof ServerLevel level)) {
                return 0;
            }
            FaceMode mode = pushedAs(side);
            int allowed = mode.takesEnergy() ? Math.min(toReceive, inputLeft(side)) : 0;
            if (allowed <= 0 || !(ConduitNetworkManager.get(level)
                    .networkAt(ConduitKind.ENERGY, bundle.getBlockPos()) instanceof EnergyNetwork network)) {
                return 0;
            }
            int moved = network.distribute(bundle.getBlockPos().relative(side), allowed, simulate,
                    face(side).channel(), mode);
            if (!simulate) {
                countInput(side, moved);
            }
            return moved;
        }

        @Override
        public int extractEnergy(int toExtract, boolean simulate) {
            return 0;
        }

        @Override
        public int getEnergyStored() {
            return 0;
        }

        // Não é um armazenamento, mas há mods que só inserem se houver "espaço".
        @Override
        public int getMaxEnergyStored() {
            return limit();
        }

        @Override
        public boolean canExtract() {
            return false;
        }

        @Override
        public boolean canReceive() {
            return pushedAs(side).takesEnergy();
        }
    }
}
