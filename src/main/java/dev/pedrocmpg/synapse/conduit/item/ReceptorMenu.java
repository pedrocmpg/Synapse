package dev.pedrocmpg.synapse.conduit.item;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.pedrocmpg.synapse.registry.ModDataComponents;
import dev.pedrocmpg.synapse.registry.ModMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;

/**
 * GUI de um Receptor, aberta com ele na mão. Os slots do filtro são "fantasma": clicar com um item na mão copia
 * um (sem consumir), mão vazia com botão esquerdo limpa e, no Advanced, mão vazia com botão direito troca entre
 * o item e cada tag dele. Tudo é gravado no componente do item a cada mudança.
 */
public class ReceptorMenu extends AbstractContainerMenu {
    public static final String TITLE_KEY = "gui.synapse.receptor";
    public static final int BUTTON_MODE = 0;
    public static final int BUTTON_COMPONENTS = 1;
    private static final int DATA_BLACKLIST = 0;
    private static final int DATA_COMPONENTS = 1;
    private static final int DATA_COUNT = 2;

    private final ReceptorItem.Kind kind;
    private final InteractionHand hand;
    private final Player player;
    private final Container ghosts;
    private final ContainerData data;

    /** Construtor do cliente. */
    public ReceptorMenu(int containerId, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(containerId, inventory, buffer.readEnum(ReceptorItem.Kind.class), buffer.readEnum(InteractionHand.class));
    }

    public ReceptorMenu(int containerId, Inventory inventory, ReceptorItem.Kind kind, InteractionHand hand) {
        super(ModMenus.RECEPTOR.get(), containerId);
        this.kind = kind;
        this.hand = hand;
        this.player = inventory.player;
        this.ghosts = new SimpleContainer(kind.slots());
        boolean server = !player.level().isClientSide;
        this.data = server ? serverData() : new SimpleContainerData(DATA_COUNT);
        if (server) {
            load(ReceptorItem.filter(player.getItemInHand(hand)));
        }
        for (int i = 0; i < kind.slots(); i++) {
            addSlot(new GhostSlot(ghosts, i, ghostX(kind, i), ghostY(kind, i)));
        }
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(inventory, col + row * 9 + 9, 8 + col * 18, 98 + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(inventory, col, 8 + col * 18, 156));
        }
        addDataSlots(data);
    }

    public static void open(ServerPlayer player, InteractionHand hand, ReceptorItem.Kind kind) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new ReceptorMenu(id, inventory, kind, hand),
                Component.translatable(TITLE_KEY + "." + kind.name().toLowerCase(java.util.Locale.ROOT))),
                buffer -> {
                    buffer.writeEnum(kind);
                    buffer.writeEnum(hand);
                });
    }

    /** Posição de um slot do filtro, usada também pela tela. */
    public static int ghostX(ReceptorItem.Kind kind, int index) {
        return kind.advanced() ? 8 + index % 9 * 18 : 62 + index % 3 * 18;
    }

    public static int ghostY(ReceptorItem.Kind kind, int index) {
        return kind.advanced() ? 20 + index / 9 * 18 : 20 + index / 3 * 18;
    }

    private ContainerData serverData() {
        return new ContainerData() {
            @Override
            public int get(int index) {
                FilterConfig filter = ReceptorItem.filter(player.getItemInHand(hand));
                return (index == DATA_BLACKLIST ? filter.blacklist() : filter.matchComponents()) ? 1 : 0;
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

    public ReceptorItem.Kind kind() {
        return kind;
    }

    public boolean blacklist() {
        return data.get(DATA_BLACKLIST) != 0;
    }

    public boolean matchComponents() {
        return data.get(DATA_COMPONENTS) != 0;
    }

    private void load(FilterConfig filter) {
        for (int i = 0; i < kind.slots() && i < filter.entries().size(); i++) {
            FilterConfig.Entry entry = filter.entries().get(i);
            ItemStack shown = entry.stack().copy();
            entry.tag().ifPresent(tag -> shown.set(ModDataComponents.FILTER_TAG.get(), tag));
            ghosts.setItem(i, shown);
        }
    }

    /** Grava os slots no item. */
    private void save(boolean blacklist, boolean matchComponents) {
        List<FilterConfig.Entry> entries = new ArrayList<>();
        for (int i = 0; i < kind.slots(); i++) {
            ItemStack shown = ghosts.getItem(i);
            ItemStack stack = shown.copyWithCount(1);
            stack.remove(ModDataComponents.FILTER_TAG.get());
            entries.add(shown.isEmpty() ? FilterConfig.Entry.EMPTY
                    : new FilterConfig.Entry(stack, Optional.ofNullable(shown.get(ModDataComponents.FILTER_TAG.get()))));
        }
        player.getItemInHand(hand).set(ModDataComponents.FILTER.get(),
                new FilterConfig(blacklist, kind.advanced() && matchComponents, entries));
    }

    private void save() {
        FilterConfig current = ReceptorItem.filter(player.getItemInHand(hand));
        save(current.blacklist(), current.matchComponents());
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (!stillValid(player)) {
            return false;
        }
        FilterConfig current = ReceptorItem.filter(player.getItemInHand(hand));
        if (id == BUTTON_MODE) {
            save(!current.blacklist(), current.matchComponents());
        } else if (id == BUTTON_COMPONENTS && kind.advanced()) {
            save(current.blacklist(), !current.matchComponents());
        } else {
            return false;
        }
        return true;
    }

    @Override
    public void clicked(int slotId, int button, ClickType clickType, Player player) {
        if (slotId >= 0 && slotId < kind.slots()) {
            ghostClick(slotId, button, clickType);
            return;
        }
        // O receptor aberto não pode sair do lugar enquanto se edita.
        if (hand == InteractionHand.MAIN_HAND && (isHeldSlot(slotId)
                || clickType == ClickType.SWAP && button == player.getInventory().selected)) {
            return;
        }
        super.clicked(slotId, button, clickType, player);
    }

    private boolean isHeldSlot(int slotId) {
        return slotId >= kind.slots() && slotId < slots.size() && slots.get(slotId).container == player.getInventory()
                && slots.get(slotId).getContainerSlot() == player.getInventory().selected;
    }

    private void ghostClick(int slot, int button, ClickType clickType) {
        if (clickType != ClickType.PICKUP) {
            return;
        }
        ItemStack carried = getCarried();
        ItemStack ghost = ghosts.getItem(slot);
        if (!carried.isEmpty()) {
            ItemStack copy = carried.copyWithCount(1);
            copy.remove(ModDataComponents.FILTER_TAG.get());
            ghosts.setItem(slot, copy);
        } else if (button == 1 && kind.advanced() && !ghost.isEmpty()) {
            cycleTag(slot, ghost);
        } else if (button == 0) {
            ghosts.setItem(slot, ItemStack.EMPTY);
        }
        save();
    }

    /** Item → primeira tag → ... → última tag → item. */
    private void cycleTag(int slot, ItemStack ghost) {
        List<ResourceLocation> tags = ghost.getItem().builtInRegistryHolder().tags()
                .map(key -> key.location()).sorted().toList();
        ResourceLocation current = ghost.get(ModDataComponents.FILTER_TAG.get());
        int next = current == null ? 0 : tags.indexOf(current) + 1;
        ItemStack changed = ghost.copy();
        if (next < tags.size()) {
            changed.set(ModDataComponents.FILTER_TAG.get(), tags.get(next));
        } else {
            changed.remove(ModDataComponents.FILTER_TAG.get());
        }
        ghosts.setItem(slot, changed);
    }

    /** Shift-clique num item do inventário põe uma cópia dele no primeiro slot livre do filtro. */
    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index >= kind.slots() && index < slots.size() && !isHeldSlot(index)) {
            ItemStack stack = slots.get(index).getItem();
            boolean present = false;
            int free = -1;
            for (int i = 0; i < kind.slots(); i++) {
                ItemStack ghost = ghosts.getItem(i);
                present |= ItemStack.isSameItem(ghost, stack) && !ghost.has(ModDataComponents.FILTER_TAG.get());
                if (free < 0 && ghost.isEmpty()) {
                    free = i;
                }
            }
            if (!stack.isEmpty() && !present && free >= 0) {
                ghosts.setItem(free, stack.copyWithCount(1));
                save();
            }
        }
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.getItemInHand(hand).getItem() instanceof ReceptorItem item && item.kind() == kind;
    }

    /** Slot que só mostra: nada entra nem sai dele pelo caminho normal. */
    private static class GhostSlot extends Slot {
        GhostSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return false;
        }

        @Override
        public boolean mayPickup(Player player) {
            return false;
        }
    }
}
