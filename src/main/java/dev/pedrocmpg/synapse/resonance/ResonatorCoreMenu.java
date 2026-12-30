package dev.pedrocmpg.synapse.resonance;

import java.util.stream.IntStream;

import dev.pedrocmpg.synapse.augment.AugmentInventory;
import dev.pedrocmpg.synapse.machine.base.MachineMenu;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import dev.pedrocmpg.synapse.registry.ModMenus;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.SlotItemHandler;
import org.jetbrains.annotations.Nullable;

public class ResonatorCoreMenu extends MachineMenu {
    /** Construtor do cliente: o conteúdo real dos slots e dos dados chega do servidor. */
    public ResonatorCoreMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new ItemStackHandler(ResonatorCoreBlockEntity.SLOT_COUNT), null,
                new SimpleContainerData(ResonatorCoreBlockEntity.DATA_COUNT), ContainerLevelAccess.NULL);
    }

    public ResonatorCoreMenu(int containerId, Inventory playerInventory, IItemHandler items,
            @Nullable AugmentInventory augments, ContainerData data, ContainerLevelAccess access) {
        super(ModMenus.RESONATOR_CORE.get(), containerId, data, access, ModBlocks.RESONATOR_CORE.get(),
                ResonatorCoreBlockEntity.SLOT_COUNT, augments);
        Level level = playerInventory.player.level();
        addInput(level, items, ResonatorCoreBlockEntity.BASE_SLOT, 44);
        addInput(level, items, ResonatorCoreBlockEntity.CATALYST_SLOT, 66);
        addSlot(new SlotItemHandler(items, ResonatorCoreBlockEntity.OUTPUT_SLOT, 134, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return false;
            }
        });
        addPlayerInventory(playerInventory, 8, 140);
    }

    private void addInput(Level level, IItemHandler items, int slot, int x) {
        addSlot(new SlotItemHandler(items, slot, x, 35) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return ResonatorCoreBlockEntity.isValidFor(level, slot, stack);
            }
        });
    }

    public ChamberStatus status() {
        return ChamberStatus.values()[getExtraData(ResonatorCoreBlockEntity.EXTRA_STATUS)];
    }

    public int progressPercent() {
        return getExtraData(ResonatorCoreBlockEntity.EXTRA_PERCENT);
    }

    /** Só faz sentido com o status {@link ChamberStatus#TIER_TOO_LOW}. */
    public SynapseTier requiredTier() {
        return SynapseTier.values()[getExtraData(ResonatorCoreBlockEntity.EXTRA_REQUIRED_TIER)];
    }

    /** A estrutura como o servidor a leu, remontada a partir dos dados do menu. */
    public ChamberStructure structure() {
        return new ChamberStructure(IntStream.range(0, ChamberStructure.SIDES.size()).mapToObj(index -> {
            int packed = getExtraData(ResonatorCoreBlockEntity.EXTRA_COLUMNS + index);
            int pylons = packed & 0xF;
            return new ChamberStructure.Column(pylons, pylons == 0 ? null : SynapseTier.values()[packed >> 4]);
        }).toList());
    }
}
