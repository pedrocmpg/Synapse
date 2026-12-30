package dev.pedrocmpg.synapse.machine.base;

import java.util.List;
import java.util.Optional;
import java.util.function.IntSupplier;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentEffects;
import dev.pedrocmpg.synapse.augment.AugmentInventory;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.RedstoneMode;
import dev.pedrocmpg.synapse.energy.MachineEnergyStorage;
import dev.pedrocmpg.synapse.item.WrenchRemovable;
import dev.pedrocmpg.synapse.machine.side.MachineConfig;
import dev.pedrocmpg.synapse.machine.side.MachineFace;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.machine.side.RelativeSide;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;

/**
 * Base de toda máquina: buffer de energia, inventário, save/load, dados sincronizados com o menu
 * e abertura da GUI. As subclasses implementam só {@link #serverTick}, os modos aceitos e a validação de itens.
 * Também guarda a configuração das faces ({@link MachineConfig}), o controle por redstone e o auto-eject.
 */
public abstract class MachineBlockEntity extends BlockEntity implements MenuProvider, WrenchRemovable {
    // ContainerData sincroniza como short (16 bits): valores int são divididos em duas metades.
    public static final int DATA_ENERGY_LOW = 0;
    public static final int DATA_ENERGY_HIGH = 1;
    public static final int DATA_CAPACITY_LOW = 2;
    public static final int DATA_CAPACITY_HIGH = 3;
    /** Seis valores, um por {@link RelativeSide}: ver {@link #packFace}. */
    public static final int DATA_FACES = 4;
    public static final int DATA_REDSTONE = DATA_FACES + 6;
    /** Um bit por {@link MachineResource} que a máquina configura, e mais um se ela tem auto-eject. */
    public static final int DATA_RESOURCES = DATA_REDSTONE + 1;
    /** Slots de augment que valem agora. */
    public static final int DATA_AUGMENT_SLOTS = DATA_RESOURCES + 1;
    /** Estresse, em milésimos do limite. */
    public static final int DATA_STRESS = DATA_AUGMENT_SLOTS + 1;
    /** Primeiro índice livre para os dados específicos de cada máquina. */
    public static final int BASE_DATA_COUNT = DATA_STRESS + 1;
    private static final String CONFIG_KEY = "config";
    private static final String AUGMENTS_KEY = "augments";

    private final MachineEnergyStorage energy;
    private final ItemStackHandler inventory;
    private final AugmentInventory augments;
    private final IItemHandler automationInventory;
    private final ContainerData dataAccess;
    private MachineConfig config = MachineConfig.DEFAULT;
    /** Sinal de redstone; vazio até a primeira consulta (ler os vizinhos ao carregar pode carregar chunks). */
    private Boolean powered;
    @SuppressWarnings("unchecked")
    private final BlockCapabilityCache<IItemHandler, Direction>[] itemNeighbours =
            new BlockCapabilityCache[Direction.values().length];

    protected MachineBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state, int slotCount,
            IntSupplier capacity, MachineEnergyStorage.Access energyAccess) {
        super(type, pos, state);
        MachineBlock block = (MachineBlock) state.getBlock();
        this.augments = new AugmentInventory(block.augmentSlots(), block.supportedAugments(),
                this::activeAugmentSlots, this::augmentsChanged);
        this.energy = new MachineEnergyStorage(
                () -> withCapacityAugment(capacity.getAsInt(), augments.count(Augment.CAPACITY)),
                () -> withCapacityAugment(capacity.getAsInt(), augments.installed(Augment.CAPACITY)),
                energyAccess, this::setChanged);
        this.inventory = new ItemStackHandler(slotCount) {
            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return canPlaceItem(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                setChanged();
                inventoryChanged();
            }
        };
        this.automationInventory = new AutomationItemHandler(inventory, this::canAutomationExtract, true);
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
                    case DATA_REDSTONE -> config.redstone().ordinal();
                    case DATA_RESOURCES -> resourceMask();
                    case DATA_AUGMENT_SLOTS -> augments.activeSlots();
                    case DATA_STRESS -> stressPermille();
                    default -> index < DATA_REDSTONE ? packFace(RelativeSide.values()[index - DATA_FACES])
                            : getExtraData(index - BASE_DATA_COUNT);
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

    /** O tick do bloco: o trabalho da máquina e depois o auto-eject. */
    final void tick(ServerLevel level, BlockPos pos, BlockState state) {
        serverTick(level, pos, state);
        autoEject(level, pos);
    }

    /** Lógica de tick, chamada somente no servidor. */
    public abstract void serverTick(ServerLevel level, BlockPos pos, BlockState state);

    /** Define quais itens cada slot aceita (usado pelo ItemStackHandler). */
    protected abstract boolean canPlaceItem(int slot, ItemStack stack);

    /** Define o que a automação pode retirar de cada slot. Não afeta o jogador na GUI. */
    protected abstract boolean canAutomationExtract(int slot, ItemStack stack);

    /** Chamado sempre que o conteúdo de um slot muda. */
    protected void inventoryChanged() {}

    private static int withCapacityAugment(int base, int count) {
        return count == 0 ? base : (int) Math.min(Integer.MAX_VALUE, base * AugmentEffects.capacity(count));
    }

    /** Quantos slots de augment valem agora; os outros guardam o que têm, sem efeito. */
    protected int activeAugmentSlots() {
        return ((MachineBlock) getBlockState().getBlock()).augmentSlots();
    }

    public AugmentInventory augments() {
        return augments;
    }

    private void augmentsChanged() {
        // Sem o Capacity, a energia que não cabe mais se perde.
        energy.setEnergy(energy.getTotalEnergy());
        setChanged();
    }

    /** O estresse mostrado na GUI, em milésimos do limite. */
    protected int stressPermille() {
        return 0;
    }

    /**
     * Os modos que as faces aceitam para um recurso; o primeiro é o padrão. Vazio: a máquina não tem o recurso.
     */
    public abstract List<FaceMode> allowedModes(MachineResource resource);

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

    /**
     * A energia vista por um vizinho, ou {@code null} numa face desligada. Sem face (consultas de informação)
     * é o próprio buffer.
     */
    @Nullable
    public IEnergyStorage energyCapability(@Nullable Direction side) {
        if (side == null) {
            return energy;
        }
        return mode(MachineResource.ENERGY, relative(side)) == FaceMode.DISABLED ? null : energy;
    }

    /** O inventário visto por um vizinho, conforme o modo da face. Sem face, sem restrição de modo. */
    @Nullable
    public IItemHandler itemCapability(@Nullable Direction side) {
        if (side == null) {
            return automationInventory;
        }
        FaceMode mode = mode(MachineResource.ITEMS, relative(side));
        if (mode == FaceMode.DISABLED) {
            return null;
        }
        return new AutomationItemHandler(inventory,
                (slot, stack) -> mode.delivers() && canAutomationExtract(slot, stack), mode.pulls());
    }

    public MachineConfig config() {
        return config;
    }

    public Direction facing() {
        return getBlockState().getValue(MachineBlock.FACING);
    }

    private RelativeSide relative(Direction side) {
        return RelativeSide.of(facing(), side);
    }

    /** O modo em vigor numa face: o escolhido, se a máquina o aceita, ou o padrão dela. */
    public FaceMode mode(MachineResource resource, RelativeSide side) {
        List<FaceMode> allowed = allowedModes(resource);
        if (allowed.isEmpty()) {
            return FaceMode.DISABLED;
        }
        return config.face(side).mode(resource).filter(allowed::contains).orElse(allowed.getFirst());
    }

    /** Se as faces podem ter auto-eject: a máquina entrega itens. */
    public boolean canAutoEject() {
        return allowedModes(MachineResource.ITEMS).stream().anyMatch(FaceMode::delivers);
    }

    /** Passa a face para o próximo modo aceito. */
    public void cycleMode(MachineResource resource, RelativeSide side) {
        List<FaceMode> allowed = allowedModes(resource);
        if (allowed.isEmpty()) {
            return;
        }
        int next = (allowed.indexOf(mode(resource, side)) + 1) % allowed.size();
        // O padrão é guardado como vazio, para uma máquina reconfigurada voltar a empilhar com as novas.
        Optional<FaceMode> mode = next == 0 ? Optional.empty() : Optional.of(allowed.get(next));
        setConfig(config.with(side, config.face(side).withMode(resource, mode)));
    }

    public void toggleAutoEject(RelativeSide side) {
        if (canAutoEject()) {
            MachineFace face = config.face(side);
            setConfig(config.with(side, face.withAutoEject(!face.autoEject())));
        }
    }

    public void cycleRedstone() {
        RedstoneMode[] modes = RedstoneMode.values();
        setConfig(config.withRedstone(modes[(config.redstone().ordinal() + 1) % modes.length]));
    }

    public void setConfig(MachineConfig newConfig) {
        if (newConfig.equals(config)) {
            return;
        }
        config = newConfig;
        setChanged();
        if (level instanceof ServerLevel) {
            // Vizinhos (axons, funis) guardam a capability de cada face; o cliente precisa das cores.
            invalidateCapabilities();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Se o controle por redstone deixa a máquina trabalhar agora. A energia guardada sai de qualquer forma. */
    public boolean redstoneAllows() {
        if (config.redstone() == RedstoneMode.ALWAYS) {
            return true;
        }
        if (powered == null) {
            updatePowered();
        }
        return config.redstone().allows(powered);
    }

    void updatePowered() {
        powered = level != null && level.hasNeighborSignal(worldPosition);
    }

    private void autoEject(ServerLevel level, BlockPos pos) {
        if (config.faces().isEmpty() || !canAutoEject()) {
            return;
        }
        for (RelativeSide side : RelativeSide.values()) {
            if (config.face(side).autoEject() && mode(MachineResource.ITEMS, side).delivers()) {
                eject(level, pos, side.toWorld(facing()));
            }
        }
    }

    /** Empurra para o vizinho de uma face tudo o que está pronto e cabe nele. */
    private void eject(ServerLevel level, BlockPos pos, Direction direction) {
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            ItemStack stored = inventory.getStackInSlot(slot);
            if (stored.isEmpty() || !canAutomationExtract(slot, stored)) {
                continue;
            }
            IItemHandler target = itemNeighbour(level, pos, direction);
            if (target == null) {
                return;
            }
            int fits = stored.getCount()
                    - ItemHandlerHelper.insertItemStacked(target, stored.copy(), true).getCount();
            if (fits <= 0) {
                continue;
            }
            ItemStack taken = inventory.extractItem(slot, fits, false);
            ItemStack left = ItemHandlerHelper.insertItemStacked(target, taken, false);
            if (!left.isEmpty()) {
                // Direto no slot: o isItemValid recusa inserções em slots de saída.
                ItemStack rest = inventory.getStackInSlot(slot);
                inventory.setStackInSlot(slot, left.copyWithCount(left.getCount() + rest.getCount()));
            }
        }
    }

    private IItemHandler itemNeighbour(ServerLevel level, BlockPos pos, Direction direction) {
        int index = direction.ordinal();
        if (itemNeighbours[index] == null) {
            itemNeighbours[index] = BlockCapabilityCache.create(Capabilities.ItemHandler.BLOCK, level,
                    pos.relative(direction), direction.getOpposite());
        }
        return itemNeighbours[index].getCapability();
    }

    /** Modo de itens nos 2 bits baixos, de energia nos 2 seguintes e o auto-eject no quinto. */
    private int packFace(RelativeSide side) {
        return mode(MachineResource.ITEMS, side).ordinal() | mode(MachineResource.ENERGY, side).ordinal() << 2
                | (config.face(side).autoEject() ? 16 : 0);
    }

    private int resourceMask() {
        int mask = canAutoEject() ? 1 << MachineResource.values().length : 0;
        for (MachineResource resource : MachineResource.values()) {
            if (!allowedModes(resource).isEmpty()) {
                mask |= 1 << resource.ordinal();
            }
        }
        return mask;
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
        if (energy.getTotalEnergy() > 0) {
            components.set(ModDataComponents.ENERGY.get(), energy.getTotalEnergy());
        }
        if (!config.equals(MachineConfig.DEFAULT)) {
            components.set(ModDataComponents.MACHINE_CONFIG.get(), config);
        }
        if (!augments.stacks().isEmpty()) {
            components.set(ModDataComponents.AUGMENTS.get(), augments.contents());
        }
    }

    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        // Antes da energia: o Capacity define quanto cabe.
        augments.load(input.getOrDefault(ModDataComponents.AUGMENTS.get(), ItemContainerContents.EMPTY));
        energy.setEnergy(input.getOrDefault(ModDataComponents.ENERGY.get(), 0));
        setConfig(input.getOrDefault(ModDataComponents.MACHINE_CONFIG.get(), MachineConfig.DEFAULT));
    }

    @SuppressWarnings("deprecation")
    @Override
    public void removeComponentsFromTag(CompoundTag tag) {
        tag.remove("energy");
        tag.remove(CONFIG_KEY);
        tag.remove(AUGMENTS_KEY);
    }

    // O cliente só precisa da configuração (cores das faces); o resto chega pelo menu.
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveConfig(tag);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        loadConfig(tag);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
            HolderLookup.Provider registries) {
        loadConfig(packet.getTag());
    }

    private void saveConfig(CompoundTag tag) {
        MachineConfig.CODEC.encodeStart(NbtOps.INSTANCE, config).result()
                .ifPresent(encoded -> tag.put(CONFIG_KEY, encoded));
    }

    private void loadConfig(CompoundTag tag) {
        config = tag.contains(CONFIG_KEY)
                ? MachineConfig.CODEC.parse(NbtOps.INSTANCE, tag.get(CONFIG_KEY)).result().orElse(MachineConfig.DEFAULT)
                : MachineConfig.DEFAULT;
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable(getBlockState().getBlock().getDescriptionId());
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.put("inventory", inventory.serializeNBT(registries));
        tag.put(AUGMENTS_KEY, augments.serializeNBT(registries));
        tag.putInt("energy", energy.getTotalEnergy());
        if (!config.equals(MachineConfig.DEFAULT)) {
            saveConfig(tag);
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        inventory.deserializeNBT(registries, tag.getCompound("inventory"));
        if (tag.contains(AUGMENTS_KEY)) {
            augments.deserializeNBT(registries, tag.getCompound(AUGMENTS_KEY));
        }
        energy.setEnergy(tag.getInt("energy"));
        loadConfig(tag);
    }
}
