package dev.pedrocmpg.synapse.conduit.gui;

import java.util.Optional;

import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.FaceConfig;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.registry.ModMenus;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

/**
 * Configuração de uma face de um conduit. Sem slots: o estado chega por {@link ContainerData} e os botões
 * usam o {@code clickMenuButton} do vanilla. Numa ligação entre dois conduits só há ligar e desligar.
 */
public class ConduitFaceMenu extends AbstractContainerMenu {
    public static final String TITLE_KEY = "gui.synapse.face_title";
    /** Ids de botão: primeiro um por modo, depois um por canal. */
    private static final int FIRST_CHANNEL_BUTTON = FaceMode.values().length;

    private static final int DATA_MODE = 0;
    private static final int DATA_CHANNEL = 1;
    private static final int DATA_LINK = 2;
    private static final int DATA_AUTOMATIC = 3;
    private static final int DATA_COUNT = 4;

    private final BlockPos pos;
    private final ConduitKind kind;
    private final Direction side;
    private final SynapseTier tier;
    private final ContainerData data;

    /** Construtor do cliente. */
    public ConduitFaceMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, buffer.readBlockPos(), buffer.readEnum(ConduitKind.class), buffer.readEnum(Direction.class),
                buffer.readEnum(SynapseTier.class), new SimpleContainerData(DATA_COUNT));
    }

    /** Construtor do servidor. */
    public ConduitFaceMenu(int containerId, ConduitBundleBlockEntity bundle, ConduitKind kind, Direction side) {
        this(containerId, bundle.getBlockPos(), kind, side, bundle.conduit(kind).tier(),
                serverData(bundle, kind, side));
    }

    private ConduitFaceMenu(int containerId, BlockPos pos, ConduitKind kind, Direction side, SynapseTier tier,
            ContainerData data) {
        super(ModMenus.CONDUIT_FACE.get(), containerId);
        this.pos = pos;
        this.kind = kind;
        this.side = side;
        this.tier = tier;
        this.data = data;
        addDataSlots(data);
    }

    public static void open(ServerPlayer player, ConduitBundleBlockEntity bundle, ConduitItem conduit, Direction side) {
        Component title = Component.translatable(TITLE_KEY, conduit.getDescription(),
                Component.translatable(directionKey(side)));
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new ConduitFaceMenu(id, bundle, conduit.kind(), side), title), buffer -> {
                    buffer.writeBlockPos(bundle.getBlockPos());
                    buffer.writeEnum(conduit.kind());
                    buffer.writeEnum(side);
                    buffer.writeEnum(conduit.tier());
                });
    }

    public static String directionKey(Direction side) {
        return "gui.synapse.direction." + side.getSerializedName();
    }

    private static ContainerData serverData(ConduitBundleBlockEntity bundle, ConduitKind kind, Direction side) {
        return new ContainerData() {
            @Override
            public int get(int index) {
                if (bundle.conduit(kind) == null || !(bundle.getLevel() instanceof ServerLevel level)) {
                    return 0;
                }
                boolean link = bundle.isLink(kind, side);
                return switch (index) {
                    // Numa ligação, "ambos" quer dizer apenas conectado.
                    case DATA_MODE -> (link
                            ? bundle.isConnected(kind, side) ? FaceMode.BOTH : FaceMode.DISABLED
                            : bundle.effectiveMode(level, kind, side)).ordinal();
                    case DATA_CHANNEL -> bundle.face(kind, side).channel().ordinal();
                    case DATA_LINK -> link ? 1 : 0;
                    case DATA_AUTOMATIC -> bundle.face(kind, side).mode().isEmpty() ? 1 : 0;
                    default -> 0;
                };
            }

            @Override
            public void set(int index, int value) {
                // Somente leitura: o servidor é a fonte da verdade.
            }

            @Override
            public int getCount() {
                return DATA_COUNT;
            }
        };
    }

    public static int modeButton(FaceMode mode) {
        return mode.ordinal();
    }

    public static int channelButton(DyeColor channel) {
        return FIRST_CHANNEL_BUTTON + channel.ordinal();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= FIRST_CHANNEL_BUTTON + DyeColor.values().length
                || !(player.level().getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle)
                || bundle.conduit(kind) == null) {
            return false;
        }
        FaceConfig face = bundle.face(kind, side);
        if (id >= FIRST_CHANNEL_BUTTON) {
            bundle.setFace(kind, side, face.withChannel(DyeColor.values()[id - FIRST_CHANNEL_BUTTON]));
        } else if (bundle.isLink(kind, side)) {
            bundle.setConnected(kind, side, FaceMode.values()[id] != FaceMode.DISABLED);
        } else {
            bundle.setFace(kind, side, face.withMode(Optional.of(FaceMode.values()[id])));
        }
        return true;
    }

    public FaceMode mode() {
        return FaceMode.values()[data.get(DATA_MODE)];
    }

    public DyeColor channel() {
        return DyeColor.values()[data.get(DATA_CHANNEL)];
    }

    /** A face liga este conduit a outro. */
    public boolean isLink() {
        return data.get(DATA_LINK) != 0;
    }

    /** Nenhum modo foi escolhido: o mostrado é o que o vizinho pede. */
    public boolean isAutomatic() {
        return data.get(DATA_AUTOMATIC) != 0;
    }

    public SynapseTier tier() {
        return tier;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle
                && bundle.conduit(kind) != null && player.canInteractWithBlock(pos, 4.0);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        return ItemStack.EMPTY;
    }
}
