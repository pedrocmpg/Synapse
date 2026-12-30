package dev.pedrocmpg.synapse.machine.generator;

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
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

/** Menu dos geradores com tier. Só o Engram Burner tem slot (o dos frascos). */
public class GeneratorMenu extends MachineMenu {
    private final GeneratorType type;

    /** Construtor do cliente. */
    public GeneratorMenu(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, playerInventory, buffer.readEnum(GeneratorType.class), buffer.readEnum(SynapseTier.class));
    }

    private GeneratorMenu(int containerId, Inventory playerInventory, GeneratorType type, SynapseTier tier) {
        this(containerId, playerInventory, type, new ItemStackHandler(slotCount(type)), null,
                new SimpleContainerData(GeneratorBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL,
                ModBlocks.GENERATORS.get(type).get(tier).get());
    }

    GeneratorMenu(int containerId, Inventory playerInventory, GeneratorType type, IItemHandler items,
            @Nullable AugmentInventory augments, ContainerData data, ContainerLevelAccess access, MachineBlock block) {
        super(ModMenus.GENERATOR.get(), containerId, data, access, block, slotCount(type), augments);
        this.type = type;
        if (type == GeneratorType.ENGRAM_BURNER) {
            addSlot(new SlotItemHandler(items, EngramBurnerBlockEntity.BOTTLE_SLOT, 80, 53) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return EngramBurnerBlockEntity.isExperienceBottle(stack);
                }
            });
        }
        addPlayerInventory(playerInventory, 8, 84);
    }

    private static int slotCount(GeneratorType type) {
        return type == GeneratorType.ENGRAM_BURNER ? EngramBurnerBlockEntity.SLOT_COUNT : 0;
    }

    public GeneratorType generatorType() {
        return type;
    }

    /** FE/t médios do último segundo. */
    public int getRate() {
        int low = getExtraData(GeneratorBlockEntity.DATA_RATE_LOW - GeneratorBlockEntity.BASE_DATA_COUNT);
        int high = getExtraData(GeneratorBlockEntity.DATA_RATE_HIGH - GeneratorBlockEntity.BASE_DATA_COUNT);
        return ((high & 0xFFFF) << 16) | (low & 0xFFFF);
    }

    public int getInfo() {
        return getExtraData(GeneratorBlockEntity.DATA_INFO - GeneratorBlockEntity.BASE_DATA_COUNT);
    }
}
