package dev.pedrocmpg.synapse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.machine.base.MachineMenu;
import dev.pedrocmpg.synapse.machine.side.MachineResource;
import dev.pedrocmpg.synapse.machine.side.RelativeSide;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * A aba de configuração ao lado esquerdo da GUI de uma máquina: o cubo aberto com as 6 faces, o recurso
 * mostrado (energia ou itens) e o controle por redstone.
 */
public final class MachineSideTab {
    public static final String TITLE_KEY = "gui.synapse.sides";
    public static final String SIDE_KEY = "gui.synapse.side.";
    public static final String RESOURCE_KEY = "gui.synapse.resource.";
    public static final String AUTO_EJECT_ON_KEY = "gui.synapse.auto_eject.on";
    public static final String AUTO_EJECT_HINT_KEY = "gui.synapse.auto_eject.hint";
    public static final String REDSTONE_BUTTON_KEY = "gui.synapse.redstone_button";

    private static final int WIDTH = 92;
    private static final int HEIGHT = 122;
    private static final int TAB = 20;
    private static final int CELL = 18;
    private static final int STEP = 20;
    private static final int PANEL = 0xF01B1D23;
    private static final int NEON = 0xFF35D6C8;
    private static final int TEXT = 0xFFE6E8EE;

    /** Posição (coluna, linha) de cada face no cubo aberto, na ordem de {@link RelativeSide}. */
    private static final int[][] NET = {{1, 1}, {3, 1}, {0, 1}, {2, 1}, {1, 0}, {1, 2}};

    private final MachineMenu menu;
    private final int tabX;
    private final int panelX;
    private final int top;
    private final List<AbstractWidget> panelWidgets = new ArrayList<>();
    private final List<FaceCell> cells = new ArrayList<>();
    private MachineResource resource = MachineResource.ENERGY;
    private NeonButton redstoneButton;
    private boolean open;

    public MachineSideTab(MachineMenu menu, int guiLeft, int guiTop) {
        this.menu = menu;
        this.tabX = guiLeft - TAB;
        this.panelX = guiLeft - WIDTH - TAB - 2;
        this.top = guiTop + 4;
    }

    public void init(Consumer<AbstractWidget> add) {
        NeonButton tab = new NeonButton(tabX, top, TAB - 2, TAB - 2, Component.literal("S"), () -> open = !open,
                () -> open, () -> NEON);
        tab.setTooltip(Tooltip.create(Component.translatable(TITLE_KEY)));
        add.accept(tab);
        for (MachineResource value : MachineResource.values()) {
            panelWidgets.add(new NeonButton(panelX + 6 + value.ordinal() * 42, top + 16, 38, 14,
                    Component.translatable(RESOURCE_KEY + value.name().toLowerCase(java.util.Locale.ROOT)),
                    () -> resource = value, () -> resource == value, () -> NEON));
        }
        for (RelativeSide side : RelativeSide.values()) {
            int[] cell = NET[side.ordinal()];
            FaceCell widget = new FaceCell(side, panelX + 7 + cell[0] * STEP, top + 36 + cell[1] * STEP);
            cells.add(widget);
            panelWidgets.add(widget);
        }
        redstoneButton = new NeonButton(panelX + 6, top + 102, WIDTH - 12, 14, CommonComponents.EMPTY,
                () -> press(MachineMenu.REDSTONE_BUTTON), () -> false, () -> NEON);
        panelWidgets.add(redstoneButton);
        panelWidgets.forEach(add);
        update();
    }

    /** Chamado a cada tick da tela: o estado vem do servidor. */
    public void update() {
        // Antes da primeira sincronização nenhum recurso aparece: só troca quando o outro existe.
        MachineResource other = resource == MachineResource.ENERGY ? MachineResource.ITEMS : MachineResource.ENERGY;
        if (!menu.hasResource(resource) && menu.hasResource(other)) {
            resource = other;
        }
        panelWidgets.forEach(widget -> widget.visible = open);
        // Os botões de recurso são os primeiros da lista.
        for (MachineResource value : MachineResource.values()) {
            panelWidgets.get(value.ordinal()).active = menu.hasResource(value);
        }
        cells.forEach(FaceCell::updateTooltip);
        String redstone = "gui.synapse.redstone." + menu.redstone().getSerializedName();
        redstoneButton.setMessage(Component.translatable(REDSTONE_BUTTON_KEY, Component.translatable(redstone)));
        redstoneButton.setTooltip(Tooltip.create(Component.translatable(redstone + ".tooltip")));
    }

    public void render(GuiGraphics graphics, Font font) {
        if (!open) {
            return;
        }
        graphics.fill(panelX, top, panelX + WIDTH, top + HEIGHT, PANEL);
        graphics.renderOutline(panelX, top, WIDTH, HEIGHT, NEON);
        graphics.drawString(font, Component.translatable(TITLE_KEY), panelX + 6, top + 5, TEXT, false);
    }

    /** O que a aba ocupa fora da GUI, para o JEI não desenhar por cima. */
    public List<Rect2i> areas() {
        Rect2i button = new Rect2i(tabX, top, TAB, TAB);
        return open ? List.of(button, new Rect2i(panelX, top, WIDTH, HEIGHT)) : List.of(button);
    }

    /** Se o ponto está na aba: um clique ali não pode jogar fora o item no cursor. */
    public boolean contains(double x, double y) {
        return x >= tabX && x < tabX + TAB && y >= top && y < top + TAB
                || open && x >= panelX && x < panelX + WIDTH && y >= top && y < top + HEIGHT;
    }

    private void press(int button) {
        Minecraft minecraft = Minecraft.getInstance();
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }

    /** Uma face do cubo: clique esquerdo troca o modo; direito liga o auto-eject (itens). */
    private class FaceCell extends AbstractWidget {
        private final RelativeSide side;

        private FaceCell(RelativeSide side, int x, int y) {
            super(x, y, CELL, CELL, Component.translatable(SIDE_KEY + side.getSerializedName()));
            this.side = side;
        }

        private boolean ejects() {
            return resource == MachineResource.ITEMS && menu.canAutoEject() && menu.autoEject(side);
        }

        private void updateTooltip() {
            FaceMode mode = menu.mode(resource, side);
            MutableComponent text = Component.empty().append(getMessage()).append(": ")
                    .append(Component.translatable(ConduitFaceScreen.modeKey(mode)));
            if (resource == MachineResource.ITEMS && menu.canAutoEject()) {
                if (ejects()) {
                    text.append("\n").append(Component.translatable(AUTO_EJECT_ON_KEY));
                }
                text.append("\n").append(Component.translatable(AUTO_EJECT_HINT_KEY));
            }
            setTooltip(Tooltip.create(text));
        }

        @Override
        protected boolean isValidClickButton(int button) {
            return button == 0 || button == 1;
        }

        @Override
        public void onClick(double mouseX, double mouseY, int button) {
            if (button == 0) {
                press(MachineMenu.modeButton(resource, side));
            } else if (resource == MachineResource.ITEMS && menu.canAutoEject()) {
                press(MachineMenu.ejectButton(side));
            }
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(getX(), getY(), getX() + width, getY() + height,
                    0xFF000000 | FaceColors.rgb(menu.mode(resource, side)));
            // A frente fica marcada com contorno branco.
            int outline = isHovered() ? NEON : side == RelativeSide.FRONT ? TEXT : 0xFF000000;
            graphics.renderOutline(getX(), getY(), width, height, outline);
            if (ejects()) {
                graphics.fill(getX() + 6, getY() + 6, getX() + 12, getY() + 12, 0xFFFFFFFF);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
