package dev.pedrocmpg.synapse.machine.processing;

import java.util.Locale;

import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** GUI das máquinas de processamento: o progresso de cada slot paralelo, na cor do tier, e o estado. */
public class ProcessingScreen extends MachineScreen<ProcessingMenu> {
    private static final String STATUS_KEY = "gui.synapse.processing.status.";
    private static final int TEXT = 0xFF404040;
    private static final int TRACK = 0xFF2B2D33;
    private static final int BAR_WIDTH = 14;
    private static final int BAR_HEIGHT = 8;

    public ProcessingScreen(ProcessingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = menu.width();
        imageHeight = menu.height();
        inventoryLabelX = menu.playerInventoryX();
        inventoryLabelY = imageHeight - 94;
    }

    public static String statusKey(ProcessingStatus status) {
        return STATUS_KEY + status.name().toLowerCase(Locale.ROOT);
    }

    @Override
    protected void renderMachine(GuiGraphics graphics, int left, int top) {
        int y = top + menu.progressY();
        for (int lane = 0; lane < ProcessingMachine.lanes(menu.tier()); lane++) {
            int x = left + ProcessingMenu.LANES_X + lane * ProcessingMenu.SLOT + 1;
            graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT, TRACK);
            graphics.fill(x, y, x + BAR_WIDTH, y + BAR_HEIGHT * menu.progress(lane) / 100, menu.tier().argb());
        }
        graphics.drawString(font, Component.translatable(statusKey(menu.status())), left + ProcessingMenu.LANES_X,
                top + menu.statusY(), TEXT, false);
    }
}
