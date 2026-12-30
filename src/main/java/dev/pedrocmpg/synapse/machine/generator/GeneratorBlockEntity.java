package dev.pedrocmpg.synapse.machine.generator;

import java.util.List;

import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.energy.EnergyTransfer;
import dev.pedrocmpg.synapse.energy.MachineEnergyStorage;
import dev.pedrocmpg.synapse.machine.base.MachineBlock;
import dev.pedrocmpg.synapse.machine.base.MachineBlockEntity;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Base dos geradores com tier. Cada um descobre a energia que tem a gerar ({@link #work}) e a entrega a
 * {@link #addPending}; daqui ela vai para o buffer, respeitando o limite por tick, e dele para os vizinhos.
 * O tier multiplica buffer, limite e rendimento; alcances e dano não mudam.
 */
public abstract class GeneratorBlockEntity extends MachineBlockEntity {
    public static final int DATA_RATE_LOW = BASE_DATA_COUNT;
    public static final int DATA_RATE_HIGH = BASE_DATA_COUNT + 1;
    /** Um número próprio de cada gerador, mostrado na GUI. */
    public static final int DATA_INFO = BASE_DATA_COUNT + 2;
    public static final int DATA_COUNT = BASE_DATA_COUNT + 3;

    private static final int RATE_WINDOW = 20;
    /** Evita que o bloco pisque entre uma entrada de energia e outra. */
    private static final int LIT_COOLDOWN = 30;

    private final GeneratorType type;
    private final SynapseTier tier;
    private EnergyTransfer energyTransfer;
    /** Energia já obtida que ainda não entrou no buffer. */
    private long pending;
    private long generatedInWindow;
    private int rate;
    private int litTicks;

    protected GeneratorBlockEntity(BlockEntityType<?> blockEntityType, BlockPos pos, BlockState state,
            int slotCount) {
        super(blockEntityType, pos, state, slotCount,
                () -> block(state).tier().scaleCapacity(SynapseConfig.generatorCapacity(block(state).generatorType())),
                MachineEnergyStorage.Access.PROVIDES);
        this.type = block(state).generatorType();
        this.tier = block(state).tier();
    }

    private static GeneratorBlock block(BlockState state) {
        return (GeneratorBlock) state.getBlock();
    }

    public SynapseTier tier() {
        return tier;
    }

    /** O trabalho próprio do gerador neste tick. */
    protected abstract void work(ServerLevel level, BlockPos pos, BlockState state);

    /** Quanto de {@link #pending()} pode virar energia por tick. */
    protected long releaseLimit() {
        return Long.MAX_VALUE;
    }

    protected abstract int info();

    protected final long pending() {
        return pending;
    }

    protected final void addPending(long energy) {
        setPending(pending + Math.max(0, energy));
    }

    protected final void setPending(long energy) {
        pending = energy;
        setChanged();
    }

    /** Se vale a pena buscar mais entrada: com o buffer cheio, o gerador não consome nada. */
    protected final boolean hasRoom() {
        return getEnergyStorage().getFreeSpace() > 0;
    }

    @Override
    public void serverTick(ServerLevel level, BlockPos pos, BlockState state) {
        boolean allowed = redstoneAllows();
        if (allowed) {
            work(level, pos, state);
        }

        int made = 0;
        if (allowed && pending > 0) {
            made = getEnergyStorage().generate((int) Math.min(Integer.MAX_VALUE, Math.min(pending, releaseLimit())));
            pending -= made;
        }
        generatedInWindow += made;
        if (level.getGameTime() % RATE_WINDOW == 0) {
            rate = (int) Math.min(Integer.MAX_VALUE, generatedInWindow / RATE_WINDOW);
            generatedInWindow = 0;
        }

        if (getEnergyStorage().getEnergyStored() > 0) {
            if (energyTransfer == null) {
                energyTransfer = new EnergyTransfer(level, pos);
            }
            energyTransfer.push(this::energyCapability);
        }

        litTicks = !allowed ? 0 : made > 0 ? LIT_COOLDOWN : Math.max(0, litTicks - 1);
        boolean lit = litTicks > 0;
        if (lit != state.getValue(MachineBlock.LIT)) {
            level.setBlock(pos, state.setValue(MachineBlock.LIT, lit), Block.UPDATE_ALL);
        }
    }

    @Override
    public List<FaceMode> allowedModes(MachineResource resource) {
        return resource == MachineResource.ENERGY ? List.of(FaceMode.OUTPUT, FaceMode.DISABLED) : List.of();
    }

    @Override
    protected boolean canPlaceItem(int slot, net.minecraft.world.item.ItemStack stack) {
        return false;
    }

    @Override
    protected boolean canAutomationExtract(int slot, net.minecraft.world.item.ItemStack stack) {
        return false;
    }

    @Override
    protected int getExtraDataCount() {
        return DATA_COUNT - BASE_DATA_COUNT;
    }

    @Override
    protected int getExtraData(int index) {
        return switch (index + BASE_DATA_COUNT) {
            case DATA_RATE_LOW -> rate & 0xFFFF;
            case DATA_RATE_HIGH -> rate >>> 16;
            case DATA_INFO -> Math.min(Short.MAX_VALUE, info());
            default -> 0;
        };
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putLong("pending", pending);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        pending = tag.getLong("pending");
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new GeneratorMenu(containerId, playerInventory, type, getInventory(), augments(), getDataAccess(),
                ContainerLevelAccess.create(level, worldPosition), block(getBlockState()));
    }

    @Override
    public void writeClientSideData(AbstractContainerMenu menu, RegistryFriendlyByteBuf buffer) {
        buffer.writeEnum(type);
        buffer.writeEnum(tier);
    }
}
