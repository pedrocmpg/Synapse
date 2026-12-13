package dev.pedrocmpg.synapse.client;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

/** Botão plano das GUIs de configuração; o selecionado ganha contorno neon. */
public class NeonButton extends AbstractButton {
    private static final int BUTTON = 0xFF2E313A;
    private static final int BUTTON_HOVERED = 0xFF40444F;
    private static final int TEXT = 0xFFE6E8EE;
    private static final int TEXT_DIM = 0xFF9298A6;

    private final Runnable action;
    private final BooleanSupplier selected;
    private final IntSupplier neon;
    /** Cor própria (amostra de canal), ou 0 para o fundo padrão. */
    private int fill;

    public NeonButton(int x, int y, int width, int height, Component label, Runnable action,
            BooleanSupplier selected, IntSupplier neon) {
        super(x, y, width, height, label);
        this.action = action;
        this.selected = selected;
        this.neon = neon;
    }

    public NeonButton fill(int color) {
        fill = color;
        return this;
    }

    @Override
    public void onPress() {
        action.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int background = fill != 0 ? fill : isHoveredOrFocused() ? BUTTON_HOVERED : BUTTON;
        graphics.fill(getX(), getY(), getX() + width, getY() + height, background);
        if (selected.getAsBoolean()) {
            graphics.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, neon.getAsInt());
            if (fill != 0) {
                graphics.renderOutline(getX(), getY(), width, height, 0xFF000000);
            }
        }
        renderScrollingString(graphics, Minecraft.getInstance().font, 2, selected.getAsBoolean() ? TEXT : TEXT_DIM);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
