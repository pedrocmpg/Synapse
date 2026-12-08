package dev.pedrocmpg.synapse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import dev.pedrocmpg.synapse.conduit.FaceMode;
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

    private static final int PANEL = 0xF01B1D23;
    private static final int BUTTON = 0xFF2E313A;
    private static final int BUTTON_HOVERED = 0xFF40444F;
    private static final int TEXT = 0xFFE6E8EE;
    private static final int TEXT_DIM = 0xFF9298A6;

    private final List<NeonButton> modeButtons = new ArrayList<>();
    private final List<NeonButton> channelButtons = new ArrayList<>();
    private NeonButton connectButton;
    private NeonButton disconnectButton;

    public ConduitFaceScreen(ConduitFaceMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 188;
        imageHeight = 112;
    }

    public static String modeKey(FaceMode mode) {
        return MODE_KEY + "." + mode.getSerializedName();
    }

    @Override
    protected void init() {
        super.init();
        modeButtons.clear();
        channelButtons.clear();
        for (FaceMode mode : FaceMode.values()) {
            modeButtons.add(addRenderableWidget(new NeonButton(leftPos + 8 + mode.ordinal() * 44, topPos + 32, 40, 16,
                    Component.translatable(modeKey(mode)), ConduitFaceMenu.modeButton(mode),
                    () -> menu.mode() == mode)));
        }
        connectButton = addRenderableWidget(new NeonButton(leftPos + 8, topPos + 32, 84, 16,
                Component.translatable(CONNECTED_KEY), ConduitFaceMenu.modeButton(FaceMode.BOTH),
                () -> menu.mode() != FaceMode.DISABLED));
        disconnectButton = addRenderableWidget(new NeonButton(leftPos + 96, topPos + 32, 84, 16,
                Component.translatable(modeKey(FaceMode.DISABLED)), ConduitFaceMenu.modeButton(FaceMode.DISABLED),
                () -> menu.mode() == FaceMode.DISABLED));
        for (DyeColor color : DyeColor.values()) {
            NeonButton swatch = new NeonButton(leftPos + 16 + color.ordinal() % 8 * 20,
                    topPos + 68 + color.ordinal() / 8 * 20, 16, 16, Component.empty(),
                    ConduitFaceMenu.channelButton(color), () -> menu.channel() == color);
            swatch.fill = color.getTextureDiffuseColor();
            swatch.setTooltip(Tooltip.create(Component.translatable("color.minecraft." + color.getName())));
            channelButtons.add(addRenderableWidget(swatch));
        }
        updateVisibility();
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
                    Component.translatable("color.minecraft." + menu.channel().getName())), 8, 56, TEXT_DIM, false);
        }
    }

    private int neon() {
        return 0xFF000000 | menu.tier().color();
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
