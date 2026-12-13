package dev.pedrocmpg.synapse.conduit.bundle;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.FaceConfig;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.SideConfig;
import dev.pedrocmpg.synapse.conduit.energy.EnergyPorts;
import dev.pedrocmpg.synapse.conduit.item.ItemPorts;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetworkManager;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.item.WrenchRemovable;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Guarda os conduits do bundle (no máximo um por tipo), salva, sincroniza com o cliente e avisa o
 * {@link ConduitNetworkManager} quando entra ou sai do mundo. As redes não são salvas: são remontadas
 * a partir dos bundles carregados. As faces com braço são calculadas no servidor e só vão para o cliente.
 */
public class ConduitBundleBlockEntity extends BlockEntity implements WrenchRemovable {
    public static final ModelProperty<BundleLayout> LAYOUT = new ModelProperty<>();
    private static final String CONDUITS_TAG = "conduits";
    private static final String CONNECTIONS_TAG = "connections";
    private static final String SIDES_TAG = "sides";
    private static final String RECEPTORS_TAG = "receptors";

    private final Map<ConduitKind, ConduitItem> conduits = new EnumMap<>(ConduitKind.class);
    private final EnergyPorts energyPorts = new EnergyPorts(this);
    private final ItemPorts itemPorts = new ItemPorts(this);
    /** Os Receptors das faces: são inventário, então não viajam com a configuração das faces. */
    private final Map<ConduitKind, Map<Direction, ItemStack>> receptors = new EnumMap<>(ConduitKind.class);
    private boolean powered;
    private final Map<ConduitKind, Integer> connections = new EnumMap<>(ConduitKind.class);
    private final Map<ConduitKind, SideConfig> sides = new EnumMap<>(ConduitKind.class);
    private BundleLayout layout;

    public ConduitBundleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONDUIT_BUNDLE.get(), pos, state);
    }

    /** Aceita um tipo novo, se couber, ou outro tier de um tipo que já está aqui (que é substituído). */
    public boolean canAdd(ConduitItem conduit) {
        ConduitItem current = conduits.get(conduit.kind());
        return current == null
                ? conduits.size() < SynapseConfig.CONDUIT_MAX_PER_BUNDLE.get()
                : current.tier() != conduit.tier();
    }

    public void add(ConduitItem conduit) {
        add(conduit, SideConfig.DEFAULT);
    }

    /** @param config configuração das faces que o item trazia */
    public void add(ConduitItem conduit, SideConfig config) {
        conduits.put(conduit.kind(), conduit);
        sides.put(conduit.kind(), config);
        changed(conduit.kind());
    }

    public FaceConfig face(ConduitKind kind, Direction side) {
        return sideConfig(kind).face(side);
    }

    public SideConfig sideConfig(ConduitKind kind) {
        return sides.getOrDefault(kind, SideConfig.DEFAULT);
    }

    /** Muda uma face só deste bundle. Para ligar ou desligar dois conduits, use {@link #setConnected}. */
    public void setFace(ConduitKind kind, Direction side, FaceConfig config) {
        sides.put(kind, sides.getOrDefault(kind, SideConfig.DEFAULT).with(side, config));
        changed(kind);
    }

    /** Se a face leva a outro bundle com um conduit do mesmo tipo. */
    public boolean isLink(ConduitKind kind, Direction side) {
        return linked(kind, side) != null;
    }

    /** Se nada nesta conexão (daqui ou do outro conduit) está desabilitado. */
    public boolean isConnected(ConduitKind kind, Direction side) {
        ConduitBundleBlockEntity other = linked(kind, side);
        return !face(kind, side).disabled() && (other == null || !other.face(kind, side.getOpposite()).disabled());
    }

    /** Liga ou desliga a conexão. Entre dois conduits, os dois lados mudam juntos. */
    public void setConnected(ConduitKind kind, Direction side, boolean connected) {
        setEnabled(kind, side, connected);
        ConduitBundleBlockEntity other = linked(kind, side);
        if (other != null) {
            other.setEnabled(kind, side.getOpposite(), connected);
        }
    }

    // Reabilitar volta ao automático; um modo escolhido que já estava ativo fica como está.
    private void setEnabled(ConduitKind kind, Direction side, boolean enabled) {
        FaceConfig face = face(kind, side);
        if (face.disabled() == enabled) {
            setFace(kind, side, face.withMode(enabled ? Optional.empty() : Optional.of(FaceMode.DISABLED)));
        }
    }

    /** O bundle vizinho com um conduit do mesmo tipo e tier, ou {@code null}. */
    private ConduitBundleBlockEntity linked(ConduitKind kind, Direction side) {
        ConduitItem own = conduits.get(kind);
        // Sem isLoaded, o getBlockEntity carregaria o chunk vizinho (na borda da distância de renderização).
        return own != null && level != null && level.isLoaded(worldPosition.relative(side))
                && level.getBlockEntity(worldPosition.relative(side)) instanceof ConduitBundleBlockEntity other
                && other.conduits.get(kind) != null && other.conduits.get(kind).tier() == own.tier() ? other : null;
    }

    private void changed(ConduitKind kind) {
        layout = null;
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkManager manager = ConduitNetworkManager.get(serverLevel);
            register(manager, kind);
            manager.queueRefresh(worldPosition);
            queueNeighbourRefresh(manager);
            // As capabilities do bundle podem ter mudado: caches dos vizinhos precisam consultar de novo.
            invalidateCapabilities();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    private void register(ConduitNetworkManager manager, ConduitKind kind) {
        manager.add(kind, worldPosition, sides.getOrDefault(kind, SideConfig.DEFAULT).disabledMask(),
                conduits.get(kind).tier());
    }

    /** O modo que a face tem de fato, com o automático já resolvido. */
    public FaceMode effectiveMode(ServerLevel serverLevel, ConduitKind kind, Direction side) {
        return switch (kind) {
            case ENERGY -> energyPorts.mode(serverLevel, side);
            case ITEM -> itemPorts.mode(side);
        };
    }

    /** O conduit deste tipo, ou {@code null}. */
    public ConduitItem conduit(ConduitKind kind) {
        return conduits.get(kind);
    }

    public Collection<ConduitItem> conduits() {
        return Collections.unmodifiableCollection(conduits.values());
    }

    public EnergyPorts energyPorts() {
        return energyPorts;
    }

    public ItemPorts itemPorts() {
        return itemPorts;
    }

    /** O Receptor da face, ou o item vazio. */
    public ItemStack receptor(ConduitKind kind, Direction side) {
        return receptors.getOrDefault(kind, Map.of()).getOrDefault(side, ItemStack.EMPTY);
    }

    public void setReceptor(ConduitKind kind, Direction side, ItemStack receptor) {
        setReceptorSilently(kind, side, receptor);
        setChanged();
    }

    private void setReceptorSilently(ConduitKind kind, Direction side, ItemStack receptor) {
        Map<Direction, ItemStack> faces = receptors.computeIfAbsent(kind, key -> new EnumMap<>(Direction.class));
        if (receptor.isEmpty()) {
            faces.remove(side);
        } else {
            faces.put(side, receptor);
        }
    }

    /** Se há sinal de redstone em volta; atualizado quando um vizinho muda. */
    public boolean isPowered() {
        return powered;
    }

    public void updatePowered() {
        if (level != null) {
            powered = level.hasNeighborSignal(worldPosition);
        }
    }

    /** Os Receptors de todas as faces, que caem no chão quando o conduit sai do bundle sem levá-los. */
    public List<ItemStack> receptorItems(ConduitKind kind) {
        return List.copyOf(receptors.getOrDefault(kind, Map.of()).values());
    }

    /**
     * Tira um conduit do bundle e devolve o item dele, com a configuração das faces, e os Receptors.
     *
     * @return os itens, ou vazio se o bundle não tem esse tipo
     */
    public List<ItemStack> removeConduit(ConduitKind kind) {
        ConduitItem conduit = conduits.remove(kind);
        if (conduit == null) {
            return List.of();
        }
        List<ItemStack> items = new java.util.ArrayList<>();
        ItemStack stack = new ItemStack(conduit);
        SideConfig config = sides.remove(kind);
        if (config != null && !config.isDefault()) {
            stack.set(ModDataComponents.SIDE_CONFIG.get(), config);
        }
        items.add(stack);
        items.addAll(receptorItems(kind));
        receptors.remove(kind);
        connections.remove(kind);
        layout = null;
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkManager manager = ConduitNetworkManager.get(serverLevel);
            manager.remove(kind, worldPosition);
            manager.queueRefresh(worldPosition);
            queueNeighbourRefresh(manager);
            invalidateCapabilities();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
        return items;
    }

    /** Um bundle vizinho só sabe que ganhou ou perdeu um braço se alguém avisar: não há capability de itens. */
    private void queueNeighbourRefresh(ConduitNetworkManager manager) {
        for (Direction direction : Direction.values()) {
            manager.queueRefresh(worldPosition.relative(direction));
        }
    }

    /** Capability de energia da face {@code side}; só existe se houver um conduit de energia. */
    public IEnergyStorage energyCapability(Direction side) {
        return side != null && conduits.containsKey(ConduitKind.ENERGY) && !face(ConduitKind.ENERGY, side).disabled()
                ? energyPorts.input(side) : null;
    }

    /** O que o bundle mostra, usado pelo modelo e pela caixa de seleção. */
    public BundleLayout layout() {
        if (layout == null) {
            layout = new BundleLayout(conduits.entrySet().stream()
                    .map(entry -> new BundleLayout.Segment(entry.getValue(),
                            connections.getOrDefault(entry.getKey(), 0)))
                    .toList());
        }
        return layout;
    }

    @Override
    public ModelData getModelData() {
        return ModelData.of(LAYOUT, layout());
    }

    /** Recalcula as faces com braço e, se mudaram, avisa o cliente. */
    public void refreshConnections(ServerLevel serverLevel) {
        // Aqui, e não no onLoad: ler os vizinhos durante o carregamento do chunk pode carregar o chunk ao lado.
        if (serverLevel.isAreaLoaded(worldPosition, 1)) {
            updatePowered();
        }
        boolean changed = false;
        for (ConduitKind kind : conduits.keySet()) {
            Integer mask = switch (kind) {
                case ENERGY -> energyPorts.connections(serverLevel);
                case ITEM -> itemPorts.connections(serverLevel);
            };
            changed |= !mask.equals(connections.put(kind, mask));
        }
        if (changed) {
            layout = null;
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** O conduit e a face apontados por um clique, se ele acertou algum. */
    public Optional<BundleLayout.Target> targetAt(BlockHitResult hit) {
        Vec3 local = hit.getLocation().subtract(Vec3.atLowerCornerOf(worldPosition)).scale(16);
        return layout().targetAt(local, hit.getDirection());
    }

    @Override
    public List<ItemStack> wrenchItems() {
        List<ItemStack> items = new java.util.ArrayList<>(conduitItems(true));
        conduits.keySet().forEach(kind -> items.addAll(receptorItems(kind)));
        return items;
    }

    /** @param keepConfig se os itens levam a configuração das faces (wrench e silk touch) */
    public List<ItemStack> conduitItems(boolean keepConfig) {
        return conduits.entrySet().stream().map(entry -> {
            ItemStack stack = new ItemStack(entry.getValue());
            SideConfig config = sides.getOrDefault(entry.getKey(), SideConfig.DEFAULT);
            if (keepConfig && !config.isDefault()) {
                stack.set(ModDataComponents.SIDE_CONFIG.get(), config);
            }
            return stack;
        }).toList();
    }

    // A configuração do item é aplicada pelo ConduitItem. Ler aqui evita que o vanilla guarde uma segunda
    // cópia do componente no block entity.
    @Override
    protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        input.get(ModDataComponents.SIDE_CONFIG.get());
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkManager manager = ConduitNetworkManager.get(serverLevel);
            conduits.keySet().forEach(kind -> register(manager, kind));
            manager.queueRefresh(worldPosition);
            queueNeighbourRefresh(manager);
        }
    }

    /** Chamado tanto ao quebrar quanto ao descarregar o chunk: nos dois casos o nó sai da rede. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkManager manager = ConduitNetworkManager.get(serverLevel);
            conduits.keySet().forEach(kind -> manager.remove(kind, worldPosition));
            queueNeighbourRefresh(manager);
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        conduits.values().forEach(conduit ->
                list.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(conduit).toString())));
        tag.put(CONDUITS_TAG, list);
        CompoundTag sidesTag = new CompoundTag();
        sides.forEach((kind, config) -> sidesTag.put(kind.name(),
                SideConfig.CODEC.encodeStart(NbtOps.INSTANCE, config).getOrThrow()));
        tag.put(SIDES_TAG, sidesTag);
        CompoundTag receptorsTag = new CompoundTag();
        receptors.forEach((kind, faces) -> {
            CompoundTag kindTag = new CompoundTag();
            faces.forEach((side, stack) -> kindTag.put(side.getSerializedName(), stack.save(registries)));
            receptorsTag.put(kind.name(), kindTag);
        });
        tag.put(RECEPTORS_TAG, receptorsTag);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        conduits.clear();
        for (Tag entry : tag.getList(CONDUITS_TAG, Tag.TAG_STRING)) {
            ResourceLocation id = ResourceLocation.tryParse(entry.getAsString());
            if (id != null && BuiltInRegistries.ITEM.get(id) instanceof ConduitItem conduit) {
                conduits.put(conduit.kind(), conduit);
            }
        }
        sides.clear();
        CompoundTag sidesTag = tag.getCompound(SIDES_TAG);
        for (ConduitKind kind : conduits.keySet()) {
            if (sidesTag.contains(kind.name())) {
                SideConfig.CODEC.parse(NbtOps.INSTANCE, sidesTag.get(kind.name()))
                        .resultOrPartial(Synapse.LOGGER::error)
                        .ifPresent(config -> sides.put(kind, config));
            }
        }
        receptors.clear();
        CompoundTag receptorsTag = tag.getCompound(RECEPTORS_TAG);
        for (ConduitKind kind : conduits.keySet()) {
            CompoundTag kindTag = receptorsTag.getCompound(kind.name());
            for (Direction side : Direction.values()) {
                if (kindTag.contains(side.getSerializedName())) {
                    ItemStack.parse(registries, kindTag.get(side.getSerializedName()))
                            .ifPresent(stack -> setReceptorSilently(kind, side, stack));
                }
            }
        }
        CompoundTag masks = tag.getCompound(CONNECTIONS_TAG);
        connections.clear();
        if (tag.contains(CONNECTIONS_TAG)) {
            conduits.keySet().forEach(kind -> connections.put(kind, (int) masks.getByte(kind.name())));
        }
        layout = null;
        if (level != null && level.isClientSide) {
            requestModelDataUpdate();
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        CompoundTag masks = new CompoundTag();
        connections.forEach((kind, mask) -> masks.putByte(kind.name(), mask.byteValue()));
        tag.put(CONNECTIONS_TAG, masks);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
