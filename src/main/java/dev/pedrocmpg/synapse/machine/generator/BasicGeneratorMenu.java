package dev.pedrocmpg.synapse.machine.generator;

import dev.pedrocmpg.synapse.machine.base.MachineMenu;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModMenus;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;

public class BasicGeneratorMenu extends MachineMenu {
    /** Construtor do cliente: o conteúdo real dos slots e dos dados chega do servidor. */
    public BasicGeneratorMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new ItemStackHandler(BasicGeneratorBlockEntity.SLOT_COUNT),
                new SimpleContainerData(BasicGeneratorBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL);
    }

    public BasicGeneratorMenu(int containerId, Inventory playerInventory, IItemHandler fuel, ContainerData data,
            ContainerLevelAccess access) {
        super(ModMenus.BASIC_GENERATOR.get(), containerId, data, access, ModBlocks.BASIC_GENERATOR.get(),
                BasicGeneratorBlockEntity.SLOT_COUNT);
        addSlot(new SlotItemHandler(fuel, BasicGeneratorBlockEntity.FUEL_SLOT, 80, 53) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return BasicGeneratorBlockEntity.isFuel(stack);
            }
        });
        addPlayerInventory(playerInventory, 8, 84);
    }

    /** Fração restante de queima, de 0 a 100. */
    public int getBurnPercent() {
        return getExtraData(0);
    }
}
