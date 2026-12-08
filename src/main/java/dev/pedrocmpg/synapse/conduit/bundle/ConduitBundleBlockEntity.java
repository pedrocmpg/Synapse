package dev.pedrocmpg.synapse.conduit.bundle;

import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.energy.EnergyPorts;
import dev.pedrocmpg.synapse.conduit.network.ConduitNetworkManager;
import dev.pedrocmpg.synapse.config.SynapseConfig;
import dev.pedrocmpg.synapse.registry.ModBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * Guarda os conduits do bundle (no máximo um por tipo), salva, sincroniza com o cliente e avisa o
 * {@link ConduitNetworkManager} quando entra ou sai do mundo. As redes não são salvas: são remontadas
 * a partir dos bundles carregados.
 */
public class ConduitBundleBlockEntity extends BlockEntity {
    private static final String CONDUITS_TAG = "conduits";

    private final Map<ConduitKind, ConduitItem> conduits = new EnumMap<>(ConduitKind.class);
    private final EnergyPorts energyPorts = new EnergyPorts(this);

    public ConduitBundleBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.CONDUIT_BUNDLE.get(), pos, state);
    }

    public boolean canAdd(ConduitItem conduit) {
        return !conduits.containsKey(conduit.kind()) && conduits.size() < SynapseConfig.CONDUIT_MAX_PER_BUNDLE.get();
    }

    public void add(ConduitItem conduit) {
        conduits.put(conduit.kind(), conduit);
        setChanged();
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkManager.get(serverLevel).add(conduit.kind(), worldPosition);
            // As capabilities do bundle mudaram: caches dos vizinhos precisam consultar de novo.
            invalidateCapabilities();
            serverLevel.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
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

    /** Capability de energia da face {@code side}; só existe se houver um conduit de energia. */
    public IEnergyStorage energyCapability(Direction side) {
        return side != null && conduits.containsKey(ConduitKind.ENERGY) ? energyPorts.input(side) : null;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkManager manager = ConduitNetworkManager.get(serverLevel);
            conduits.keySet().forEach(kind -> manager.add(kind, worldPosition));
        }
    }

    /** Chamado tanto ao quebrar quanto ao descarregar o chunk: nos dois casos o nó sai da rede. */
    @Override
    public void setRemoved() {
        super.setRemoved();
        if (level instanceof ServerLevel serverLevel) {
            ConduitNetworkManager manager = ConduitNetworkManager.get(serverLevel);
            conduits.keySet().forEach(kind -> manager.remove(kind, worldPosition));
        }
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ListTag list = new ListTag();
        conduits.values().forEach(conduit ->
                list.add(StringTag.valueOf(BuiltInRegistries.ITEM.getKey(conduit).toString())));
        tag.put(CONDUITS_TAG, list);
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
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveCustomOnly(registries);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
