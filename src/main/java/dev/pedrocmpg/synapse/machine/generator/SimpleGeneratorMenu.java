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

public class SimpleGeneratorMenu extends MachineMenu {
    /** Construtor do cliente: o conteúdo real dos slots e dos dados chega do servidor. */
    public SimpleGeneratorMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new ItemStackHandler(SimpleGeneratorBlockEntity.SLOT_COUNT),
                new SimpleContainerData(SimpleGeneratorBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL);
    }

    public SimpleGeneratorMenu(int containerId, Inventory playerInventory, IItemHandler fuel, ContainerData data,
            ContainerLevelAccess access) {
        super(ModMenus.SIMPLE_GENERATOR.get(), containerId, data, access, ModBlocks.SIMPLE_GENERATOR.get(),
                SimpleGeneratorBlockEntity.SLOT_COUNT, null);
        addSlot(new SlotItemHandler(fuel, SimpleGeneratorBlockEntity.FUEL_SLOT, 80, 53) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return SimpleGeneratorBlockEntity.isFuel(stack);
            }
        });
        addPlayerInventory(playerInventory, 8, 84);
    }

    /** Fração restante de queima, de 0 a 100. */
    public int getBurnPercent() {
        return getExtraData(0);
    }
}
