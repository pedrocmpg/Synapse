package dev.pedrocmpg.synapse.machine.base;

import java.util.function.BiPredicate;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * Visão do inventário exposta à automação (funis, canos) pela capability. A inserção segue o
 * {@code isItemValid} do inventário e só existe se a face aceitar entrada; a extração é limitada por
 * {@code canExtract} (slot, item). A GUI usa o inventário direto, então o jogador continua podendo retirar
 * qualquer item.
 */
public record AutomationItemHandler(IItemHandler inventory, BiPredicate<Integer, ItemStack> canExtract,
        boolean acceptsInput) implements IItemHandler {
    @Override
    public int getSlots() {
        return inventory.getSlots();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return inventory.getStackInSlot(slot);
    }

    @Override
    public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
        return acceptsInput ? inventory.insertItem(slot, stack, simulate) : stack;
    }

    @Override
    public ItemStack extractItem(int slot, int amount, boolean simulate) {
        if (!canExtract.test(slot, inventory.getStackInSlot(slot))) {
            return ItemStack.EMPTY;
        }
        return inventory.extractItem(slot, amount, simulate);
    }

    @Override
    public int getSlotLimit(int slot) {
        return inventory.getSlotLimit(slot);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return acceptsInput && inventory.isItemValid(slot, stack);
    }
}
