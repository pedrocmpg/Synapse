package dev.pedrocmpg.synapse.client;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import dev.pedrocmpg.synapse.resonance.ChamberStatus;
import dev.pedrocmpg.synapse.resonance.ChamberStructure;
import dev.pedrocmpg.synapse.resonance.ResonatorCoreMenu;
import dev.pedrocmpg.synapse.tier.SynapseTier;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

/** GUI do Core: entradas, progresso, saída e, embaixo, o estado da estrutura. */
public class ResonatorCoreScreen extends MachineScreen<ResonatorCoreMenu> {
    public static final String STATUS_KEY = "gui.synapse.resonance.status.";
    public static final String TIER_KEY = "gui.synapse.resonance.tier";
    public static final String LIMITED_KEY = "gui.synapse.resonance.limited_by";
    public static final String MISSING_KEY = "gui.synapse.resonance.missing";
    public static final String SIDE_KEY = "gui.synapse.resonance.side.";

    private static final int TEXT = 0xFF404040;
    private static final int PROGRESS_EMPTY = 0xFF3A3A3A;
    private static final int PROGRESS_X = 92;
    private static final int PROGRESS_Y = 40;
    private static final int PROGRESS_WIDTH = 32;
    private static final int PROGRESS_HEIGHT = 6;
    private static final int TEXT_X = 8;
    private static final int TEXT_Y = 74;

    public ResonatorCoreScreen(ResonatorCoreMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 222;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void renderMachine(GuiGraphics graphics, int left, int top) {
        int x = left + PROGRESS_X;
        int y = top + PROGRESS_Y;
        graphics.fill(x, y, x + PROGRESS_WIDTH, y + PROGRESS_HEIGHT, PROGRESS_EMPTY);
        SynapseTier tier = menu.structure().tier();
        if (tier != null) {
            graphics.fill(x, y, x + PROGRESS_WIDTH * menu.progressPercent() / 100, y + PROGRESS_HEIGHT, tier.argb());
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        int y = TEXT_Y;
        for (Component line : lines()) {
            graphics.drawString(font, line, TEXT_X, y, TEXT, false);
            y += 10;
        }
    }

    private List<Component> lines() {
        ChamberStatus status = menu.status();
        ChamberStructure structure = menu.structure();
        List<Component> lines = new ArrayList<>();
        String key = STATUS_KEY + status.name().toLowerCase(java.util.Locale.ROOT);
        lines.add(status == ChamberStatus.TIER_TOO_LOW
                ? Component.translatable(key, tierName(menu.requiredTier()))
                : Component.translatable(key));

        SynapseTier tier = structure.tier();
        if (tier != null) {
            lines.add(Component.translatable(TIER_KEY, tierName(tier)));
            if (!structure.limitingSides().isEmpty()) {
                lines.add(Component.translatable(LIMITED_KEY, structure.limitingSides().stream()
                        .map(side -> Component.translatable(SIDE_KEY + side.getSerializedName()).getString())
                        .collect(Collectors.joining(", "))));
            }
        } else {
            for (int i = 0; i < ChamberStructure.SIDES.size(); i++) {
                int missing = structure.columns().get(i).missing();
                if (missing > 0) {
                    lines.add(Component.translatable(MISSING_KEY, Component.translatable(
                            SIDE_KEY + ChamberStructure.SIDES.get(i).getSerializedName()), missing));
                }
            }
        }
        return lines;
    }

    private static Component tierName(SynapseTier tier) {
        return Component.translatable(tier.translationKey());
    }
}
