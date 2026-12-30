package dev.pedrocmpg.synapse.augment;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.function.IntSupplier;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.neoforged.neoforge.items.ItemStackHandler;

/**
 * Os slots de augment de uma máquina. Aceita só os que funcionam nela, um slot por tipo e sem conflitos. Os
 * slots além de {@code activeSlots} (a câmara perdeu tier) guardam o que têm, sem efeito. A automação nunca
 * enxerga este inventário.
 */
public class AugmentInventory extends ItemStackHandler {
    private final Set<Augment> supported;
    private final IntSupplier activeSlots;
    private final Runnable onChanged;

    public AugmentInventory(int slots, Set<Augment> supported, IntSupplier activeSlots, Runnable onChanged) {
        super(slots);
        this.supported = supported;
        this.activeSlots = activeSlots;
        this.onChanged = onChanged;
    }

    public int activeSlots() {
        return Math.min(getSlots(), activeSlots.getAsInt());
    }

    /** Unidades com efeito agora. */
    public int count(Augment augment) {
        return count(augment, activeSlots());
    }

    /** Unidades instaladas, inclusive nos slots inativos. */
    public int installed(Augment augment) {
        return count(augment, getSlots());
    }

    private int count(Augment augment, int slots) {
        for (int slot = 0; slot < slots; slot++) {
            ItemStack stack = getStackInSlot(slot);
            if (AugmentItem.of(stack) == augment) {
                return stack.getCount();
            }
        }
        return 0;
    }

    @Override
    public int getSlotLimit(int slot) {
        return Augment.MAX_COUNT;
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        Augment augment = AugmentItem.of(stack);
        if (augment == null || slot >= activeSlots() || !supported.contains(augment)) {
            return false;
        }
        for (int other = 0; other < getSlots(); other++) {
            Augment installed = other == slot ? null : AugmentItem.of(getStackInSlot(other));
            if (installed != null && (installed == augment || installed.conflictsWith(augment))) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void onContentsChanged(int slot) {
        onChanged.run();
    }

    /** Cópias do que está instalado, sem os slots vazios. */
    public List<ItemStack> stacks() {
        List<ItemStack> stacks = new ArrayList<>();
        for (int slot = 0; slot < getSlots(); slot++) {
            if (!getStackInSlot(slot).isEmpty()) {
                stacks.add(getStackInSlot(slot).copy());
            }
        }
        return stacks;
    }

    /** O conteúdo, com as posições, para viajar no item da máquina. */
    public ItemContainerContents contents() {
        return ItemContainerContents.fromItems(stacks);
    }

    public void load(ItemContainerContents contents) {
        for (int slot = 0; slot < getSlots(); slot++) {
            setStackInSlot(slot, slot < contents.getSlots() ? contents.getStackInSlot(slot) : ItemStack.EMPTY);
        }
    }
}
