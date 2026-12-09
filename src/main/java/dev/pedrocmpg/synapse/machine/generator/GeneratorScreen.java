package dev.pedrocmpg.synapse.machine.generator;

import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** GUI dos geradores com tier: barra de energia, geração atual e a informação própria de cada um. */
public class GeneratorScreen extends MachineScreen<GeneratorMenu> {
    public static final String RATE_KEY = "gui.synapse.generator.rate";
    private static final String INFO_KEY = "gui.synapse.generator.";
    private static final int TEXT = 0xFF404040;

    public GeneratorScreen(GeneratorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    public static String infoKey(GeneratorType type) {
        return INFO_KEY + type.id();
    }

    @Override
    protected void renderMachine(GuiGraphics graphics, int left, int top) {
        graphics.drawString(font, Component.translatable(RATE_KEY, menu.getRate()), left + 32, top + 20, TEXT, false);
        graphics.drawString(font, Component.translatable(infoKey(menu.generatorType()), menu.getInfo()),
                left + 32, top + 34, TEXT, false);
    }
}
