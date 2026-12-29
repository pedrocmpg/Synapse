package dev.pedrocmpg.synapse.machine.processing;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Reparte os ingredientes entre os slots paralelos, para um funil não encher só o primeiro. Só age quando algum
 * slot já tem uma receita completa, e divide em múltiplos do que ela pede: nunca deixa restos espalhados que
 * nenhum slot consiga usar. Quem está trabalhando continua com o suficiente para terminar.
 */
final class LaneBalancer {
    private final ProcessingMachine machine;
    private final ItemStackHandler inventory;

    LaneBalancer(ProcessingMachine machine, ItemStackHandler inventory) {
        this.machine = machine;
        this.inventory = inventory;
    }

    /** Slots paralelos com a mesma receita e os mesmos itens; {@code items} segue a ordem dos ingredientes. */
    private record Group(Operation operation, List<ItemStack> items, List<Integer> lanes) {}

    /** {@code operations} tem a receita completa de cada slot paralelo, ou {@code null}. */
    void balance(List<Operation> operations) {
        List<Group> groups = new ArrayList<>();
        for (int lane = 0; lane < operations.size(); lane++) {
            Operation operation = operations.get(lane);
            if (operation != null) {
                join(groups, operation, lane);
            }
        }
        if (groups.isEmpty()) {
            return;
        }

        List<Integer> empty = new ArrayList<>();
        for (int lane = 0; lane < operations.size(); lane++) {
            if (operations.get(lane) != null) {
                continue;
            }
            if (stacks(lane).stream().allMatch(ItemStack::isEmpty)) {
                empty.add(lane);
                continue;
            }
            for (Group group : groups) {
                if (isPartOf(group, lane)) {
                    group.lanes().add(lane);
                    break;
                }
            }
        }
        // Cada slot livre vai para quem tem mais operações por slot, e só se houver uma para ele.
        for (int lane : empty) {
            groups.stream().filter(group -> units(group) > group.lanes().size())
                    .max(Comparator.comparingDouble(group -> (double) units(group) / group.lanes().size()))
                    .ifPresent(group -> group.lanes().add(lane));
        }
        for (Group group : groups) {
            if (group.lanes().size() > 1) {
                for (int i = 0; i < group.items().size(); i++) {
                    spread(group, i);
                }
            }
        }
    }

    private void join(List<Group> groups, Operation operation, int lane) {
        List<ItemStack> stacks = stacks(lane);
        int[] slots = operation.match(stacks);
        if (slots == null) {
            return;
        }
        List<ItemStack> items = new ArrayList<>();
        for (int slot : slots) {
            items.add(stacks.get(slot).copy());
        }
        for (Group group : groups) {
            if (group.operation().id().equals(operation.id()) && isPartOf(group, lane)) {
                group.lanes().add(lane);
                return;
            }
        }
        groups.add(new Group(operation, items, new ArrayList<>(List.of(lane))));
    }

    /** Se tudo o que está no slot paralelo é ingrediente do grupo, sem repetir nenhum. */
    private boolean isPartOf(Group group, int lane) {
        long found = 0;
        for (int i = 0; i < group.items().size(); i++) {
            found += slotOf(lane, group.items().get(i)) == null ? 0 : 1;
        }
        return found == stacks(lane).stream().filter(stack -> !stack.isEmpty()).count();
    }

    /** Quantas operações o grupo ainda pode fazer, somando todos os slots. */
    private int units(Group group) {
        int units = Integer.MAX_VALUE;
        for (int i = 0; i < group.items().size(); i++) {
            units = Math.min(units, total(group, i) / group.operation().inputs().get(i).count());
        }
        return units;
    }

    private int total(Group group, int ingredient) {
        int total = 0;
        for (int lane : group.lanes()) {
            Integer slot = slotOf(lane, group.items().get(ingredient));
            total += slot == null ? 0 : inventory.getStackInSlot(slot).getCount();
        }
        return total;
    }

    private void spread(Group group, int ingredient) {
        ItemStack item = group.items().get(ingredient);
        int need = group.operation().inputs().get(ingredient).count();
        int lanes = group.lanes().size();
        int total = total(group, ingredient);
        int units = total / need;
        int[] slots = new int[lanes];
        int[] amounts = new int[lanes];
        int left = total;
        for (int i = 0; i < lanes; i++) {
            Integer slot = slotOf(group.lanes().get(i), item);
            slots[i] = slot == null ? freeSlot(group.lanes().get(i)) : slot;
            int share = units / lanes + (i < units % lanes ? 1 : 0);
            amounts[i] = Math.min(share, item.getMaxStackSize() / need) * need;
            left -= amounts[i];
        }
        for (int i = 0; i < lanes && left > 0; i++) {
            int added = Math.min(left, item.getMaxStackSize() - amounts[i]);
            amounts[i] += added;
            left -= added;
        }
        for (int i = 0; i < lanes; i++) {
            if (inventory.getStackInSlot(slots[i]).getCount() != amounts[i]) {
                inventory.setStackInSlot(slots[i], item.copyWithCount(amounts[i]));
            }
        }
    }

    private List<ItemStack> stacks(int lane) {
        List<ItemStack> stacks = new ArrayList<>(machine.inputs());
        for (int i = 0; i < machine.inputs(); i++) {
            stacks.add(inventory.getStackInSlot(lane * machine.slotsPerLane() + i));
        }
        return stacks;
    }

    @Nullable
    private Integer slotOf(int lane, ItemStack item) {
        List<ItemStack> stacks = stacks(lane);
        for (int i = 0; i < stacks.size(); i++) {
            if (ItemStack.isSameItemSameComponents(stacks.get(i), item)) {
                return lane * machine.slotsPerLane() + i;
            }
        }
        return null;
    }

    /** Sempre existe: um slot paralelo do grupo só tem ingredientes dele, sem repetir. */
    private int freeSlot(int lane) {
        List<ItemStack> stacks = stacks(lane);
        for (int i = 0; i < stacks.size(); i++) {
            if (stacks.get(i).isEmpty()) {
                return lane * machine.slotsPerLane() + i;
            }
        }
        throw new IllegalStateException("No free input slot in lane " + lane);
    }
}
