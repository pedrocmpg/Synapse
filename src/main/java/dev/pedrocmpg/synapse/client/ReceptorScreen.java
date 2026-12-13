package dev.pedrocmpg.synapse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import dev.pedrocmpg.synapse.conduit.item.ReceptorMenu;
import dev.pedrocmpg.synapse.registry.ModDataComponents;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** GUI de um Receptor: slots do filtro, whitelist ou blacklist e, no Advanced, comparação de componentes. */
public class ReceptorScreen extends AbstractContainerScreen<ReceptorMenu> {
    public static final String WHITELIST_KEY = "gui.synapse.receptor.whitelist";
    public static final String BLACKLIST_KEY = "gui.synapse.receptor.blacklist";
    public static final String COMPONENTS_KEY = "gui.synapse.receptor.components";
    public static final String IGNORE_COMPONENTS_KEY = "gui.synapse.receptor.ignore_components";
    public static final String TAG_KEY = "gui.synapse.receptor.tag";
    public static final String HINT_KEY = "gui.synapse.receptor.hint";
    public static final String HINT_ADVANCED_KEY = "gui.synapse.receptor.hint_advanced";

    private static final int PANEL = 0xF01B1D23;
    private static final int SLOT = 0xFF2E313A;
    private static final int BUTTON = 0xFF2E313A;
    private static final int BUTTON_HOVERED = 0xFF40444F;
    private static final int TEXT = 0xFFE6E8EE;
    private static final int TEXT_DIM = 0xFF9298A6;
    private static final int NEON_BASIC = 0xFFFFD54F;
    private static final int NEON_ADVANCED = 0xFF26C6DA;

    public ReceptorScreen(ReceptorMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = 180;
    }

    @Override
    protected void init() {
        super.init();
        boolean advanced = menu.kind().advanced();
        int y = advanced ? 62 : 38;
        addRenderableWidget(new NeonButton(leftPos + (advanced ? 8 : 8), topPos + y, advanced ? 76 : 48, 14,
                () -> Component.translatable(menu.blacklist() ? BLACKLIST_KEY : WHITELIST_KEY),
                ReceptorMenu.BUTTON_MODE, () -> true));
        if (advanced) {
            addRenderableWidget(new NeonButton(leftPos + 92, topPos + y, 76, 14,
                    () -> Component.translatable(menu.matchComponents() ? COMPONENTS_KEY : IGNORE_COMPONENTS_KEY),
                    ReceptorMenu.BUTTON_COMPONENTS, menu::matchComponents));
        }
    }

    private int neon() {
        return menu.kind().advanced() ? NEON_ADVANCED : NEON_BASIC;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        // Um "#" marca as entradas que valem por uma tag.
        graphics.pose().pushPose();
        graphics.pose().translate(0, 0, 300);
        for (int i = 0; i < menu.kind().slots(); i++) {
            Slot slot = menu.slots.get(i);
            if (slot.getItem().has(ModDataComponents.FILTER_TAG.get())) {
                graphics.drawString(font, "#", leftPos + slot.x + 11, topPos + slot.y + 8, neon(), true);
            }
        }
        graphics.pose().popPose();
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected List<Component> getTooltipFromContainerItem(ItemStack stack) {
        List<Component> lines = new ArrayList<>(super.getTooltipFromContainerItem(stack));
        var tag = stack.get(ModDataComponents.FILTER_TAG.get());
        if (tag != null) {
            lines.add(Component.translatable(TAG_KEY, "#" + tag));
        }
        return lines;
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, PANEL);
        graphics.renderOutline(leftPos, topPos, imageWidth, imageHeight, neon());
        graphics.fill(leftPos + 8, topPos + 16, leftPos + imageWidth - 8, topPos + 17, neon());
        for (Slot slot : menu.slots) {
            graphics.fill(leftPos + slot.x - 1, topPos + slot.y - 1, leftPos + slot.x + 17, topPos + slot.y + 17, SLOT);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, 8, 5, TEXT, false);
        Component hint = Component.translatable(menu.kind().advanced() ? HINT_ADVANCED_KEY : HINT_KEY);
        // Abaixo do filtro e dos botões, com uma ou duas linhas antes do inventário (que começa em y = 98).
        graphics.drawWordWrap(font, hint, 8, menu.kind().advanced() ? 80 : 78, imageWidth - 16, TEXT_DIM);
    }

    private class NeonButton extends AbstractButton {
        private final java.util.function.Supplier<Component> label;
        private final int id;
        private final BooleanSupplier highlighted;

        NeonButton(int x, int y, int width, int height, java.util.function.Supplier<Component> label, int id,
                BooleanSupplier highlighted) {
            super(x, y, width, height, Component.empty());
            this.label = label;
            this.id = id;
            this.highlighted = highlighted;
        }

        @Override
        public void onPress() {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(getX(), getY(), getX() + width, getY() + height,
                    isHoveredOrFocused() ? BUTTON_HOVERED : BUTTON);
            if (highlighted.getAsBoolean()) {
                graphics.renderOutline(getX() - 1, getY() - 1, width + 2, height + 2, neon());
            }
            setMessage(label.get());
            renderScrollingString(graphics, font, 2, TEXT);
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
