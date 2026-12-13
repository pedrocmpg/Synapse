package dev.pedrocmpg.synapse.machine.base;

import java.util.List;
import java.util.function.IntSupplier;

import dev.pedrocmpg.synapse.energy.MachineEnergyStorage;
import dev.pedrocmpg.synapse.item.WrenchRemovable;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Base de toda máquina: buffer de energia, inventário, save/load, dados sincronizados com o menu
 * e abertura da GUI. As subclasses implementam só {@link #serverTick} e a validação de itens.
 */
public abstract class MachineBlockEntity extends BlockEntity implements MenuProvider, WrenchRemovable {
    // ContainerData sincroniza como short (16 bits): valores int são divididos em duas metades.
    public static final int DATA_ENERGY_LOW = 0;
    public static final int DATA_ENERGY_HIGH = 1;
    public static final int DATA_CAPACITY_LOW = 2;
    public static final int DATA_CAPACITY_HIGH = 3;
    /** Primeiro índice livre para os dados específicos de cada máquina. */
    public static final int BASE_DATA_COUNT = 4;

    private final MachineEnergyStorage energy;
    private final ItemStackHandler inventory;
    private final IItemHandler automationInventory;
    private final ContainerData dataAccess;

    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slotCount,
            IntSupplier capacity, IntSupplier maxReceive, IntSupplier maxExtract) {
        super(type, pos, state);
        this.energy = new MachineEnergyStorage(capacity, maxReceive, maxExtract, this::setChanged,
                () -> level == null ? 0 : level.getGameTime());
        this.inventory = new ItemStackHandler(slotCount) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return canPlaceItem(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
            }
        };
        this.automationInventory = new AutomationItemHandler(inventory, this::canAutomationExtract);
        this.dataAccess = new ContainerData() {
            @Override
            public int get(int index) {
                int energyStored = energy.getEnergyStored();
                int energyCapacity = energy.getMaxEnergyStored();
                return switch (index) {
                    case DATA_ENERGY_LOW -> energyStored & 0xFFFF;
                    case DATA_ENERGY_HIGH -> energyStored >>> 16;
                    case DATA_CAPACITY_LOW -> energyCapacity & 0xFFFF;
                    case DATA_CAPACITY_HIGH -> energyCapacity >>> 16;
                    default -> getExtraData(index - BASE_DATA_COUNT);
                };
            }

            @Override
            public void set(int index, int value) {
                // Somente leitura: o servidor é a fonte da verdade.
            }

            @Override
            public int getCount() {
                return BASE_DATA_COUNT + getExtraDataCount();
            }
        };
    }

    /** Lógica de tick, chamada somente no servidor. */
    public abstract void serverTick(ServerLevel level, BlockPos pos, BlockState state);

    /** Define quais itens cada slot aceita (usado pelo ItemStackHandler). */
    protected abstract boolean canPlaceItem(int slot, ItemStack stack);

    /** Define o que a automação pode retirar de cada slot. Não afeta o jogador na GUI. */
    protected abstract boolean canAutomationExtract(int slot, ItemStack stack);

    /** Quantidade de valores extras sincronizados com o menu, além dos de energia. */
    protected int getExtraDataCount() {
        return 0;
    }

    /** Valor extra de índice {@code index} (já descontado BASE_DATA_COUNT); precisa caber em 16 bits. */
    protected int getExtraData(int index) {
        return 0;
    }

    public MachineEnergyStorage getEnergyStorage() {
        return energy;
    }

    /** A energia vista por um vizinho. Sem face (consultas de informação) é o próprio buffer. */
    public IEnergyStorage energyCapability(@Nullable Direction side) {
        return side == null ? energy : energy.side(side);
    }

    /** Inventário sem restrição de extração: usado pela GUI e pela lógica da própria máquina. */
    public ItemStackHandler getInventory() {
        return inventory;
    }

    /** Inventário exposto pela capability a blocos vizinhos. */
    public IItemHandler getAutomationInventory() {
        return automationInventory;
    }

    public ContainerData getDataAccess() {
        return dataAccess;
    }

    public void dropContents(Level level, BlockPos pos) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), inventory.getStackInSlot(slot));
        }
    }

    @Override
    public List<ItemStack> wrenchItems() {
        ItemStack stack = new ItemStack(getBlockState().getBlock());
        stack.applyComponents(collectComponents());
        return List.of(stack);
    }

    // O que o item do bloco preserva. A wrench sempre copia; ao quebrar, a loot table só copia com silk touch.
    @Override
    protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        if (energy.getEnergyStored() > 0) {
            components.set(ModDataComponents.ENERGY.get(), energy.getEnergyStored());
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        energy.setEnergy(input.getOrDefault(ModDataComponents.ENERGY.get(), 0));
    }

    @SuppressWarnings("deprecation")
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("energy");
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.putInt("energy", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        energy.setEnergy(tag.getInt("energy"));
    }
}
