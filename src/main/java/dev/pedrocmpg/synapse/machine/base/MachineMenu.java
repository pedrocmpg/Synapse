package dev.pedrocmpg.synapse.machine.base;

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

/**
 * Menu genérico de máquina. As subclasses adicionam seus slots primeiro (índices 0..n-1) e depois chamam
 * {@link #addPlayerInventory}. A energia chega em duas metades de 16 bits (ver {@link MachineBlockEntity}).
 * A aba de faces edita a máquina pelos botões do {@code clickMenuButton} do vanilla.
 */
public abstract class MachineMenu extends AbstractContainerMenu {
    private static final int SIDES = RelativeSide.values().length;
    private static final int FIRST_EJECT_BUTTON = MachineResource.values().length * SIDES;
    public static final int REDSTONE_BUTTON = FIRST_EJECT_BUTTON + SIDES;

    private final ContainerData data;
    private final ContainerLevelAccess access;
    private final Block block;
    private final int machineSlotCount;

    protected MachineMenu(MenuType<?> type, int containerId, ContainerData data, ContainerLevelAccess access,
            Block block, int machineSlotCount) {
        super(type, containerId);
        checkContainerDataCount(data, MachineBlockEntity.BASE_DATA_COUNT);
        this.data = data;
        this.access = access;
        this.block = block;
        this.machineSlotCount = machineSlotCount;
        addDataSlots(data);
    }

    protected void addPlayerInventory(Inventory inventory, int x, int y) {
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, x + col * 18, y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, x + col * 18, y + 58));
        }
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
        if (index < machineSlotCount) {
            if (!moveItemStackTo(stack, machineSlotCount, slots.size(), true)) {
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
