package dev.pedrocmpg.synapse.machine.processing;

import dev.pedrocmpg.synapse.augment.AugmentInventory;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineMenu;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModMenus;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** Menu das máquinas de processamento: uma coluna por slot paralelo, com as entradas em cima e a saída embaixo. */
public class ProcessingMenu extends MachineMenu {
    static final int LANES_X = 34;
    static final int LANES_Y = 18;
    static final int SLOT = 18;
    /** Altura da barra de progresso entre as entradas e a saída, com as margens. */
    static final int PROGRESS_HEIGHT = 14;
    private static final int PLAYER_INVENTORY_WIDTH = 160;

    private final ProcessingMachine machine;
    private final SynapseTier tier;
    private final int machineSlots;

    /** Construtor do cliente. */
    public ProcessingMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readEnum(ProcessingMachine.class),
                buffer.readEnum(SynapseTier.class));
    }

    private ProcessingMenu(int containerId, Inventory playerInventory, ProcessingMachine machine, SynapseTier tier) {
        this(containerId, playerInventory, machine, tier, new ItemStackHandler(machine.slotCount(tier)), null,
                new SimpleContainerData(ProcessingBlockEntity.dataCount(tier)), ContainerLevelAccess.NULL,
                ModBlocks.PROCESSING.get(machine).get(tier).get());
    }

    ProcessingMenu(int containerId, Inventory playerInventory, ProcessingMachine machine, SynapseTier tier,
            IItemHandlerModifiable items, @Nullable AugmentInventory augments, ContainerData data,
            ContainerLevelAccess access, MachineBlock block) {
        super(ModMenus.PROCESSING.get(), containerId, data, access, block, machine.slotCount(tier), augments);
        this.machine = machine;
        this.tier = tier;
        this.machineSlots = machine.slotCount(tier);
        Level level = playerInventory.player.level();
        for (int slot = 0; slot < machineSlots; slot++) {
            int row = slot % machine.slotsPerLane();
            int y = LANES_Y + row * SLOT + (machine.isOutput(slot) ? PROGRESS_HEIGHT : 0);
            addSlot(new LaneSlot(level, items, slot, LANES_X + slot / machine.slotsPerLane() * SLOT, y));
        }
        addPlayerInventory(playerInventory, playerInventoryX(), height() - 82);
    }

    private final class LaneSlot extends SlotItemHandler {
        private final Level level;
        private final IItemHandlerModifiable items;

        private LaneSlot(Level level, IItemHandlerModifiable items, int slot, int x, int y) {
            super(items, slot, x, y);
            this.level = level;
            this.items = items;
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return ProcessingBlockEntity.accepts(level, machine, items, index, stack);
        }

        /** O shift-clique do vanilla altera a pilha no lugar e só chama isto: a máquina precisa saber. */
        @Override
        public void setChanged() {
            items.setStackInSlot(index, items.getStackInSlot(index));
        }
    }

    @Override
    public int width() {
        return Math.max(super.width(), LANES_X + ProcessingMachine.lanes(tier) * SLOT + 8);
    }

    /** Centralizado: com muitos slots paralelos a tela é mais larga que o inventário. */
    int playerInventoryX() {
        return (width() - PLAYER_INVENTORY_WIDTH) / 2;
    }

    int height() {
        return statusY() + 26 + 82;
    }

    /** A linha de texto com o estado, logo abaixo das saídas. */
    int statusY() {
        return LANES_Y + machine.slotsPerLane() * SLOT + PROGRESS_HEIGHT + 2;
    }

    int progressY() {
        return LANES_Y + machine.inputs() * SLOT + 2;
    }

    public ProcessingMachine machine() {
        return machine;
    }

    public SynapseTier tier() {
        return tier;
    }

    public ProcessingStatus status() {
        return ProcessingStatus.values()[getExtraData(ProcessingBlockEntity.EXTRA_STATUS)];
    }

    public int progress(int lane) {
        return getExtraData(ProcessingBlockEntity.EXTRA_PROGRESS + lane);
    }

    /** Para dentro da máquina, só pelas entradas que aceitam o item: primeiro completa pilhas, depois as vazias. */
    @Override
    protected boolean moveItemStackTo(ItemStack stack, int start, int end, boolean reverse) {
        if (start != 0 || end != machineSlots) {
            return super.moveItemStackTo(stack, start, end, reverse);
        }
        int before = stack.getCount();
        for (boolean filled : new boolean[] {true, false}) {
            for (int i = 0; i < machineSlots && !stack.isEmpty(); i++) {
                Slot slot = slots.get(i);
                if (slot.hasItem() == filled) {
                    slot.safeInsert(stack);
                }
            }
        }
        return stack.getCount() != before;
    }
}
