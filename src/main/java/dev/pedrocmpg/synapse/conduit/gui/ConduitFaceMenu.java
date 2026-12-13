package dev.pedrocmpg.synapse.conduit.gui;

import java.util.Optional;

import dev.pedrocmpg.synapse.conduit.ConduitItem;
import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.Distribution;
import dev.pedrocmpg.synapse.conduit.FaceConfig;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.RedstoneMode;
import dev.pedrocmpg.synapse.conduit.bundle.ConduitBundleBlockEntity;
import dev.pedrocmpg.synapse.conduit.item.ReceptorItem;
import dev.pedrocmpg.synapse.registry.ModMenus;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;

/**
 * Configuração de uma face de um conduit. O estado chega por {@link ContainerData} e os botões usam o
 * {@code clickMenuButton} do vanilla. Numa ligação entre dois conduits só há ligar e desligar. Só o conduit de
 * itens tem slots: o do Receptor da face e o inventário do jogador.
 */
public class ConduitFaceMenu extends AbstractContainerMenu {
    public static final String TITLE_KEY = "gui.synapse.face_title";
    /** Ids de botão: primeiro um por modo, depois um por canal. */
    private static final int FIRST_CHANNEL_BUTTON = FaceMode.values().length;
    /** Depois dos canais: prioridade (-10, -1, +1, +10), distribuição e redstone. Só valem no conduit de itens. */
    private static final int FIRST_PRIORITY_BUTTON = FIRST_CHANNEL_BUTTON + DyeColor.values().length;
    public static final int[] PRIORITY_STEPS = {-10, -1, 1, 10};
    private static final int FIRST_DISTRIBUTION_BUTTON = FIRST_PRIORITY_BUTTON + PRIORITY_STEPS.length;
    private static final int FIRST_REDSTONE_BUTTON = FIRST_DISTRIBUTION_BUTTON + Distribution.values().length;
    private static final int BUTTON_COUNT = FIRST_REDSTONE_BUTTON + RedstoneMode.values().length;
    /** Posição dos slots do conduit de itens (relativa à tela). */
    public static final int RECEPTOR_X = 150;
    public static final int RECEPTOR_Y = 62;
    public static final int INVENTORY_X = 13;
    public static final int INVENTORY_Y = 148;

    private static final int DATA_MODE = 0;
    private static final int DATA_CHANNEL = 1;
    private static final int DATA_LINK = 2;
    private static final int DATA_AUTOMATIC = 3;
    private static final int DATA_PRIORITY = 4;
    private static final int DATA_DISTRIBUTION = 5;
    private static final int DATA_REDSTONE = 6;
    private static final int DATA_COUNT = 7;

    private final BlockPos pos;
    private final ConduitKind kind;
    private final Direction side;
    private final SynapseTier tier;
    private final ContainerData data;

    /** Construtor do cliente. */
    public ConduitFaceMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, buffer.readBlockPos(), buffer.readEnum(ConduitKind.class),
                buffer.readEnum(Direction.class), buffer.readEnum(SynapseTier.class),
                new SimpleContainerData(DATA_COUNT), new SimpleContainer(1));
    }

    /** Construtor do servidor. */
    public ConduitFaceMenu(int containerId, Inventory inventory, ConduitBundleBlockEntity bundle, ConduitKind kind,
            Direction side) {
        this(containerId, inventory, bundle.getBlockPos(), kind, side, bundle.conduit(kind).tier(),
                serverData(bundle, kind, side), receptorContainer(bundle, kind, side));
    }

    private ConduitFaceMenu(int containerId, Inventory inventory, BlockPos pos, ConduitKind kind, Direction side,
            SynapseTier tier, ContainerData data, SimpleContainer receptor) {
        super(ModMenus.CONDUIT_FACE.get(), containerId);
        this.pos = pos;
        this.kind = kind;
        this.side = side;
        this.tier = tier;
        this.data = data;
        addDataSlots(data);
        if (kind == ConduitKind.ITEM) {
            addSlot(new Slot(receptor, 0, RECEPTOR_X, RECEPTOR_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return stack.getItem() instanceof ReceptorItem;
                }

                @Override
                public int getMaxStackSize() {
                    return 1;
                }
            });
            for (int row = 0; row < 3; row++) {
                for (int col = 0; col < 9; col++) {
                    addSlot(new Slot(inventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
                }
            }
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
            }
        }
    }

    /** O slot do Receptor grava na face a cada mudança. */
    private static SimpleContainer receptorContainer(ConduitBundleBlockEntity bundle, ConduitKind kind,
            Direction side) {
        SimpleContainer container = new SimpleContainer(1);
        container.setItem(0, bundle.receptor(kind, side));
        container.addListener(changed -> {
            if (bundle.conduit(kind) != null && !bundle.isRemoved()) {
                bundle.setReceptor(kind, side, changed.getItem(0));
            }
        });
        return container;
    }

    public static void open(ServerPlayer player, ConduitBundleBlockEntity bundle, ConduitItem conduit, Direction side) {
        Component title = Component.translatable(TITLE_KEY, conduit.getDescription(),
                Component.translatable(directionKey(side)));
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new ConduitFaceMenu(id, inventory, bundle, conduit.kind(), side), title), buffer -> {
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
                    case DATA_PRIORITY -> bundle.face(kind, side).priority();
                    case DATA_DISTRIBUTION -> bundle.face(kind, side).distribution().ordinal();
                    case DATA_REDSTONE -> bundle.face(kind, side).redstone().ordinal();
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

    /** @param step um dos {@link #PRIORITY_STEPS} */
    public static int priorityButton(int step) {
        for (int i = 0; i < PRIORITY_STEPS.length; i++) {
            if (PRIORITY_STEPS[i] == step) {
                return FIRST_PRIORITY_BUTTON + i;
            }
        }
        throw new IllegalArgumentException("priority step " + step);
    }

    public static int distributionButton(Distribution distribution) {
        return FIRST_DISTRIBUTION_BUTTON + distribution.ordinal();
    }

    public static int redstoneButton(RedstoneMode mode) {
        return FIRST_REDSTONE_BUTTON + mode.ordinal();
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id < 0 || id >= BUTTON_COUNT || (id >= FIRST_PRIORITY_BUTTON && kind != ConduitKind.ITEM)
                || !(player.level().getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle)
                || bundle.conduit(kind) == null) {
            return false;
        }
        FaceConfig face = bundle.face(kind, side);
        if (id >= FIRST_REDSTONE_BUTTON) {
            bundle.setFace(kind, side, face.withRedstone(RedstoneMode.values()[id - FIRST_REDSTONE_BUTTON]));
        } else if (id >= FIRST_DISTRIBUTION_BUTTON) {
            bundle.setFace(kind, side, face.withDistribution(Distribution.values()[id - FIRST_DISTRIBUTION_BUTTON]));
        } else if (id >= FIRST_PRIORITY_BUTTON) {
            bundle.setFace(kind, side, face.withPriority(face.priority() + PRIORITY_STEPS[id - FIRST_PRIORITY_BUTTON]));
        } else if (id >= FIRST_CHANNEL_BUTTON) {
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

    public ConduitKind kind() {
        return kind;
    }

    public int priority() {
        return data.get(DATA_PRIORITY);
    }

    public Distribution distribution() {
        return Distribution.values()[data.get(DATA_DISTRIBUTION)];
    }

    public RedstoneMode redstone() {
        return RedstoneMode.values()[data.get(DATA_REDSTONE)];
    }

    public SynapseTier tier() {
        return tier;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.level().getBlockEntity(pos) instanceof ConduitBundleBlockEntity bundle
                && bundle.conduit(kind) != null && player.canInteractWithBlock(pos, 4.0);
    }

    /** Shift-clique leva o Receptor do inventário ao slot da face e de volta. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (kind != ConduitKind.ITEM || index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        ItemStack stack = slot.getItem();
        if (stack.isEmpty()) {
            return ItemStack.EMPTY;
        }
        ItemStack original = stack.copy();
        boolean moved = index == 0 ? moveItemStackTo(stack, 1, slots.size(), true)
                : stack.getItem() instanceof ReceptorItem && moveItemStackTo(stack, 0, 1, false);
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.setChanged();
        return original;
    }
}
