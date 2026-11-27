package dev.pedrocmpg.synapse.datagen;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class PtBrLanguageProvider extends LanguageProvider {
    public PtBrLanguageProvider(PackOutput output) {
        super(output, Synapse.MODID, "pt_br");
    }

    @Override
    protected void addTranslations() {
        add("itemGroup." + Synapse.MODID, "Synapse");
        add(ModBlocks.BASIC_GENERATOR.get(), "Gerador Simples");
        add(MachineScreen.ENERGY_TOOLTIP_KEY, "%s / %s FE");
    }
}
