package dev.pedrocmpg.synapse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import dev.pedrocmpg.synapse.conduit.ConduitKind;
import dev.pedrocmpg.synapse.conduit.Distribution;
import dev.pedrocmpg.synapse.conduit.FaceMode;
import dev.pedrocmpg.synapse.conduit.RedstoneMode;
import dev.pedrocmpg.synapse.conduit.gui.ConduitFaceMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;

/** GUI de uma face de conduit: painel grafite com detalhes neon na cor do tier. */
public class ConduitFaceScreen extends AbstractContainerScreen<ConduitFaceMenu> {
    public static final String MODE_KEY = "gui.synapse.mode";
    public static final String AUTOMATIC_MODE_KEY = "gui.synapse.mode_automatic";
    public static final String CHANNEL_KEY = "gui.synapse.channel";
    public static final String LINK_KEY = "gui.synapse.link";
    public static final String CONNECTED_KEY = "gui.synapse.connected";
    public static final String PRIORITY_KEY = "gui.synapse.priority";
    public static final String DISTRIBUTION_KEY = "gui.synapse.distribution";
    public static final String REDSTONE_KEY = "gui.synapse.redstone";
    public static final String RECEPTOR_KEY = "gui.synapse.receptor_slot";

    private static final int PANEL = 0xF01B1D23;
    private static final int BUTTON = 0xFF2E313A;
    private static final int BUTTON_HOVERED = 0xFF40444F;
    private static final int TEXT = 0xFFE6E8EE;
    private static final int TEXT_DIM = 0xFF9298A6;

    private final List<NeonButton> modeButtons = new ArrayList<>();
    private final List<NeonButton> channelButtons = new ArrayList<>();
    private final List<NeonButton> itemButtons = new ArrayList<>();
    private NeonButton connectButton;
    private NeonButton disconnectButton;

    public ConduitFaceScreen(ConduitFaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 188;
        imageHeight = isItem() ? 232 : 112;
    }

    /** O conduit de itens tem mais controles, o slot do Receptor e o inventário do jogador. */
    private boolean isItem() {
        return menu.kind() == ConduitKind.ITEM;
    }

    public static String modeKey(FaceMode mode) {
        return MODE_KEY + "." + mode.getSerializedName();
    }

    @Override
    protected void init() {
        super.init();
        modeButtons.clear();
        channelButtons.clear();
        itemButtons.clear();
        boolean item = isItem();
        int modeY = item ? 30 : 32;
        int modeHeight = item ? 14 : 16;
        for (FaceMode mode : FaceMode.values()) {
            modeButtons.add(addRenderableWidget(new NeonButton(leftPos + 8 + mode.ordinal() * 44, topPos + modeY, 40,
                    modeHeight, Component.translatable(modeKey(mode)), ConduitFaceMenu.modeButton(mode),
                    () -> menu.mode() == mode)));
        }
        connectButton = addRenderableWidget(new NeonButton(leftPos + 8, topPos + modeY, 84, modeHeight,
                Component.translatable(CONNECTED_KEY), ConduitFaceMenu.modeButton(FaceMode.BOTH),
                () -> menu.mode() != FaceMode.DISABLED));
        disconnectButton = addRenderableWidget(new NeonButton(leftPos + 96, topPos + modeY, 84, modeHeight,
                Component.translatable(modeKey(FaceMode.DISABLED)), ConduitFaceMenu.modeButton(FaceMode.DISABLED),
                () -> menu.mode() == FaceMode.DISABLED));
        for (DyeColor color : DyeColor.values()) {
            int size = item ? 12 : 16;
            int step = item ? 14 : 20;
            NeonButton swatch = new NeonButton(leftPos + (item ? 8 : 16) + color.ordinal() % 8 * step,
                    topPos + (item ? 58 : 68) + color.ordinal() / 8 * step, size, size, Component.empty(),
                    ConduitFaceMenu.channelButton(color), () -> menu.channel() == color);
            swatch.fill = color.getTextureDiffuseColor();
            swatch.setTooltip(Tooltip.create(Component.translatable("color.minecraft." + color.getName())));
            channelButtons.add(addRenderableWidget(swatch));
        }
        if (item) {
            initItemControls();
        }
        updateVisibility();
    }

    /** Prioridade, distribuição e redstone do conduit de itens. */
    private void initItemControls() {
        for (int i = 0; i < ConduitFaceMenu.PRIORITY_STEPS.length; i++) {
            int step = ConduitFaceMenu.PRIORITY_STEPS[i];
            // Dois botões de cada lado do valor.
            int x = i < 2 ? 56 + i * 24 : 136 + (i - 2) * 24;
            itemButtons.add(addRenderableWidget(new NeonButton(leftPos + x, topPos + 88, 22, 14,
                    Component.literal(step > 0 ? "+" + step : String.valueOf(step)),
                    ConduitFaceMenu.priorityButton(step), () -> false)));
        }
        for (Distribution distribution : Distribution.values()) {
            itemButtons.add(addRenderableWidget(new NeonButton(leftPos + 60 + distribution.ordinal() * 62, topPos + 106,
                    58, 14, Component.translatable("gui.synapse.distribution." + distribution.getSerializedName()),
                    ConduitFaceMenu.distributionButton(distribution), () -> menu.distribution() == distribution)));
        }
        for (RedstoneMode mode : RedstoneMode.values()) {
            NeonButton button = new NeonButton(leftPos + 60 + mode.ordinal() * 30, topPos + 124, 28, 14,
                    Component.translatable("gui.synapse.redstone." + mode.getSerializedName()),
                    ConduitFaceMenu.redstoneButton(mode), () -> menu.redstone() == mode);
            button.setTooltip(Tooltip.create(Component.translatable("gui.synapse.redstone." + mode.getSerializedName()
                    + ".tooltip")));
            itemButtons.add(addRenderableWidget(button));
        }
    }

    @Override
    protected void containerTick() {
        updateVisibility();
    }

    private void updateVisibility() {
        boolean link = menu.isLink();
        modeButtons.forEach(button -> button.visible = !link);
        channelButtons.forEach(button -> button.visible = !link);
        connectButton.visible = link;
        disconnectButton.visible = link;
        itemButtons.forEach(button -> button.visible = !link);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int neon = neon();
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, neon);
        graphics.fill(leftPos + 8, topPos + 18, leftPos + imageWidth - 8, topPos + 19, neon);
        if (isItem()) {
            // Os slots (o do Receptor e o inventário) ficam sobre quadrados mais claros.
            for (var slot : menu.slots) {
                graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17,
                        BUTTON);
            }
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 7, TEXT, false);
        String modeLabel = menu.isAutomatic() && !menu.isLink() ? AUTOMATIC_MODE_KEY : MODE_KEY;
        graphics.drawString(font, Component.translatable(modeLabel), 8, 22, TEXT_DIM, false);
        if (menu.isLink()) {
            graphics.drawString(font, Component.translatable(LINK_KEY), 8, 58, TEXT_DIM, false);
        } else {
            graphics.drawString(font, Component.translatable(CHANNEL_KEY,
                    Component.translatable("color.minecraft." + menu.channel().getName())), 8, isItem() ? 47 : 56,
                    TEXT_DIM, false);
            if (isItem()) {
                renderItemLabels(graphics);
            }
        }
    }

    private void renderItemLabels(GuiGraphics graphics) {
        graphics.drawString(font, Component.translatable(PRIORITY_KEY), 8, 91, TEXT_DIM, false);
        graphics.drawCenteredString(font, String.valueOf(menu.priority()), 121, 91, TEXT);
        graphics.drawString(font, Component.translatable(DISTRIBUTION_KEY), 8, 109, TEXT_DIM, false);
        graphics.drawString(font, Component.translatable(REDSTONE_KEY), 8, 127, TEXT_DIM, false);
        graphics.drawString(font, Component.translatable(RECEPTOR_KEY), 126, 50, TEXT_DIM, false);
    }

    private int neon() {
        return menu.tier().argb();
    }

    /** Botão plano; o selecionado ganha contorno neon. */
    private class NeonButton extends AbstractButton {
        private final int id;
        private final BooleanSupplier selected;
        /** Cor própria (amostra de canal), ou 0 para o fundo padrão. */
        private int fill;

        NeonButton(int x, int y, int width, int height, Component label, int id, BooleanSupplier selected) {
            super(x, y, width, height, label);
            this.id = id;
            this.selected = selected;
        }

        @Override
        public void onPress() {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int background = fill != 0 ? fill : isHoveredOrFocused() ? BUTTON_HOVERED : BUTTON;
            graphics.fill(getX(), getY(), getX() + width, getY() + height, background);
            if (selected.getAsBoolean()) {
                graphics.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, neon());
                if (fill != 0) {
                    graphics.renderOutline(getX(), getY(), width, height, 0xFF000000);
                }
            }
            renderScrollingString(graphics, font, 2, selected.getAsBoolean() ? TEXT : TEXT_DIM);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
