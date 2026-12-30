package dev.pedrocmpg.synapse.machine.base;

import java.util.ArrayList;
import java.util.List;

import dev.pedrocmpg.synapse.client.MachineAugmentTab;
import dev.pedrocmpg.synapse.client.MachineSideTab;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/**
 * Tela genérica: painel, fundo dos slots e barra de energia com tooltip.
 * Desenhada com retângulos (sem textura) até existir arte própria.
 */
public abstract class MachineScreen<T extends MachineMenu> extends AbstractContainerScreen<T> {
    public static final String ENERGY_TOOLTIP_KEY = "gui.synapse.energy";

    private static final int PANEL = 0xFFC6C6C6;
    private static final int LIGHT = 0xFFFFFFFF;
    private static final int DARK = 0xFF555555;
    private static final int SLOT = 0xFF8B8B8B;
    private static final int ENERGY_EMPTY = 0xFF2B0A0A;
    private static final int ENERGY_FULL = 0xFFD32F2F;

    private static final int ENERGY_X = 10;
    private static final int ENERGY_Y = 17;
    private static final int ENERGY_WIDTH = 14;
    private static final int ENERGY_HEIGHT = 52;

    private MachineSideTab sides;
    private MachineAugmentTab augments;

    protected MachineScreen(T menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 166;
        inventoryLabelY = imageHeight - 94;
    }

    /** As áreas das abas, fora do retângulo da GUI. */
    public List<Rect2i> tabAreas() {
        if (sides == null) {
            return List.of();
        }
        List<Rect2i> areas = new ArrayList<>(sides.areas());
        areas.addAll(augments.areas());
        return areas;
    }

    @Override
    protected void init() {
        super.init();
        sides = new MachineSideTab(menu, leftPos, topPos);
        sides.init(this::addRenderableWidget);
        // Ao redimensionar a janela a tela é refeita: a aba continua como estava.
        augments = new MachineAugmentTab(menu, leftPos, topPos, augments != null && augments.isOpen());
        augments.init(this::addRenderableWidget);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        sides.update();
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int guiLeft, int guiTop, int button) {
        return !sides.contains(mouseX, mouseY) && !augments.contains(mouseX, mouseY)
                && super.hasClickedOutside(mouseX, mouseY, guiLeft, guiTop, button);
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(ENERGY_X, ENERGY_Y, ENERGY_WIDTH, ENERGY_HEIGHT, mouseX, mouseY)) {
            graphics.renderTooltip(font,
                    Component.translatable(ENERGY_TOOLTIP_KEY, menu.getEnergy(), menu.getEnergyCapacity()), mouseX, mouseY);
        }
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int left = leftPos;
        int top = topPos;
        graphics.fill(left, top, left + imageWidth, top + imageHeight, DARK);
        graphics.fill(left, top, left + imageWidth - 1, top + imageHeight - 1, LIGHT);
        graphics.fill(left + 1, top + 1, left + imageWidth - 1, top + imageHeight - 1, PANEL);
        augments.render(graphics, font);
        for (Slot slot : menu.slots) {
            if (!slot.isActive()) {
                continue;
            }
            graphics.fill(left + slot.x - 1, top + slot.y - 1, left + slot.x + 17, top + slot.y + 17, DARK);
            graphics.fill(left + slot.x, top + slot.y, left + slot.x + 17, top + slot.y + 17, LIGHT);
            graphics.fill(left + slot.x, top + slot.y, left + slot.x + 16, top + slot.y + 16, SLOT);
        }
        renderEnergyBar(graphics);
        sides.render(graphics, font);
        renderMachine(graphics, left, top);
    }

    /** Elementos específicos da máquina (indicador de queima, progresso...), em coordenadas absolutas da tela. */
    protected abstract void renderMachine(GuiGraphics graphics, int left, int top);

    private void renderEnergyBar(GuiGraphics graphics) {
        int x = leftPos + ENERGY_X;
        int y = topPos + ENERGY_Y;
        graphics.fill(x - 1, y - 1, x + ENERGY_WIDTH + 1, y + ENERGY_HEIGHT + 1, DARK);
        graphics.fill(x, y, x + ENERGY_WIDTH, y + ENERGY_HEIGHT, ENERGY_EMPTY);
        int capacity = menu.getEnergyCapacity();
        if (capacity > 0) {
            int filled = (int) ((long) menu.getEnergy() * ENERGY_HEIGHT / capacity);
            graphics.fill(x, y + ENERGY_HEIGHT - filled, x + ENERGY_WIDTH, y + ENERGY_HEIGHT, ENERGY_FULL);
        }
    }
}
