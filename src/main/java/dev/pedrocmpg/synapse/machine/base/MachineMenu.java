package dev.pedrocmpg.synapse.machine.base;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentInventory;
import dev.pedrocmpg.synapse.augment.AugmentItem;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.RedstoneMode;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.machine.side.RelativeSide;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Menu genérico de máquina. As subclasses adicionam seus slots primeiro (índices 0..n-1) e depois chamam
 * {@link #addPlayerInventory}. A energia chega em duas metades de 16 bits (ver {@link MachineBlockEntity}).
 * A aba de faces edita a máquina pelos botões do {@code clickMenuButton} do vanilla.
 */
public abstract class MachineMenu extends AbstractContainerMenu {
    /** Posição dos slots de augment, a partir da borda direita da GUI. */
    public static final int AUGMENTS_X = 7;
    public static final int AUGMENTS_Y = 45;
    public static final int AUGMENTS_STEP = 22;
    private static final int SIDES = RelativeSide.values().length;
    private static final int FIRST_EJECT_BUTTON = MachineResource.values().length * SIDES;
    public static final int REDSTONE_BUTTON = FIRST_EJECT_BUTTON + SIDES;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final Block block;
    private final int machineSlotCount;
    private final AugmentInventory augments;
    /** Só no cliente: com a aba fechada, os slots de augment não aparecem nem recebem cliques. */
    private boolean augmentsOpen;

    /** @param augments os da máquina, ou {@code null} no cliente, que recebe o conteúdo do servidor */
    protected MachineMenu(MenuType<?> type, int containerId, ContainerData data, ContainerLevelAccess access,
            MachineBlock block, int machineSlotCount, @Nullable AugmentInventory augments) {
        super(type, containerId);
        checkContainerDataCount(data, MachineBlockEntity.BASE_DATA_COUNT);
        this.data = data;
        this.access = access;
        this.block = block;
        this.machineSlotCount = machineSlotCount;
        this.augments = augments != null ? augments : new AugmentInventory(block.augmentSlots(),
                block.supportedAugments(), () -> data.get(MachineBlockEntity.DATA_AUGMENT_SLOTS), () -> {});
        addDataSlots(data);
    }

    /** Largura da GUI; a aba de augments fica à direita dela. */
    public int width() {
        return 176;
    }

    /** O inventário do jogador e, depois dele, os slots de augment. */
    protected void addPlayerInventory(Inventory inventory, int x, int y) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, x + col * 18, y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, x + col * 18, y + 58));
        }
        for (int slot = 0; slot < augments.getSlots(); slot++) {
            addSlot(new AugmentSlot(slot, width() + AUGMENTS_X, AUGMENTS_Y + slot * AUGMENTS_STEP));
        }
    }

    private final class AugmentSlot extends SlotItemHandler {
        private AugmentSlot(int slot, int x, int y) {
            super(augments, slot, x, y);
        }

        @Override
        public boolean isActive() {
            return augmentsOpen;
        }

        /** O padrão esvazia o slot para testar, e tirar um Capacity por um instante já perderia energia. */
        @Override
        public int getMaxStackSize(ItemStack stack) {
            return Math.min(Augment.MAX_COUNT, stack.getMaxStackSize());
        }

        /** O shift-clique do vanilla altera a pilha no lugar e só chama isto: a máquina precisa saber. */
        @Override
        public void setChanged() {
            augments.setStackInSlot(index, augments.getStackInSlot(index));
        }
    }

    public AugmentInventory augments() {
        return augments;
    }

    public void setAugmentsOpen(boolean open) {
        augmentsOpen = open;
    }

    /** Estresse do Hyperexcitation, de 0 a 1000. */
    public int stressPermille() {
        return data.get(MachineBlockEntity.DATA_STRESS);
    }

    public int getEnergy() {
        return combine(data.get(MachineBlockEntity.DATA_ENERGY_LOW), data.get(MachineBlockEntity.DATA_ENERGY_HIGH));
    }

    public int getEnergyCapacity() {
        return combine(data.get(MachineBlockEntity.DATA_CAPACITY_LOW), data.get(MachineBlockEntity.DATA_CAPACITY_HIGH));
    }

    /** Valor extra da máquina; o índice é relativo a {@link MachineBlockEntity#BASE_DATA_COUNT}. */
    protected int getExtraData(int index) {
        return data.get(MachineBlockEntity.BASE_DATA_COUNT + index);
    }

    /** O pacote de dados do menu é um short com sinal: mascara as duas metades antes de remontar o int. */
    private static int combine(int low, int high) {
        return ((high & 0xFFFF) << 16) | (low & 0xFFFF);
    }

    /** Botão que passa uma face para o próximo modo de um recurso. */
    public static int modeButton(MachineResource resource, RelativeSide side) {
        return resource.ordinal() * SIDES + side.ordinal();
    }

    public static int ejectButton(RelativeSide side) {
        return FIRST_EJECT_BUTTON + side.ordinal();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id > REDSTONE_BUTTON) {
            return false;
        }
        return access.evaluate((level, pos) -> {
            if (!(level.getBlockEntity(pos) instanceof MachineBlockEntity machine)) {
                return false;
            }
            if (id == REDSTONE_BUTTON) {
                machine.cycleRedstone();
            } else if (id >= FIRST_EJECT_BUTTON) {
                machine.toggleAutoEject(RelativeSide.values()[id - FIRST_EJECT_BUTTON]);
            } else {
                machine.cycleMode(MachineResource.values()[id / SIDES], RelativeSide.values()[id % SIDES]);
            }
            return true;
        }, false);
    }

    public FaceMode mode(MachineResource resource, RelativeSide side) {
        int shift = resource == MachineResource.ITEMS ? 0 : 2;
        return FaceMode.values()[face(side) >> shift & 3];
    }

    public boolean autoEject(RelativeSide side) {
        return (face(side) & 16) != 0;
    }

    public RedstoneMode redstone() {
        return RedstoneMode.values()[data.get(MachineBlockEntity.DATA_REDSTONE)];
    }

    public boolean hasResource(MachineResource resource) {
        return (data.get(MachineBlockEntity.DATA_RESOURCES) & 1 << resource.ordinal()) != 0;
    }

    public boolean canAutoEject() {
        return (data.get(MachineBlockEntity.DATA_RESOURCES) & 1 << MachineResource.values().length) != 0;
    }

    private int face(RelativeSide side) {
        return data.get(MachineBlockEntity.DATA_FACES + side.ordinal());
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int firstAugment = slots.size() - augments.getSlots();
        if (index < machineSlotCount || index >= firstAugment) {
            if (!moveItemStackTo(stack, machineSlotCount, firstAugment, true)) {
                return ItemStack.EMPTY;
            }
        } else if (AugmentItem.of(stack) != null) {
            if (!moveItemStackTo(stack, firstAugment, slots.size(), false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, 0, machineSlotCount, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        if (stack.getCount() == original.getCount()) {
            return ItemStack.EMPTY;
        }
        slot.onTake(player, stack);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return stillValid(access, player, block);
    }
}
