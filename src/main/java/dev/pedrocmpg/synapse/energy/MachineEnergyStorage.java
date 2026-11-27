package dev.pedrocmpg.synapse.energy;

import java.util.function.IntSupplier;

import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Buffer de FE de uma máquina. Capacidade e taxas vêm de suppliers para refletir a config em runtime.
 * {@link #generate(int)} e {@link #consume(int)} são o acesso interno da máquina (ignoram as taxas externas).
 */
public class MachineEnergyStorage implements IEnergyStorage {
    private final IntSupplier capacity;
    private final IntSupplier maxReceive;
    private final IntSupplier maxExtract;
    private final Runnable onChanged;
    private int energy;

    public MachineEnergyStorage(IntSupplier capacity, IntSupplier maxReceive, IntSupplier maxExtract, Runnable onChanged) {
        this.capacity = capacity;
        this.maxReceive = maxReceive;
        this.maxExtract = maxExtract;
        this.onChanged = onChanged;
    }

    @Override
    public int receiveEnergy(int toReceive, boolean simulate) {
        if (!canReceive() || toReceive <= 0) {
            return 0;
        }
        int accepted = Math.min(getFreeSpace(), Math.min(maxReceive.getAsInt(), toReceive));
        if (!simulate && accepted > 0) {
            energy += accepted;
            onChanged.run();
        }
        return accepted;
    }

    @Override
    public int extractEnergy(int toExtract, boolean simulate) {
        if (!canExtract() || toExtract <= 0) {
            return 0;
        }
        int extracted = Math.min(energy, Math.min(maxExtract.getAsInt(), toExtract));
        if (!simulate && extracted > 0) {
            energy -= extracted;
            onChanged.run();
        }
        return extracted;
    }

    /** Adiciona energia produzida pela própria máquina. Retorna quanto coube no buffer. */
    public int generate(int amount) {
        int accepted = Math.min(getFreeSpace(), Math.max(amount, 0));
        if (accepted > 0) {
            energy += accepted;
            onChanged.run();
        }
        return accepted;
    }

    /** Remove energia consumida pela própria máquina. Retorna quanto foi realmente removido. */
    public int consume(int amount) {
        int consumed = Math.min(energy, Math.max(amount, 0));
        if (consumed > 0) {
            energy -= consumed;
            onChanged.run();
        }
        return consumed;
    }

    /** Usado ao carregar do NBT; o valor é limitado à capacidade atual (a config pode ter diminuído). */
    public void setEnergy(int value) {
        energy = Math.max(0, Math.min(value, capacity.getAsInt()));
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
        return maxExtract.getAsInt() > 0;
    }

    @Override
    public boolean canReceive() {
        return maxReceive.getAsInt() > 0;
    }
}
