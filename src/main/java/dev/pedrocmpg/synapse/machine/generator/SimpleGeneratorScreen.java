package dev.pedrocmpg.synapse.machine.generator;

import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class SimpleGeneratorScreen extends MachineScreen<SimpleGeneratorMenu> {
    private static final int FLAME_EMPTY = 0xFF3A3A3A;
    private static final int FLAME_FULL = 0xFFFF8A00;
    private static final int FLAME_X = 81;
    private static final int FLAME_Y = 35;
    private static final int FLAME_SIZE = 14;

    public SimpleGeneratorScreen(SimpleGeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Override
    protected void renderMachine(GuiGraphics graphics, int left, int top) {
        int x = left + FLAME_X;
        int y = top + FLAME_Y;
        graphics.fill(x, y, x + FLAME_SIZE, y + FLAME_SIZE, FLAME_EMPTY);
        int percent = menu.getBurnPercent();
        if (percent > 0) {
            // A chama esvazia de cima para baixo conforme o combustível acaba.
            int height = Math.max(1, FLAME_SIZE * percent / 100);
            graphics.fill(x, y + FLAME_SIZE - height, x + FLAME_SIZE, y + FLAME_SIZE, FLAME_FULL);
        }
    }
}
