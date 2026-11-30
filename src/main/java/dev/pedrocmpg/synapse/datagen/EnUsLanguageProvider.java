package dev.pedrocmpg.synapse.datagen;

import dev.pedrocmpg.synapse.Synapse;
import dev.pedrocmpg.synapse.machine.base.MachineScreen;
import dev.pedrocmpg.synapse.registry.ModBlocks;
import net.minecraft.data.PackOutput;
import net.neoforged.neoforge.common.data.LanguageProvider;

public class EnUsLanguageProvider extends LanguageProvider {
    public EnUsLanguageProvider(PackOutput output) {
        super(output, Synapse.MODID, "en_us");
    }

    @Override
    protected void addTranslations() {
        add("itemGroup." + Synapse.MODID, "Synapse");
        add(ModBlocks.BASIC_GENERATOR.get(), "Simple Generator");
        add(MachineScreen.ENERGY_TOOLTIP_KEY, "%s / %s FE");
    }
}
