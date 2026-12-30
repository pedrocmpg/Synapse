package dev.pedrocmpg.synapse.energy;

import java.util.function.IntSupplier;

import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Buffer de FE de uma máquina. A capacidade vem de um supplier para refletir a config em runtime. Não há limite
 * de transferência: quem limita é o axon. {@link #generate(int)} e {@link #consume(int)} são o acesso interno da
 * máquina, que ignora se ela recebe ou fornece energia aos vizinhos.
 */
public class MachineEnergyStorage implements IEnergyStorage {
    /** O que os vizinhos podem fazer com o buffer. */
    public enum Access {
        RECEIVES,
        PROVIDES,
        /** A máquina não usa energia. */
        NONE
    }

    private final IntSupplier capacity;
    private final IntSupplier installedCapacity;
    private final Access access;
    private final Runnable onChanged;
    private int energy;

    /**
     * @param capacity          quanto cabe agora
     * @param installedCapacity quanto caberia com todos os augments instalados ativos. Se a capacidade cair só
     *                          por um tempo (a câmara perdeu um pilar), o excedente fica guardado.
     */
    public MachineEnergyStorage(IntSupplier capacity, IntSupplier installedCapacity, Access access,
            Runnable onChanged) {
        this.capacity = capacity;
        this.installedCapacity = installedCapacity;
        this.access = access;
        this.onChanged = onChanged;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        if (!canReceive()) {
            return 0;
        }
        return simulate ? Math.min(getFreeSpace(), Math.max(toReceive, 0)) : generate(toReceive);
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        if (!canExtract()) {
            return 0;
        }
        return simulate ? Math.min(getEnergyStored(), Math.max(toExtract, 0)) : consume(toExtract);
    }

    /** Adiciona energia ao buffer. Retorna quanto coube. */
    public int generate(int amount) {
        int accepted = Math.min(getFreeSpace(), Math.max(amount, 0));
        if (accepted > 0) {
            energy += accepted;
            onChanged.run();
        }
        return accepted;
    }

    /** Remove energia do buffer. Retorna quanto foi realmente removido. */
    public int consume(int amount) {
        int consumed = Math.min(getEnergyStored(), Math.max(amount, 0));
        if (consumed > 0) {
            energy -= consumed;
            onChanged.run();
        }
        return consumed;
    }

    /** Usado ao carregar do NBT; o valor é limitado à capacidade instalada (a config pode ter diminuído). */
    public void setEnergy(int value) {
        energy = Math.max(0, Math.min(value, installedCapacity.getAsInt()));
    }

    /** Toda a energia guardada, inclusive o excedente que não está ao alcance agora. É o que se salva. */
    public int getTotalEnergy() {
        return energy;
    }

    public int getFreeSpace() {
        return Math.max(0, capacity.getAsInt() - energy);
    }

    @Override
    public int getEnergyStored() {
        return Math.min(energy, capacity.getAsInt());
    }

    @Override
    public int getMaxEnergyStored() {
        return capacity.getAsInt();
    }

    @Override
    public boolean canExtract() {
        return access == Access.PROVIDES;
    }

    @Override
    public boolean canReceive() {
        return access == Access.RECEIVES;
    }
}
