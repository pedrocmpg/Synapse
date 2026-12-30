package dev.pedrocmpg.synapse.client;

import java.util.List;
import java.util.function.Consumer;

import dev.pedrocmpg.synapse.augment.Augment;
import dev.pedrocmpg.synapse.augment.AugmentItem;
import dev.pedrocmpg.synapse.machine.base.MachineMenu;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * A aba de augments ao lado direito da GUI de uma máquina: os slots, o efeito atual de cada um e a barra de
 * estresse. Os slots são do {@link MachineMenu}; aqui eles só são mostrados ou escondidos.
 */
public final class MachineAugmentTab {
    public static final String TITLE_KEY = "gui.synapse.augments";
    public static final String EMPTY_KEY = "gui.synapse.augments.empty";
    public static final String INACTIVE_KEY = "gui.synapse.augments.inactive";
    public static final String STRESS_KEY = "gui.synapse.augments.stress";

    private static final int GAP = 2;
    private static final int BUTTON = 18;
    private static final int WIDTH = 116;
    private static final int TOP = 26;
    private static final int TEXT_X = 28;
    private static final int STRESS_HEIGHT = 20;
    private static final int PANEL = 0xF01B1D23;
    private static final int NEON = 0xFF35D6C8;
    private static final int TEXT = 0xFFE6E8EE;
    private static final int TEXT_DIM = 0xFF9298A6;
    private static final int TRACK = 0xFF2B2D33;
    private static final int STRESS = 0xFFFF7043;

    private final MachineMenu menu;
    private final int x;
    private final int guiTop;
    private boolean open;

    public MachineAugmentTab(MachineMenu menu, int guiLeft, int guiTop, boolean open) {
        this.menu = menu;
        this.x = guiLeft + menu.width() + GAP;
        this.guiTop = guiTop;
        setOpen(open);
    }

    public boolean isOpen() {
        return open;
    }

    private void setOpen(boolean value) {
        open = value;
        menu.setAugmentsOpen(value);
    }

    private boolean exists() {
        return menu.augments().getSlots() > 0;
    }

    public void init(Consumer<AbstractWidget> add) {
        if (!exists()) {
            return;
        }
        NeonButton tab = new NeonButton(x, guiTop + 4, BUTTON, BUTTON, Component.literal("A"), () -> setOpen(!open),
                () -> open, () -> NEON);
        tab.setTooltip(Tooltip.create(Component.translatable(TITLE_KEY)));
        add.accept(tab);
    }

    private int height() {
        int slots = MachineMenu.AUGMENTS_Y - TOP + menu.augments().getSlots() * MachineMenu.AUGMENTS_STEP;
        return slots + (menu.stressPermille() > 0 ? STRESS_HEIGHT : 0);
    }

    /** Desenhado antes do fundo dos slots, que ficam por cima do painel. */
    public void render(GuiGraphics graphics, Font font) {
        if (!open) {
            return;
        }
        int top = guiTop + TOP;
        graphics.fill(x, top, x + WIDTH, top + height(), PANEL);
        graphics.renderOutline(x, top, WIDTH, height(), NEON);
        graphics.drawString(font, Component.translatable(TITLE_KEY), x + 6, top + 6, TEXT, false);
        for (int slot = 0; slot < menu.augments().getSlots(); slot++) {
            renderEffect(graphics, font, slot);
        }
        int stress = menu.stressPermille();
        if (stress > 0) {
            int y = top + height() - STRESS_HEIGHT;
            graphics.drawString(font, Component.translatable(STRESS_KEY, Math.ceilDiv(stress, 10)), x + 6, y, TEXT,
                    false);
            graphics.fill(x + 6, y + 10, x + WIDTH - 6, y + 14, TRACK);
            graphics.fill(x + 6, y + 10, x + 6 + (WIDTH - 12) * stress / 1000, y + 14, STRESS);
        }
    }

    private void renderEffect(GuiGraphics graphics, Font font, int slot) {
        ItemStack stack = menu.augments().getStackInSlot(slot);
        Augment augment = AugmentItem.of(stack);
        boolean active = slot < menu.augments().activeSlots();
        List<Component> lines = !active ? List.of(Component.translatable(INACTIVE_KEY))
                : augment == null ? List.of(Component.translatable(EMPTY_KEY)) : augment.effect(stack.getCount());
        int y = guiTop + MachineMenu.AUGMENTS_Y + slot * MachineMenu.AUGMENTS_STEP + (lines.size() > 1 ? 0 : 4);
        for (Component line : lines) {
            graphics.drawString(font, line, x + TEXT_X, y, active && augment != null ? TEXT : TEXT_DIM, false);
            y += 9;
        }
    }

    /** O que a aba ocupa fora da GUI, para o JEI não desenhar por cima. */
    public List<Rect2i> areas() {
        if (!exists()) {
            return List.of();
        }
        Rect2i button = new Rect2i(x, guiTop + 4, BUTTON, BUTTON);
        return open ? List.of(button, new Rect2i(x, guiTop + TOP, WIDTH, height())) : List.of(button);
    }

    /** Se o ponto está na aba: um clique ali não pode jogar fora o item no cursor. */
    public boolean contains(double mouseX, double mouseY) {
        return areas().stream().anyMatch(area -> area.contains((int) mouseX, (int) mouseY));
    }
}
