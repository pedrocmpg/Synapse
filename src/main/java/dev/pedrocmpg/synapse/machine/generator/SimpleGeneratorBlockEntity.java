package dev.pedrocmpg.synapse.machine.generator;

import java.util.List;

import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.energy.EnergyTransfer;
import dev.pedrocmpg.synapse.energy.MachineEnergyStorage;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;

/** Gerador simples: queima combustível (burn time do vanilla) e produz FE, empurrando para os vizinhos. */
public class SimpleGeneratorBlockEntity extends MachineBlockEntity {
    public static final int FUEL_SLOT = 0;
    public static final int SLOT_COUNT = 1;

    /** Fração restante de queima, em 0..100. Percentual porque o burn time de outros mods pode passar de 16 bits. */
    public static final int DATA_BURN_PERCENT = BASE_DATA_COUNT;
    public static final int DATA_COUNT = BASE_DATA_COUNT + 1;

    private int burnTime;
    private int burnDuration;
    // Criado no primeiro tick do servidor, pois precisa do ServerLevel.
    private EnergyTransfer energyTransfer;

    public SimpleGeneratorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SIMPLE_GENERATOR.get(), pos, state, SLOT_COUNT,
                SynapseConfig.GENERATOR_CAPACITY, MachineEnergyStorage.Access.PROVIDES);
    }

    /** Também usado pelo menu, para que cliente e servidor concordem sobre o que cabe no slot. */
    public static boolean isFuel(ItemStack stack) {
        return stack.getBurnTime(RecipeType.SMELTING) > 0;
    }

    /** Both por padrão: entra combustível e sai o que sobra dele (a automação nunca retira combustível). */
    @Override
    public List<FaceMode> allowedModes(MachineResource resource) {
        return resource == MachineResource.ITEMS
                ? List.of(FaceMode.BOTH, FaceMode.INPUT, FaceMode.OUTPUT, FaceMode.DISABLED)
                : List.of(FaceMode.OUTPUT, FaceMode.DISABLED);
    }

    @Override
    protected boolean canPlaceItem(int slot, ItemStack stack) {
        return slot == FUEL_SLOT && isFuel(stack);
    }

    /** A automação só retira o que não é combustível (ex.: balde vazio). */
    @Override
    protected boolean canAutomationExtract(int slot, ItemStack stack) {
        return !isFuel(stack);
    }

    @Override
    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        boolean allowed = redstoneAllows();

        // Só queima quando a produção inteira do tick cabe no buffer; senão a queima (e o burnTime) pausa.
        int energyPerTick = SynapseConfig.GENERATOR_FE_PER_TICK.get();
        if (allowed && getEnergyStorage().getFreeSpace() >= energyPerTick) {
            if (burnTime <= 0) {
                ignite(level, pos);
            }
            if (burnTime > 0) {
                getEnergyStorage().generate(energyPerTick);
                burnTime--;
            }
        }

        if (energyTransfer == null) {
            energyTransfer = new EnergyTransfer(level, pos);
        }
        energyTransfer.push(this::energyCapability);

        boolean lit = allowed && burnTime > 0;
        if (lit != state.getValue(MachineBlock.LIT)) {
            level.setBlock(pos, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_ALL);
            setChanged();
        }
    }

    private void ignite(ServerLevel level, BlockPos pos) {
        ItemStackHandler inventory = getInventory();
        ItemStack fuel = inventory.getStackInSlot(FUEL_SLOT);
        int fuelTime = fuel.getBurnTime(RecipeType.SMELTING);
        if (fuelTime <= 0) {
            return;
        }
        // Lido antes de consumir: balde de lava devolve balde vazio, por exemplo.
        ItemStack remainder = fuel.getCraftingRemainingItem();
        inventory.extractItem(FUEL_SLOT, 1, false);
        if (!remainder.isEmpty()) {
            if (inventory.getStackInSlot(FUEL_SLOT).isEmpty()) {
                inventory.setStackInSlot(FUEL_SLOT, remainder);
            } else {
                // O slot ainda tem combustível empilhado: o resto não cabe, então cai no mundo.
                Containers.dropItemStack(level, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, remainder);
            }
        }
        burnTime = fuelTime;
        burnDuration = fuelTime;
    }

    @Override
    protected int getExtraDataCount() {
        return DATA_COUNT - BASE_DATA_COUNT;
    }

    @Override
    protected int getExtraData(int index) {
        if (burnTime <= 0 || burnDuration <= 0) {
            return 0;
        }
        // Arredonda para cima: enquanto estiver queimando, o indicador nunca mostra 0.
        return (int) Math.min(100L, ((long) burnTime * 100 + burnDuration - 1) / burnDuration);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("burnTime", burnTime);
        tag.putInt("burnDuration", burnDuration);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        burnTime = tag.getInt("burnTime");
        burnDuration = tag.getInt("burnDuration");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new SimpleGeneratorMenu(containerId, playerInventory, getInventory(), getDataAccess(),
                ContainerLevelAccess.create(level, worldPosition));
    }
}
